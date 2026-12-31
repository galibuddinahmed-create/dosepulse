package com.galib.dosepulse.webhook

import com.galib.dosepulse.model.AnchorType
import com.galib.dosepulse.model.UserSettings
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

/**
 * End-to-end acceptance tests covering all 5 webhook requirements:
 * 1. Test event sends valid JSON + verifiable HMAC-SHA256 signature + headers.
 * 2. Airplane mode / offline: event queued -> count 1 -> online drain -> queue empty.
 * 3. Wrong URL (404): marked PERMANENT_FAIL, surfaced, no retry loop on next drain.
 * 4. Disabled webhook: zero network traffic and zero queued events.
 * 5. Persistent FIFO ordering across restarts / multi-event drains.
 */
class WebhookDispatcherAcceptanceTest {

    private val url = "https://assistant.example.com/dosepulse"
    private val secret = "test-shared-secret-xyz"
    private val zone = ZoneId.of("Asia/Dubai")

    private data class RecordedPost(
        val url: String,
        val eventType: String,
        val bodyBytes: ByteArray,
        val signatureHeader: String
    )

    private class FakeTransport(
        var responder: (RecordedPost) -> WebhookHttpResult = { WebhookHttpResult.HttpResponse(200, "OK") }
    ) : WebhookTransport {
        val sent = mutableListOf<RecordedPost>()
        override fun post(
            url: String,
            eventType: String,
            bodyBytes: ByteArray,
            signatureHeader: String,
            appVersion: String
        ): WebhookHttpResult {
            val req = RecordedPost(url, eventType, bodyBytes, signatureHeader)
            sent += req
            return responder(req)
        }
    }

    private class InMemoryQueueStore : WebhookQueueStore {
        private var seq = 1L
        private val items = mutableListOf<WebhookQueueItem>()

        override fun enqueue(eventType: String, payloadJson: String, createdAtMillis: Long): Long {
            val id = seq++
            items += WebhookQueueItem(id, eventType, payloadJson, createdAtMillis)
            return id
        }

        override fun getPendingChronological(): List<WebhookQueueItem> =
            items.filter { it.status == WebhookQueueStatus.PENDING }
                .sortedWith(compareBy<WebhookQueueItem> { it.createdAtMillis }.thenBy { it.id })

        override fun deleteById(id: Long) {
            items.removeAll { it.id == id }
        }

        override fun markRetry(id: Long, attempts: Int, nextRetryAtMillis: Long, httpStatus: Int, error: String) {
            val idx = items.indexOfFirst { it.id == id }
            if (idx >= 0) {
                items[idx] = items[idx].copy(
                    attempts = attempts,
                    nextRetryAtMillis = nextRetryAtMillis,
                    status = WebhookQueueStatus.PENDING,
                    lastHttpStatus = httpStatus,
                    lastError = error
                )
            }
        }

        override fun markPermanentFail(id: Long, attempts: Int, httpStatus: Int, error: String) {
            val idx = items.indexOfFirst { it.id == id }
            if (idx >= 0) {
                items[idx] = items[idx].copy(
                    attempts = attempts,
                    status = WebhookQueueStatus.PERMANENT_FAIL,
                    lastHttpStatus = httpStatus,
                    lastError = error
                )
            }
        }

        override fun markExhausted(id: Long, attempts: Int, httpStatus: Int, error: String) {
            val idx = items.indexOfFirst { it.id == id }
            if (idx >= 0) {
                items[idx] = items[idx].copy(
                    attempts = attempts,
                    status = WebhookQueueStatus.EXHAUSTED,
                    lastHttpStatus = httpStatus,
                    lastError = error
                )
            }
        }

        override fun resetFailedToPending() {
            for (i in items.indices) {
                items[i] = items[i].copy(status = WebhookQueueStatus.PENDING, attempts = 0, nextRetryAtMillis = 0L)
            }
        }

        override fun clearAll() {
            items.clear()
        }

        override fun getStats(): WebhookQueueStats = WebhookQueueStats(
            totalQueued = items.size,
            pendingCount = items.count { it.status == WebhookQueueStatus.PENDING },
            permanentFailCount = items.count { it.status == WebhookQueueStatus.PERMANENT_FAIL },
            exhaustedCount = items.count { it.status == WebhookQueueStatus.EXHAUSTED }
        )
    }

    @Test
    fun acceptance1_sendTestEvent_validatesPayloadAndHmacSignature() {
        val store = InMemoryQueueStore()
        val transport = FakeTransport { WebhookHttpResult.HttpResponse(200, "OK") }
        val dispatcher = WebhookDispatcher(store, transport)

        val result = dispatcher.sendTestEvent(url, secret, "2.2.0", 1_798_700_000_000L, zone)

        assertTrue(result.success)
        assertEquals(200, result.httpStatus)
        assertEquals(1, transport.sent.size)
        val req = transport.sent.single()
        assertEquals("test", req.eventType)
        val expectedSig = WebhookSigner.signatureHeaderValue(secret, req.bodyBytes)
        assertEquals(expectedSig, req.signatureHeader)
        assertTrue(String(req.bodyBytes, Charsets.UTF_8).contains("\"event\":\"test\""))
    }

