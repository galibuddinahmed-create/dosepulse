package com.galib.dosepulse.domain

import com.galib.dosepulse.model.AnchorType
import com.galib.dosepulse.model.BedsheetStatus
import com.galib.dosepulse.model.DoseRecord
import com.galib.dosepulse.model.DoseStatus
import com.galib.dosepulse.model.UserSettings
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

/**
 * Computes weekly bedsheet freshness, due date, and overdue days.
 *
 * - If previously changed at [lastChangedDate]: next due date is `lastChangedDate + intervalDays` (default 7).
 * - If never logged before: due on the upcoming (or today's) preferred [UserSettings.bedsheetDayOfWeek].
 */
object BedsheetCycleCalculator {

    fun calculate(
        settings: UserSettings,
        records: List<DoseRecord>,
        today: LocalDate = LocalDate.now()
    ): BedsheetStatus {
        val interval = settings.bedsheetIntervalDays.coerceIn(3, 21)
        val bedsheetRecords = records.filter { it.anchorType == AnchorType.BEDSHEET }
        val lastDoneDate = bedsheetRecords
            .filter { it.status == DoseStatus.TAKEN }
            .maxOfOrNull { it.date }

        val skippedToday = bedsheetRecords.any {
            it.date == today && it.status == DoseStatus.SKIPPED
        }

        val nextDueDate: LocalDate = if (lastDoneDate != null) {
            lastDoneDate.plusDays(interval.toLong())
        } else {
            val targetDow: DayOfWeek = settings.bedsheetDayOfWeek
            today.with(TemporalAdjusters.nextOrSame(targetDow))
        }

        val daysSinceLast = lastDoneDate?.let {
            ChronoUnit.DAYS.between(it, today).toInt().coerceAtLeast(0)
        }
        val diffToDue = ChronoUnit.DAYS.between(today, nextDueDate).toInt()
        val daysUntilDue = diffToDue.coerceAtLeast(0)
        val daysOverdue = (-diffToDue).coerceAtLeast(0)
        val isDueToday = diffToDue == 0
        val isOverdue = diffToDue < 0

        return BedsheetStatus(
            enabled = settings.bedsheetEnabled,
            lastChangedDate = lastDoneDate,
            nextDueDate = nextDueDate,
            intervalDays = interval,
            daysSinceLastChange = daysSinceLast,
            daysUntilDue = daysUntilDue,
            daysOverdue = daysOverdue,
            isDueToday = isDueToday,
            isOverdue = isOverdue,
            skippedToday = skippedToday
        )
    }
}
