package com.galib.dosepulse.model

import java.time.LocalDate
import java.time.ZonedDateTime

enum class ReminderKind(val wireValue: String) {
    CRITICAL_1("CRITICAL_1"),
    CRITICAL_2("CRITICAL_2"),
    CONSTANT_NAG("CONSTANT_NAG"),
    SNOOZE("SNOOZE");

    companion object {
        fun fromWireValue(value: String?): ReminderKind =
            entries.firstOrNull { it.wireValue == value } ?: CRITICAL_1
    }
}

data class ScheduledReminder(
    val triggerAt: ZonedDateTime,
    val kind: ReminderKind,
    val forDate: LocalDate
) {
    val triggerAtMillis: Long get() = triggerAt.toInstant().toEpochMilli()
}

data class AshwagandhaCycleStatus(
    val enabled: Boolean,
    val isOffWeek: Boolean,
    val isFirstDayOfOffWeek: Boolean,
    val isFirstDayBackOn: Boolean,
    val dayInPhase: Int,
    val totalDaysInPhase: Int,
    val daysRemainingInPhase: Int,
    val cycleNumber: Int,
    val currentPhaseEndDate: LocalDate,
    val nextOffWeekStart: LocalDate,
    val nextOffWeekEnd: LocalDate,
    val upcomingOffWeeks: List<Pair<LocalDate, LocalDate>>,
    val onWeeks: Int,
    val offWeeks: Int
) {
    val progressFraction: Float
        get() = if (totalDaysInPhase <= 0) 0f
        else (dayInPhase.toFloat() / totalDaysInPhase.toFloat()).coerceIn(0f, 1f)
}

data class DoseStats(
    val currentStreakDays: Int,
    val longestStreakDays: Int,
    val totalTaken: Int,
    val totalSkipped: Int,
    val last30DaysTaken: Int,
    val last30DaysSkipped: Int,
    val last30DaysAdherencePercent: Int,
    val hoursSinceLastTaken: Double?,
    val isOver24HoursSinceLastTaken: Boolean
)
