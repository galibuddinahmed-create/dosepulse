package com.galib.dosepulse.webhook

interface WebhookQueueStore {
    fun enqueue(eventType: String, payloadJson: String, createdAtMillis: Long): Long
    fun getPendingChronological(): List<WebhookQueueItem>
    fun deleteById(id: Long)
    fun markRetry(id: Long, attempts: Int, nextRetryAtMillis: Long, httpStatus: Int, error: String)
    fun markPermanentFail(id: Long, attempts: Int, httpStatus: Int, error: String)
    fun markExhausted(id: Long, attempts: Int, httpStatus: Int, error: String)
    fun resetFailedToPending()
    fun clearAll()
    fun getStats(): WebhookQueueStats
}
