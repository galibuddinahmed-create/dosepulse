package com.galib.dosepulse.webhook

enum class WebhookEventType(val wireValue: String) {
    ANCHOR_TAKEN("anchor_taken"),
    ANCHOR_SKIPPED("anchor_skipped"),
    ANCHOR_SNOOZED("anchor_snoozed"),
    DAILY_SUMMARY("daily_summary"),
    TEST("test");

    companion object {
        fun fromWireValue(value: String?): WebhookEventType =
            entries.firstOrNull { it.wireValue == value } ?: TEST
    }
}

enum class WebhookQueueStatus(val dbValue: String) {
    PENDING("PENDING"),
    PERMANENT_FAIL("PERMANENT_FAIL"),
    EXHAUSTED("EXHAUSTED");

    companion object {
        fun fromDbValue(value: String?): WebhookQueueStatus =
            entries.firstOrNull { it.dbValue == value } ?: PENDING
    }
}

data class WebhookQueueItem(
    val id: Long = 0L,
    val eventType: String,
    val payloadJson: String,
    val createdAtMillis: Long,
    val attempts: Int = 0,
    val nextRetryAtMillis: Long = 0L,
    val status: WebhookQueueStatus = WebhookQueueStatus.PENDING,
    val lastError: String = "",
    val lastHttpStatus: Int = 0
)

data class WebhookQueueStats(
    val totalQueued: Int = 0,
    val pendingCount: Int = 0,
    val permanentFailCount: Int = 0,
    val exhaustedCount: Int = 0
)

data class WebhookRuntimeStatus(
    val lastSuccessAtMillis: Long? = null,
    val lastError: String? = null,
    val queueStats: WebhookQueueStats = WebhookQueueStats(),
    val hasSecretSaved: Boolean = false
)

data class WebhookTestResult(
    val success: Boolean,
    val httpStatus: Int?,
    val message: String
)

enum class WebhookResponseClass {
    SUCCESS,
    PERMANENT_FAILURE,
    RETRYABLE
}

sealed interface WebhookHttpResult {
    data class HttpResponse(val statusCode: Int, val message: String = "") : WebhookHttpResult
    data class NetworkFailure(val message: String) : WebhookHttpResult
}
