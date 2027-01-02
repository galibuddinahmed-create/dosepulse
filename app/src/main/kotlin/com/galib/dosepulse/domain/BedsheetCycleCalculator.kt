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
 * Computes periodic cycle freshness, due date, and overdue days for multi-day anchors:
 * - [AnchorType.DANDRUFF_SHAMPOO]: every 4th day by default (configurable 2..14 days); due immediately if never logged.
 * - [AnchorType.BEDSHEET]: every 7 days by default (configurable 3..21 days); targets preferred weekday if never logged.
 */
object BedsheetCycleCalculator {

    fun calculate(
        settings: UserSettings,
        records: List<DoseRecord>,
        today: LocalDate = LocalDate.now()
    ): BedsheetStatus = calculatePeriodic(AnchorType.BEDSHEET, settings, records, today)

    fun calculateDandruffShampoo(
        settings: UserSettings,
        records: List<DoseRecord>,
        today: LocalDate = LocalDate.now()
    ): BedsheetStatus = calculatePeriodic(AnchorType.DANDRUFF_SHAMPOO, settings, records, today)

    fun calculatePeriodic(
        anchor: AnchorType,
        settings: UserSettings,
        records: List<DoseRecord>,
        today: LocalDate = LocalDate.now()
    ): BedsheetStatus {
        val enabled: Boolean
        val interval: Int
        val initialTargetDow: DayOfWeek?

        when (anchor) {
            AnchorType.DANDRUFF_SHAMPOO -> {
                enabled = settings.dandruffShampooEnabled
                interval = settings.dandruffShampooIntervalDays.coerceIn(2, 14)
                initialTargetDow = null // Due today until first wash starts the 4-day rhythm
            }
            else -> {
                enabled = settings.bedsheetEnabled
                interval = settings.bedsheetIntervalDays.coerceIn(3, 21)
                initialTargetDow = settings.bedsheetDayOfWeek
            }
        }

        val anchorRecords = records.filter { it.anchorType == anchor }
        val lastDoneDate = anchorRecords
            .filter { it.status == DoseStatus.TAKEN }
            .maxOfOrNull { it.date }

        val skippedToday = anchorRecords.any {
            it.date == today && it.status == DoseStatus.SKIPPED
        }

        val nextDueDate: LocalDate = when {
            lastDoneDate != null -> lastDoneDate.plusDays(interval.toLong())
            initialTargetDow != null -> today.with(TemporalAdjusters.nextOrSame(initialTargetDow))
            else -> today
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
            enabled = enabled,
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
