package com.galib.dosepulse.webhook

/**
 * Pure exponential backoff & HTTP status classifier for the offline webhook queue.
 *
 * Schedule after failed attempt N (1-indexed):
 * - Attempt 1 -> 1 min
 * - Attempt 2 -> 5 min
 * - Attempt 3 -> 15 min
 * - Attempt 4 -> 1 hour
 * - Attempt 5..49 -> 6 hours
 * - Attempt >= 50 -> EXHAUSTED (kept in queue, stopped retrying, surfaced in Settings)
 */
object WebhookRetryPolicy {

    const val MAX_ATTEMPTS = 50

    private const val ONE_MINUTE_MS = 60_000L
    private const val FIVE_MINUTES_MS = 5 * 60_000L
    private const val FIFTEEN_MINUTES_MS = 15 * 60_000L
    private const val ONE_HOUR_MS = 60 * 60_000L
    private const val SIX_HOURS_MS = 6 * 60 * 60_000L

    fun classifyHttpStatus(statusCode: Int): WebhookResponseClass = when {
        statusCode in 200..299 -> WebhookResponseClass.SUCCESS
        statusCode == 408 || statusCode == 429 -> WebhookResponseClass.RETRYABLE
        statusCode in 400..499 -> WebhookResponseClass.PERMANENT_FAILURE
        else -> WebhookResponseClass.RETRYABLE
    }

    fun isExhausted(attemptsCompleted: Int): Boolean = attemptsCompleted >= MAX_ATTEMPTS

    fun backoffDelayMillis(attemptsCompleted: Int): Long = when (attemptsCompleted) {
        1 -> ONE_MINUTE_MS
        2 -> FIVE_MINUTES_MS
        3 -> FIFTEEN_MINUTES_MS
        4 -> ONE_HOUR_MS
        else -> SIX_HOURS_MS
    }

    fun nextRetryAtMillis(nowMillis: Long, attemptsCompleted: Int): Long =
        nowMillis + backoffDelayMillis(attemptsCompleted)
}
