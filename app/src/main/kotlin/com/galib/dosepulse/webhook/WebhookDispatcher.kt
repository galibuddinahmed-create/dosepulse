package com.galib.dosepulse.webhook

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.ZoneId

data class WebhookDrainOutcome(
    val deliveredCount: Int,
    val permanentFailCount: Int,
    val exhaustedCount: Int,
    val nextRetryDelayMillis: Long?,
    val lastSuccessAtMillis: Long?,
    val lastError: String?
)

/**
 * Pure, deterministic dispatcher coordinating offline queueing, HMAC-SHA256 signing,
 * chronological FIFO draining, retry backoff, and permanent-failure classification.
 */
class WebhookDispatcher(
    private val queueStore: WebhookQueueStore,
    private val transport: WebhookTransport
) {
    private val drainMutex = Mutex()

    fun enqueueIfEnabled(
        enabled: Boolean,
        url: String,
        eventType: WebhookEventType,
        payloadJson: String,
        nowMillis: Long
    ): Boolean {
        if (!enabled) return false
        if (!WebhookUrlValidator.isValid(url)) return false
        queueStore.enqueue(
            eventType = eventType.wireValue,
            payloadJson = payloadJson,
            createdAtMillis = nowMillis
        )
        return true
    }

    fun sendTestEvent(
        url: String,
        secret: String?,
        appVersion: String,
        nowMillis: Long,
        zone: ZoneId = ZoneId.systemDefault()
    ): WebhookTestResult {
        val urlErr = WebhookUrlValidator.validate(url)
        if (urlErr != null) {
            return WebhookTestResult(success = false, httpStatus = null, message = urlErr)
        }
        val cleanSecret = secret?.trim().orEmpty()
        if (cleanSecret.isEmpty()) {
            return WebhookTestResult(
                success = false,
                httpStatus = null,
                message = "Shared secret is required before sending"
            )
        }

        val payload = WebhookPayloadBuilder.buildTestEventJson(
            appVersion = appVersion,
            nowMillis = nowMillis,
            zone = zone
        )
        val bodyBytes = payload.toByteArray(Charsets.UTF_8)
        val signature = WebhookSigner.signatureHeaderValue(cleanSecret, bodyBytes)

        return when (
            val res = transport.post(
                url = url.trim(),
                eventType = WebhookEventType.TEST.wireValue,
                bodyBytes = bodyBytes,
                signatureHeader = signature,
                appVersion = appVersion
            )
        ) {
            is WebhookHttpResult.HttpResponse -> {
                val ok = WebhookRetryPolicy.classifyHttpStatus(res.statusCode) == WebhookResponseClass.SUCCESS
                val suffix = res.message.takeIf { it.isNotBlank() }?.let { " ($it)" } ?: ""
                WebhookTestResult(
                    success = ok,
                    httpStatus = res.statusCode,
                    message = if (ok) "Delivered • HTTP ${res.statusCode}$suffix"
                    else "Rejected • HTTP ${res.statusCode}$suffix"
                )
            }
            is WebhookHttpResult.NetworkFailure -> {
                WebhookTestResult(
                    success = false,
                    httpStatus = null,
                    message = "Network error: ${res.message}"
                )
            }
        }
    }

    suspend fun drainQueue(
        enabled: Boolean,
        url: String,
        secret: String?,
        appVersion: String,
        nowMillis: Long
    ): WebhookDrainOutcome = drainMutex.withLock {
        if (!enabled) {
            return@withLock WebhookDrainOutcome(0, 0, 0, null, null, null)
        }
        val urlErr = WebhookUrlValidator.validate(url)
        if (urlErr != null) {
            return@withLock WebhookDrainOutcome(0, 0, 0, null, null, urlErr)
        }
        val cleanSecret = secret?.trim().orEmpty()
        if (cleanSecret.isEmpty()) {
            return@withLock WebhookDrainOutcome(0, 0, 0, null, null, "Shared secret not configured")
        }

        val pending = queueStore.getPendingChronological()
        if (pending.isEmpty()) {
            return@withLock WebhookDrainOutcome(0, 0, 0, null, null, null)
        }

        var delivered = 0
        var permFailed = 0
        var exhausted = 0
        var nextDelay: Long? = null
        var lastSuccess: Long? = null
        var lastErr: String? = null

        for (item in pending) {
            // Preserve chronological order: if the head item is waiting for backoff, stop this pass.
            if (item.nextRetryAtMillis > nowMillis) {
                nextDelay = (item.nextRetryAtMillis - nowMillis).coerceAtLeast(1_000L)
                break
            }

            val bodyBytes = item.payloadJson.toByteArray(Charsets.UTF_8)
            val signature = WebhookSigner.signatureHeaderValue(cleanSecret, bodyBytes)

            when (
                val res = transport.post(
                    url = url.trim(),
                    eventType = item.eventType,
                    bodyBytes = bodyBytes,
                    signatureHeader = signature,
                    appVersion = appVersion
                )
            ) {
                is WebhookHttpResult.HttpResponse -> {
                    when (WebhookRetryPolicy.classifyHttpStatus(res.statusCode)) {
                        WebhookResponseClass.SUCCESS -> {
                            queueStore.deleteById(item.id)
                            delivered++
                            lastSuccess = nowMillis
                            lastErr = null
                        }

                        WebhookResponseClass.PERMANENT_FAILURE -> {
                            val errMsg = "HTTP ${res.statusCode}${res.message.takeIf { it.isNotBlank() }?.let { " $it" } ?: ""} (permanent)"
                            queueStore.markPermanentFail(
                                id = item.id,
                                attempts = item.attempts + 1,
                                httpStatus = res.statusCode,
                                error = errMsg
                            )
                            permFailed++
                            lastErr = errMsg
                            // Continue to subsequent events so one permanently rejected event doesn't stall the queue.
                        }

                        WebhookResponseClass.RETRYABLE -> {
                            val newAttempts = item.attempts + 1
                            val errMsg = "HTTP ${res.statusCode}${res.message.takeIf { it.isNotBlank() }?.let { " $it" } ?: ""}"
                            lastErr = errMsg
                            if (WebhookRetryPolicy.isExhausted(newAttempts)) {
                                queueStore.markExhausted(item.id, newAttempts, res.statusCode, "$errMsg (max retries reached)")
                                exhausted++
                            } else {
                                val nextRetry = WebhookRetryPolicy.nextRetryAtMillis(nowMillis, newAttempts)
                                queueStore.markRetry(item.id, newAttempts, nextRetry, res.statusCode, errMsg)
                                nextDelay = (nextRetry - nowMillis).coerceAtLeast(1_000L)
                                // Stop pass to preserve strict chronological FIFO ordering.
                                break
                            }
                        }
                    }
                }

                is WebhookHttpResult.NetworkFailure -> {
                    val newAttempts = item.attempts + 1
                    val errMsg = "Network: ${res.message}"
                    lastErr = errMsg
                    if (WebhookRetryPolicy.isExhausted(newAttempts)) {
                        queueStore.markExhausted(item.id, newAttempts, 0, "$errMsg (max retries reached)")
                        exhausted++
                    } else {
                        val nextRetry = WebhookRetryPolicy.nextRetryAtMillis(nowMillis, newAttempts)
                        queueStore.markRetry(item.id, newAttempts, nextRetry, 0, errMsg)
                        nextDelay = (nextRetry - nowMillis).coerceAtLeast(1_000L)
                        break
                    }
                }
            }
        }

        WebhookDrainOutcome(
            deliveredCount = delivered,
            permanentFailCount = permFailed,
            exhaustedCount = exhausted,
            nextRetryDelayMillis = nextDelay,
            lastSuccessAtMillis = lastSuccess,
            lastError = lastErr
        )
    }
}
