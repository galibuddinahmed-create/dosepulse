package com.galib.dosepulse.model

import java.time.LocalDate
import java.time.ZonedDateTime

enum class ReminderKind(val wireValue: String) {
    CRITICAL_1("CRITICAL_1"),
    CRITICAL_2("CRITICAL_2"),
    CONSTANT_NAG("CONSTANT_NAG"),
    INTENSE_NAG("INTENSE_NAG"),
    SNOOZE("SNOOZE");

    val isIntenseTrigger: Boolean
        get() = this == CRITICAL_2 || this == INTENSE_NAG

    companion object {
        fun fromWireValue(value: String?): ReminderKind =
            entries.firstOrNull { it.wireValue == value } ?: CRITICAL_1
    }
}

data class ScheduledReminder(
    val anchorType: AnchorType = AnchorType.SUPPLEMENTS,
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

data class BedsheetStatus(
    val enabled: Boolean,
    val lastChangedDate: LocalDate?,
    val nextDueDate: LocalDate,
    val intervalDays: Int,
    val daysSinceLastChange: Int?,
    val daysUntilDue: Int,
    val daysOverdue: Int,
    val isDueToday: Boolean,
    val isOverdue: Boolean,
    val skippedToday: Boolean
) {
    val needsActionToday: Boolean
        get() = enabled && (isDueToday || isOverdue) && !skippedToday

    val freshnessFraction: Float
        get() {
            if (intervalDays <= 0) return 0f
            val elapsed = daysSinceLastChange ?: return 0f
            return (1f - (elapsed.toFloat() / intervalDays.toFloat())).coerceIn(0f, 1f)
        }
}

enum class DriftLevel {
    STEADY,
    EARLY_DRIFT,
    SLIP_ALERT
}

data class DriftWarningStatus(
    val level: DriftLevel,
    val headline: String,
    val guidance: String,
    val signals: List<String>,
    val dailyCompletedCount: Int,
    val dailyTotalCount: Int,
    val suggestedNextAnchor: AnchorType?
)

data class DoseStats(
    val currentStreakDays: Int,
    val longestStreakDays: Int,
    val totalTaken: Int,
    val totalSkipped: Int,
    val last30DaysTaken: Int,
    val last30DaysSkipped: Int,
    val last30DaysAdherencePercent: Int,
    val hoursSinceLastTaken: Double?,
    val isOver24HoursSinceLastTaken: Boolean,
    val consecutiveDaysMissedOrSkipped: Int = 0
)