    @Test
    fun acceptance2_airplaneModeOfflineQueuesThenDrainsWhenOnline() = runTest {
        val store = InMemoryQueueStore()
        var online = false
        val transport = FakeTransport {
            if (!online) WebhookHttpResult.NetworkFailure("UnknownHostException")
            else WebhookHttpResult.HttpResponse(200, "OK")
        }
        val dispatcher = WebhookDispatcher(store, transport)
        val t0 = 1_798_700_000_000L

        val payload = WebhookPayloadBuilder.buildAnchorEventJson(
            "2.2.0", WebhookEventType.ANCHOR_TAKEN, AnchorType.SUPPLEMENTS,
            LocalDate.of(2027, 1, 4), UserSettings(), t0, zone
        )
        assertTrue(dispatcher.enqueueIfEnabled(true, url, WebhookEventType.ANCHOR_TAKEN, payload, t0))
        assertEquals(1, store.getStats().totalQueued)

        // Drain while offline -> stays queued with 1m backoff
        val offlineOutcome = dispatcher.drainQueue(true, url, secret, "2.2.0", t0)
        assertEquals(0, offlineOutcome.deliveredCount)
        assertEquals(60_000L, offlineOutcome.nextRetryDelayMillis)
        assertEquals(1, store.getStats().pendingCount)

        // Restore connectivity after backoff -> delivers and empties queue
        online = true
        val onlineOutcome = dispatcher.drainQueue(true, url, secret, "2.2.0", t0 + 61_000L)
        assertEquals(1, onlineOutcome.deliveredCount)
        assertNull(onlineOutcome.nextRetryDelayMillis)
        assertEquals(0, store.getStats().totalQueued)
    }

    @Test
    fun acceptance3_http404MarksPermanentFailureAndDoesNotRetryLoop() = runTest {
        val store = InMemoryQueueStore()
        val transport = FakeTransport { WebhookHttpResult.HttpResponse(404, "Not Found") }
        val dispatcher = WebhookDispatcher(store, transport)
        val t0 = 1_798_700_000_000L

        dispatcher.enqueueIfEnabled(true, url, WebhookEventType.ANCHOR_SKIPPED, """{"event":"anchor_skipped"}""", t0)

        val firstDrain = dispatcher.drainQueue(true, url, secret, "2.2.0", t0)
        assertEquals(1, firstDrain.permanentFailCount)
        assertNull(firstDrain.nextRetryDelayMillis)
        assertNotNull(firstDrain.lastError)
        assertEquals(1, store.getStats().permanentFailCount)
        assertEquals(0, store.getStats().pendingCount)

        // Subsequent drain must NOT re-POST the permanently failed item
        val secondDrain = dispatcher.drainQueue(true, url, secret, "2.2.0", t0 + 600_000L)
        assertEquals(0, secondDrain.deliveredCount)
        assertEquals(1, transport.sent.size)
    }

    @Test
    fun acceptance4_disabledWebhookProducesZeroNetworkTrafficAndZeroQueueWrites() = runTest {
        val store = InMemoryQueueStore()
        val transport = FakeTransport()
        val dispatcher = WebhookDispatcher(store, transport)
        val t0 = 1_798_700_000_000L

        assertFalse(dispatcher.enqueueIfEnabled(false, url, WebhookEventType.ANCHOR_TAKEN, """{"event":"anchor_taken"}""", t0))
        assertEquals(0, store.getStats().totalQueued)

        val outcome = dispatcher.drainQueue(false, url, secret, "2.2.0", t0)
        assertEquals(0, outcome.deliveredCount)
        assertEquals(0, transport.sent.size)
    }

    @Test
    fun acceptance5_multipleQueuedEventsDrainInStrictChronologicalOrder() = runTest {
        val store = InMemoryQueueStore()
        val transport = FakeTransport { WebhookHttpResult.HttpResponse(201, "Created") }
        val dispatcher = WebhookDispatcher(store, transport)
        val t0 = 1_798_700_000_000L

        dispatcher.enqueueIfEnabled(true, url, WebhookEventType.ANCHOR_TAKEN, """{"seq":1}""", t0)
        dispatcher.enqueueIfEnabled(true, url, WebhookEventType.ANCHOR_SNOOZED, """{"seq":2}""", t0 + 5_000L)
        dispatcher.enqueueIfEnabled(true, url, WebhookEventType.ANCHOR_SKIPPED, """{"seq":3}""", t0 + 10_000L)

        // Simulate app restart by instantiating a brand-new dispatcher backed by the persisted store
        val restartedDispatcher = WebhookDispatcher(store, transport)
        val outcome = restartedDispatcher.drainQueue(true, url, secret, "2.2.0", t0 + 20_000L)

        assertEquals(3, outcome.deliveredCount)
        assertEquals(0, store.getStats().totalQueued)
        assertEquals(
            listOf("""{"seq":1}""", """{"seq":2}""", """{"seq":3}"""),
            transport.sent.map { String(it.bodyBytes, Charsets.UTF_8) }
        )
    }
}
