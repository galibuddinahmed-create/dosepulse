package com.galib.dosepulse.model

import java.time.LocalDate

enum class DoseStatus(val dbValue: String) {
    TAKEN("TAKEN"),
    SKIPPED("SKIPPED");

    companion object {
        fun fromDbValue(value: String): DoseStatus =
            entries.firstOrNull { it.dbValue == value } ?: SKIPPED
    }
}

data class DoseRecord(
    val dateIso: String,
    val status: DoseStatus,
    val loggedAtEpochMillis: Long,
    val ashwagandhaSkipped: Boolean = false,
    val ashwagandhaOffWeek: Boolean = false,
    val note: String = ""
) {
    val date: LocalDate
        get() = LocalDate.parse(dateIso)
}
