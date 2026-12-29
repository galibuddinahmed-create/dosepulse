package com.galib.dosepulse.model

import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

data class DailyTime(
    val hour: Int,
    val minute: Int
) : Comparable<DailyTime> {
    init {
        require(hour in 0..23) { "Hour must be in 0..23, was $hour" }
        require(minute in 0..59) { "Minute must be in 0..59, was $minute" }
    }

    val totalMinutes: Int get() = hour * 60 + minute

    fun toLocalTime(): LocalTime = LocalTime.of(hour, minute)

    fun format12Hour(): String =
        toLocalTime().format(DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault()))

    fun format24Hour(): String =
        String.format(Locale.US, "%02d:%02d", hour, minute)

    override fun compareTo(other: DailyTime): Int = totalMinutes.compareTo(other.totalMinutes)
}

data class UserSettings(
    val criticalTime1: DailyTime = DailyTime(8, 0),
    val criticalTime2: DailyTime = DailyTime(20, 0),
    val remindersEnabled: Boolean = true,
    val constantNagEnabled: Boolean = true,
    val nagIntervalMinutes: Int = 30,
    val snoozeMinutes: Int = 15,
    val ashwagandhaEnabled: Boolean = true,
    val ashwagandhaOnWeeks: Int = 4,
    val ashwagandhaOffWeeks: Int = 1,
    val ashwagandhaCycleStartIso: String = LocalDate.now().toString(),
    val supplementStackLabel: String = "Daily Supplements + Ashwagandha",
    val dynamicOledAccent: Boolean = false
) {
    val ashwagandhaCycleStartDate: LocalDate
        get() = runCatching { LocalDate.parse(ashwagandhaCycleStartIso) }
            .getOrElse { LocalDate.now() }

    /** Returns the two critical times in ascending chronological order (deduplicated if equal). */
    fun sortedCriticalTimes(): List<DailyTime> =
        listOf(criticalTime1, criticalTime2).distinct().sorted()
}
