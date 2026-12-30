package com.galib.dosepulse.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.galib.dosepulse.model.AnchorType
import com.galib.dosepulse.model.DoseRecord
import com.galib.dosepulse.model.DoseStatus

class DoseDatabaseHelper(context: Context) : SQLiteOpenHelper(
    context.applicationContext,
    DB_NAME,
    null,
    DB_VERSION
) {
    override fun onCreate(db: SQLiteDatabase) {
        createAnchorRecordsTable(db)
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

    private fun android.database.Cursor.toDoseRecord(): DoseRecord = DoseRecord(
        dateIso = getString(0),
        anchorType = AnchorType.fromDbValue(getString(1)),
        status = DoseStatus.fromDbValue(getString(2)),
        loggedAtEpochMillis = getLong(3),
        ashwagandhaSkipped = getInt(4) != 0,
        ashwagandhaOffWeek = getInt(5) != 0,
        note = getString(6) ?: ""
    )

    companion object {
        private const val DB_NAME = "dosepulse.db"
        private const val DB_VERSION = 2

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
    }
}
