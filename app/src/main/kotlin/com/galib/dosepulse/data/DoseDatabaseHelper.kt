package com.galib.dosepulse.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.galib.dosepulse.model.DoseRecord
import com.galib.dosepulse.model.DoseStatus

class DoseDatabaseHelper(context: Context) : SQLiteOpenHelper(
    context.applicationContext,
    DB_NAME,
    null,
    DB_VERSION
) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE $TABLE_RECORDS (
                $COL_DATE_ISO TEXT PRIMARY KEY NOT NULL,
                $COL_STATUS TEXT NOT NULL,
                $COL_LOGGED_AT INTEGER NOT NULL,
                $COL_ASHWA_SKIPPED INTEGER NOT NULL DEFAULT 0,
                $COL_ASHWA_OFF_WEEK INTEGER NOT NULL DEFAULT 0,
                $COL_NOTE TEXT NOT NULL DEFAULT ''
            )
            """.trimIndent()
        )
        db.execSQL(
            "CREATE INDEX idx_records_logged_at ON $TABLE_RECORDS($COL_LOGGED_AT DESC)"
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Initial version 1; future schema migrations go here without dropping user data.
    }

    @Synchronized
    fun upsert(record: DoseRecord) {
        val values = ContentValues().apply {
            put(COL_DATE_ISO, record.dateIso)
            put(COL_STATUS, record.status.dbValue)
            put(COL_LOGGED_AT, record.loggedAtEpochMillis)
            put(COL_ASHWA_SKIPPED, if (record.ashwagandhaSkipped) 1 else 0)
            put(COL_ASHWA_OFF_WEEK, if (record.ashwagandhaOffWeek) 1 else 0)
            put(COL_NOTE, record.note)
        }
        writableDatabase.insertWithOnConflict(
            TABLE_RECORDS,
            null,
            values,
            SQLiteDatabase.CONFLICT_REPLACE
        )
    }

    @Synchronized
    fun deleteByDate(dateIso: String) {
        writableDatabase.delete(TABLE_RECORDS, "$COL_DATE_ISO = ?", arrayOf(dateIso))
    }

    @Synchronized
    fun getByDate(dateIso: String): DoseRecord? {
        readableDatabase.query(
            TABLE_RECORDS,
            ALL_COLUMNS,
            "$COL_DATE_ISO = ?",
            arrayOf(dateIso),
            null,
            null,
            null,
            "1"
        ).use { cursor ->
            return if (cursor.moveToFirst()) cursor.toDoseRecord() else null
        }
    }

    @Synchronized
    fun getAllDesc(): List<DoseRecord> {
        val list = mutableListOf<DoseRecord>()
        readableDatabase.query(
            TABLE_RECORDS,
            ALL_COLUMNS,
            null,
            null,
            null,
            null,
            "$COL_DATE_ISO DESC"
        ).use { cursor ->
            while (cursor.moveToNext()) {
                list += cursor.toDoseRecord()
            }
        }
        return list
    }

    private fun android.database.Cursor.toDoseRecord(): DoseRecord = DoseRecord(
        dateIso = getString(0),
        status = DoseStatus.fromDbValue(getString(1)),
        loggedAtEpochMillis = getLong(2),
        ashwagandhaSkipped = getInt(3) != 0,
        ashwagandhaOffWeek = getInt(4) != 0,
        note = getString(5) ?: ""
    )

    companion object {
        private const val DB_NAME = "dosepulse.db"
        private const val DB_VERSION = 1

        private const val TABLE_RECORDS = "dose_records"
        private const val COL_DATE_ISO = "date_iso"
        private const val COL_STATUS = "status"
        private const val COL_LOGGED_AT = "logged_at"
        private const val COL_ASHWA_SKIPPED = "ashwagandha_skipped"
        private const val COL_ASHWA_OFF_WEEK = "ashwagandha_off_week"
        private const val COL_NOTE = "note"

        private val ALL_COLUMNS = arrayOf(
            COL_DATE_ISO,
            COL_STATUS,
            COL_LOGGED_AT,
            COL_ASHWA_SKIPPED,
            COL_ASHWA_OFF_WEEK,
            COL_NOTE
        )
    }
}
