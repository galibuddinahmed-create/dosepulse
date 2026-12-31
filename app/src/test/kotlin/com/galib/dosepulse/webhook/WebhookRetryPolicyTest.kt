package com.galib.dosepulse.webhook

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WebhookRetryPolicyTest {

    @Test
    fun backoffSchedule_matches1m5m15m1hThen6h() {
        assertEquals(60_000L, WebhookRetryPolicy.backoffDelayMillis(1))
        assertEquals(5 * 60_000L, WebhookRetryPolicy.backoffDelayMillis(2))
        assertEquals(15 * 60_000L, WebhookRetryPolicy.backoffDelayMillis(3))
        assertEquals(60 * 60_000L, WebhookRetryPolicy.backoffDelayMillis(4))
        assertEquals(6 * 60 * 60_000L, WebhookRetryPolicy.backoffDelayMillis(5))
        assertEquals(6 * 60 * 60_000L, WebhookRetryPolicy.backoffDelayMillis(20))
        assertEquals(6 * 60 * 60_000L, WebhookRetryPolicy.backoffDelayMillis(49))
    }

    @Test
    fun exhaustionTriggersAt50Attempts() {
        assertFalse(WebhookRetryPolicy.isExhausted(49))
        assertTrue(WebhookRetryPolicy.isExhausted(50))
        assertTrue(WebhookRetryPolicy.isExhausted(51))
    }

    @Test
    fun httpStatusClassification_handles2xx4xx408429And5xx() {
        assertEquals(WebhookResponseClass.SUCCESS, WebhookRetryPolicy.classifyHttpStatus(200))
        assertEquals(WebhookResponseClass.SUCCESS, WebhookRetryPolicy.classifyHttpStatus(201))
        assertEquals(WebhookResponseClass.SUCCESS, WebhookRetryPolicy.classifyHttpStatus(204))

        assertEquals(WebhookResponseClass.PERMANENT_FAILURE, WebhookRetryPolicy.classifyHttpStatus(400))
        assertEquals(WebhookResponseClass.PERMANENT_FAILURE, WebhookRetryPolicy.classifyHttpStatus(401))
        assertEquals(WebhookResponseClass.PERMANENT_FAILURE, WebhookRetryPolicy.classifyHttpStatus(403))
        assertEquals(WebhookResponseClass.PERMANENT_FAILURE, WebhookRetryPolicy.classifyHttpStatus(404))
        assertEquals(WebhookResponseClass.PERMANENT_FAILURE, WebhookRetryPolicy.classifyHttpStatus(422))

        assertEquals(WebhookResponseClass.RETRYABLE, WebhookRetryPolicy.classifyHttpStatus(408))
        assertEquals(WebhookResponseClass.RETRYABLE, WebhookRetryPolicy.classifyHttpStatus(429))
        assertEquals(WebhookResponseClass.RETRYABLE, WebhookRetryPolicy.classifyHttpStatus(500))
        assertEquals(WebhookResponseClass.RETRYABLE, WebhookRetryPolicy.classifyHttpStatus(502))
        assertEquals(WebhookResponseClass.RETRYABLE, WebhookRetryPolicy.classifyHttpStatus(503))
    }
}
