package com.galib.dosepulse.domain

import com.galib.dosepulse.model.AnchorType
import com.galib.dosepulse.model.DoseRecord
import com.galib.dosepulse.model.DoseStats
import com.galib.dosepulse.model.DoseStatus
import java.time.LocalDate
import kotlin.math.roundToInt

/**
 * Pure calculator for streaks, 30-day adherence, taken/skipped totals, and 24-hour elapsed tracking.
 * Works safely both for a single [AnchorType] and for aggregated multi-anchor record lists.
 */
object DoseStatsCalculator {

    fun calculateForAnchor(
        anchor: AnchorType,
        allRecords: List<DoseRecord>,
        today: LocalDate = LocalDate.now(),
        nowEpochMillis: Long = System.currentTimeMillis()
    ): DoseStats {
        val filtered = allRecords.filter { it.anchorType == anchor }
        return calculate(filtered, today, nowEpochMillis)
    }

    fun calculate(
        records: List<DoseRecord>,
        today: LocalDate = LocalDate.now(),
        nowEpochMillis: Long = System.currentTimeMillis()
    ): DoseStats {
        // Group by date so multiple anchors on the same date never overwrite each other.
        val byDate = records.groupBy { it.date }

        fun dayAggregateStatus(date: LocalDate): DoseStatus? {
            val dayRecs = byDate[date] ?: return null
            return if (dayRecs.any { it.status == DoseStatus.TAKEN }) {
                DoseStatus.TAKEN
            } else {
                DoseStatus.SKIPPED
            }
        }

        val totalTaken = records.count { it.status == DoseStatus.TAKEN }
        val totalSkipped = records.count { it.status == DoseStatus.SKIPPED }

        // Current streak: consecutive days with >= 1 TAKEN ending at today, or yesterday if today is still pending.
        val todayStatus = dayAggregateStatus(today)
        val streakAnchor: LocalDate? = when (todayStatus) {
            DoseStatus.TAKEN -> today
            null -> today.minusDays(1)
            DoseStatus.SKIPPED -> null
        }

        var currentStreak = 0
        if (streakAnchor != null) {
            var cursor: LocalDate = streakAnchor
            while (dayAggregateStatus(cursor) == DoseStatus.TAKEN) {
                currentStreak++
                cursor = cursor.minusDays(1)
            }
        }

        // Longest streak across all recorded history
        val takenDatesSorted = records
            .filter { it.status == DoseStatus.TAKEN }
            .map { it.date }
            .distinct()
            .sorted()

        var longestStreak = 0
        var run = 0
        var prevDate: LocalDate? = null
        for (d in takenDatesSorted) {
            run = if (prevDate != null && prevDate.plusDays(1) == d) run + 1 else 1
            if (run > longestStreak) longestStreak = run
            prevDate = d
        }

        // Last 30 days (inclusive of today)
        val windowStart = today.minusDays(29)
        val last30 = records.filter { !it.date.isBefore(windowStart) && !it.date.isAfter(today) }
        val last30Taken = last30.count { it.status == DoseStatus.TAKEN }
        val last30Skipped = last30.count { it.status == DoseStatus.SKIPPED }
        val last30Logged = last30Taken + last30Skipped
        val adherencePercent = if (last30Logged == 0) {
            0
        } else {
            ((last30Taken.toDouble() / last30Logged.toDouble()) * 100.0).roundToInt()
        }

        val lastTakenMillis = records
            .filter { it.status == DoseStatus.TAKEN }
            .maxOfOrNull { it.loggedAtEpochMillis }

        val hoursSinceLastTaken = lastTakenMillis?.let { ts ->
            ((nowEpochMillis - ts).coerceAtLeast(0L)).toDouble() / 3_600_000.0
        }

        val isOver24h = hoursSinceLastTaken != null && hoursSinceLastTaken >= 24.0

        // Consecutive recent days skipped/missed (bounded by earliest tracked date)
        var consecutiveMissed = 0
        val earliestDate = records.minOfOrNull { it.date }
        if (earliestDate != null && todayStatus != DoseStatus.TAKEN) {
            var checkDay = if (todayStatus == DoseStatus.SKIPPED) today else today.minusDays(1)
            while (consecutiveMissed < 14 && !checkDay.isBefore(earliestDate)) {
                if (dayAggregateStatus(checkDay) == DoseStatus.TAKEN) break
                consecutiveMissed++
                checkDay = checkDay.minusDays(1)
            }
        }

        return DoseStats(
            currentStreakDays = currentStreak,
            longestStreakDays = longestStreak,
            totalTaken = totalTaken,
            totalSkipped = totalSkipped,
            last30DaysTaken = last30Taken,
            last30DaysSkipped = last30Skipped,
            last30DaysAdherencePercent = adherencePercent,
            hoursSinceLastTaken = hoursSinceLastTaken,
            isOver24HoursSinceLastTaken = isOver24h,
            consecutiveDaysMissedOrSkipped = consecutiveMissed
        )
    }
}
