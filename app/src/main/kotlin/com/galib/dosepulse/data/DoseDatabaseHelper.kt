package com.galib.dosepulse.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.galib.dosepulse.model.AnchorType
import com.galib.dosepulse.model.DoseRecord
import com.galib.dosepulse.model.DoseStatus
import com.galib.dosepulse.webhook.WebhookQueueItem
import com.galib.dosepulse.webhook.WebhookQueueStats
import com.galib.dosepulse.webhook.WebhookQueueStatus
import com.galib.dosepulse.webhook.WebhookQueueStore

class DoseDatabaseHelper(context: Context) : SQLiteOpenHelper(
    context.applicationContext,
    DB_NAME,
    null,
    DB_VERSION
), WebhookQueueStore {

    override fun onCreate(db: SQLiteDatabase) {
        createAnchorRecordsTable(db)
        createWebhookQueueTable(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            createAnchorRecordsTable(db)
            // Safely migrate v1 supplement records without dropping legacy table.
            db.execSQL(
                """
                INSERT OR IGNORE INTO $TABLE_ANCHOR_RECORDS (
                    $COL_DATE_ISO,
                    $COL_ANCHOR_TYPE,
                    $COL_STATUS,
                    $COL_LOGGED_AT,
                    $COL_ASHWA_SKIPPED,
                    $COL_ASHWA_OFF_WEEK,
                    $COL_NOTE
                )
                SELECT
                    $COL_DATE_ISO,
                    '${AnchorType.SUPPLEMENTS.dbValue}',
                    $COL_STATUS,
                    $COL_LOGGED_AT,
                    $COL_ASHWA_SKIPPED,
                    $COL_ASHWA_OFF_WEEK,
                    $COL_NOTE
                FROM $LEGACY_TABLE_RECORDS
                """.trimIndent()
            )
        }
        if (oldVersion < 3) {
            createWebhookQueueTable(db)
        }
    }

    private fun createAnchorRecordsTable(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_ANCHOR_RECORDS (
                $COL_DATE_ISO TEXT NOT NULL,
                $COL_ANCHOR_TYPE TEXT NOT NULL,
                $COL_STATUS TEXT NOT NULL,
                $COL_LOGGED_AT INTEGER NOT NULL,
                $COL_ASHWA_SKIPPED INTEGER NOT NULL DEFAULT 0,
                $COL_ASHWA_OFF_WEEK INTEGER NOT NULL DEFAULT 0,
                $COL_NOTE TEXT NOT NULL DEFAULT '',
                PRIMARY KEY ($COL_DATE_ISO, $COL_ANCHOR_TYPE)
            )
            """.trimIndent()
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS idx_anchor_records_logged_at ON $TABLE_ANCHOR_RECORDS($COL_LOGGED_AT DESC)"
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS idx_anchor_records_type_date ON $TABLE_ANCHOR_RECORDS($COL_ANCHOR_TYPE, $COL_DATE_ISO DESC)"
        )
    }

    private fun createWebhookQueueTable(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_WEBHOOK_QUEUE (
                $WQ_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $WQ_EVENT_TYPE TEXT NOT NULL,
                $WQ_PAYLOAD_JSON TEXT NOT NULL,
                $WQ_CREATED_AT INTEGER NOT NULL,
                $WQ_ATTEMPTS INTEGER NOT NULL DEFAULT 0,
                $WQ_NEXT_RETRY_AT INTEGER NOT NULL DEFAULT 0,
                $WQ_STATUS TEXT NOT NULL DEFAULT '${WebhookQueueStatus.PENDING.dbValue}',
                $WQ_LAST_ERROR TEXT NOT NULL DEFAULT '',
                $WQ_LAST_HTTP_STATUS INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS idx_webhook_queue_status_created ON $TABLE_WEBHOOK_QUEUE($WQ_STATUS, $WQ_CREATED_AT ASC, $WQ_ID ASC)"
        )
    }

    // ---- Anchor Records ----

    @Synchronized
    fun upsert(record: DoseRecord) {
        val values = ContentValues().apply {
            put(COL_DATE_ISO, record.dateIso)
            put(COL_ANCHOR_TYPE, record.anchorType.dbValue)
            put(COL_STATUS, record.status.dbValue)
            put(COL_LOGGED_AT, record.loggedAtEpochMillis)
            put(COL_ASHWA_SKIPPED, if (record.ashwagandhaSkipped) 1 else 0)
            put(COL_ASHWA_OFF_WEEK, if (record.ashwagandhaOffWeek) 1 else 0)
            put(COL_NOTE, record.note)
        }
        writableDatabase.insertWithOnConflict(
            TABLE_ANCHOR_RECORDS,
            null,
            values,
            SQLiteDatabase.CONFLICT_REPLACE
        )
    }

    @Synchronized
    fun delete(dateIso: String, anchorType: AnchorType) {
        writableDatabase.delete(
            TABLE_ANCHOR_RECORDS,
            "$COL_DATE_ISO = ? AND $COL_ANCHOR_TYPE = ?",
            arrayOf(dateIso, anchorType.dbValue)
        )
    }

    @Synchronized
    fun getAllDesc(): List<DoseRecord> {
        val list = mutableListOf<DoseRecord>()
        readableDatabase.query(
            TABLE_ANCHOR_RECORDS,
            ALL_COLUMNS,
            null,
            null,
            null,
            null,
            "$COL_DATE_ISO DESC, $COL_LOGGED_AT DESC"
        ).use { cursor ->
            while (cursor.moveToNext()) {
                list += cursor.toDoseRecord()
            }
        }
        return list
    }

    // ---- Webhook Offline Queue (FIFO chronological) ----

    @Synchronized
    override fun enqueue(eventType: String, payloadJson: String, createdAtMillis: Long): Long {
        val values = ContentValues().apply {
            put(WQ_EVENT_TYPE, eventType)
            put(WQ_PAYLOAD_JSON, payloadJson)
            put(WQ_CREATED_AT, createdAtMillis)
            put(WQ_ATTEMPTS, 0)
            put(WQ_NEXT_RETRY_AT, 0L)
            put(WQ_STATUS, WebhookQueueStatus.PENDING.dbValue)
            put(WQ_LAST_ERROR, "")
            put(WQ_LAST_HTTP_STATUS, 0)
        }
        return writableDatabase.insert(TABLE_WEBHOOK_QUEUE, null, values)
    }

    @Synchronized
    override fun getPendingChronological(): List<WebhookQueueItem> {
        val list = mutableListOf<WebhookQueueItem>()
        readableDatabase.query(
            TABLE_WEBHOOK_QUEUE,
            WQ_COLUMNS,
            "$WQ_STATUS = ?",
            arrayOf(WebhookQueueStatus.PENDING.dbValue),
            null,
            null,
            "$WQ_CREATED_AT ASC, $WQ_ID ASC"
        ).use { cursor ->
            while (cursor.moveToNext()) {
                list += cursor.toWebhookItem()
            }
        }
        return list
    }

    @Synchronized
    override fun deleteById(id: Long) {
        writableDatabase.delete(TABLE_WEBHOOK_QUEUE, "$WQ_ID = ?", arrayOf(id.toString()))
    }

    @Synchronized
    override fun markRetry(
        id: Long,
        attempts: Int,
        nextRetryAtMillis: Long,
        httpStatus: Int,
        error: String
    ) {
        val values = ContentValues().apply {
            put(WQ_ATTEMPTS, attempts)
            put(WQ_NEXT_RETRY_AT, nextRetryAtMillis)
            put(WQ_STATUS, WebhookQueueStatus.PENDING.dbValue)
            put(WQ_LAST_HTTP_STATUS, httpStatus)
            put(WQ_LAST_ERROR, error.take(240))
        }
        writableDatabase.update(TABLE_WEBHOOK_QUEUE, values, "$WQ_ID = ?", arrayOf(id.toString()))
    }

    @Synchronized
    override fun markPermanentFail(id: Long, attempts: Int, httpStatus: Int, error: String) {
        val values = ContentValues().apply {
            put(WQ_ATTEMPTS, attempts)
            put(WQ_STATUS, WebhookQueueStatus.PERMANENT_FAIL.dbValue)
            put(WQ_LAST_HTTP_STATUS, httpStatus)
            put(WQ_LAST_ERROR, error.take(240))
        }
        writableDatabase.update(TABLE_WEBHOOK_QUEUE, values, "$WQ_ID = ?", arrayOf(id.toString()))
    }

    @Synchronized
    override fun markExhausted(id: Long, attempts: Int, httpStatus: Int, error: String) {
        val values = ContentValues().apply {
            put(WQ_ATTEMPTS, attempts)
            put(WQ_STATUS, WebhookQueueStatus.EXHAUSTED.dbValue)
            put(WQ_LAST_HTTP_STATUS, httpStatus)
            put(WQ_LAST_ERROR, error.take(240))
        }
        writableDatabase.update(TABLE_WEBHOOK_QUEUE, values, "$WQ_ID = ?", arrayOf(id.toString()))
    }

    @Synchronized
    override fun resetFailedToPending() {
        val values = ContentValues().apply {
            put(WQ_STATUS, WebhookQueueStatus.PENDING.dbValue)
            put(WQ_ATTEMPTS, 0)
            put(WQ_NEXT_RETRY_AT, 0L)
        }
        writableDatabase.update(TABLE_WEBHOOK_QUEUE, values, null, null)
    }

    @Synchronized
    override fun clearAll() {
        writableDatabase.delete(TABLE_WEBHOOK_QUEUE, null, null)
    }

    @Synchronized
    override fun getStats(): WebhookQueueStats {
        var pending = 0
        var permFail = 0
        var exhausted = 0
        readableDatabase.rawQuery(
            "SELECT $WQ_STATUS, COUNT(*) FROM $TABLE_WEBHOOK_QUEUE GROUP BY $WQ_STATUS",
            null
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val st = WebhookQueueStatus.fromDbValue(cursor.getString(0))
                val count = cursor.getInt(1)
                when (st) {
                    WebhookQueueStatus.PENDING -> pending = count
                    WebhookQueueStatus.PERMANENT_FAIL -> permFail = count
                    WebhookQueueStatus.EXHAUSTED -> exhausted = count
                }
            }
        }
        return WebhookQueueStats(
            totalQueued = pending + permFail + exhausted,
            pendingCount = pending,
            permanentFailCount = permFail,
            exhaustedCount = exhausted
        )
    }

    private fun android.database.Cursor.toDoseRecord(): DoseRecord = DoseRecord(
        dateIso = getString(0),
        anchorType = AnchorType.fromDbValue(getString(1)),
        status = DoseStatus.fromDbValue(getString(2)),
        loggedAtEpochMillis = getLong(3),
        ashwagandhaSkipped = getInt(4) != 0,
        ashwagandhaOffWeek = getInt(5) != 0,
        note = getString(6) ?: ""
    )

    private fun android.database.Cursor.toWebhookItem(): WebhookQueueItem = WebhookQueueItem(
        id = getLong(0),
        eventType = getString(1),
        payloadJson = getString(2),
        createdAtMillis = getLong(3),
        attempts = getInt(4),
        nextRetryAtMillis = getLong(5),
        status = WebhookQueueStatus.fromDbValue(getString(6)),
        lastError = getString(7) ?: "",
        lastHttpStatus = getInt(8)
    )

    companion object {
        private const val DB_NAME = "dosepulse.db"
        private const val DB_VERSION = 3

        private const val LEGACY_TABLE_RECORDS = "dose_records"
        private const val TABLE_ANCHOR_RECORDS = "anchor_records"
        private const val COL_DATE_ISO = "date_iso"
        private const val COL_ANCHOR_TYPE = "anchor_type"
        private const val COL_STATUS = "status"
        private const val COL_LOGGED_AT = "logged_at"
        private const val COL_ASHWA_SKIPPED = "ashwagandha_skipped"
        private const val COL_ASHWA_OFF_WEEK = "ashwagandha_off_week"
        private const val COL_NOTE = "note"

        private val ALL_COLUMNS = arrayOf(
            COL_DATE_ISO,
            COL_ANCHOR_TYPE,
            COL_STATUS,
            COL_LOGGED_AT,
            COL_ASHWA_SKIPPED,
            COL_ASHWA_OFF_WEEK,
            COL_NOTE
        )

        private const val TABLE_WEBHOOK_QUEUE = "webhook_queue"
        private const val WQ_ID = "id"
        private const val WQ_EVENT_TYPE = "event_type"
        private const val WQ_PAYLOAD_JSON = "payload_json"
        private const val WQ_CREATED_AT = "created_at"
        private const val WQ_ATTEMPTS = "attempts"
        private const val WQ_NEXT_RETRY_AT = "next_retry_at"
        private const val WQ_STATUS = "status"
        private const val WQ_LAST_ERROR = "last_error"
        private const val WQ_LAST_HTTP_STATUS = "last_http_status"

        private val WQ_COLUMNS = arrayOf(
            WQ_ID,
            WQ_EVENT_TYPE,
            WQ_PAYLOAD_JSON,
            WQ_CREATED_AT,
            WQ_ATTEMPTS,
            WQ_NEXT_RETRY_AT,
            WQ_STATUS,
            WQ_LAST_ERROR,
            WQ_LAST_HTTP_STATUS
        )
    }
}
