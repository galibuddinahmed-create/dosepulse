package com.galib.dosepulse.domain

import com.galib.dosepulse.model.AnchorType
import com.galib.dosepulse.model.BedsheetStatus
import com.galib.dosepulse.model.DoseRecord
import com.galib.dosepulse.model.DoseStatus
import com.galib.dosepulse.model.DriftLevel
import com.galib.dosepulse.model.DriftWarningStatus
import com.galib.dosepulse.model.UserSettings
import java.time.LocalDate
import java.time.ZonedDateTime

/**
 * Evaluates early-warning depression & anxiety avoidance signals across all 4 core anchors:
 * 1. Daily Supplements
 * 2. Daily Shower
 * 3. Healthy Home-Cooked Meal
 * 4. Weekly Bedsheet Change
 *
 * Designed to surface factual, compassionate, low-friction prompts before avoidance snowballs.
 */
object DriftWarningCalculator {

    fun calculate(
        settings: UserSettings,
        records: List<DoseRecord>,
        bedsheetStatus: BedsheetStatus,
        now: ZonedDateTime = ZonedDateTime.now()
    ): DriftWarningStatus {
        val today = now.toLocalDate()
        val enabledDaily = AnchorType.dailyAnchors.filter { settings.scheduleFor(it).enabled }
        val recordsByAnchor = records.groupBy { it.anchorType }

        val todayByAnchor = records
            .filter { it.date == today }
            .associateBy { it.anchorType }

        val dailyDoneCount = enabledDaily.count { todayByAnchor[it]?.status == DoseStatus.TAKEN }
        val dailySkippedToday = enabledDaily.filter { todayByAnchor[it]?.status == DoseStatus.SKIPPED }
        val pendingDaily = enabledDaily.filter { todayByAnchor[it] == null }

        val signals = mutableListOf<String>()
        var severityPoints = 0

        // 1. Check each enabled daily anchor for recent skips or multi-day gaps
        for (anchor in enabledDaily) {
            val anchorRecs = recordsByAnchor[anchor].orEmpty()
            val byDate = anchorRecs.associateBy { it.date }
            val todayRec = byDate[today]
            val yesterdayRec = byDate[today.minusDays(1)]
            val twoDaysAgoRec = byDate[today.minusDays(2)]

            if (todayRec?.status == DoseStatus.SKIPPED) {
                signals += "${anchor.shortTitle} skipped today"
                severityPoints += 1
            }

            // Consecutive days skipped or missed (only count unlogged days on/after the user started tracking this anchor)
            val earliestDate = anchorRecs.minOfOrNull { it.date }
            val yesterday = today.minusDays(1)
            val twoDaysAgo = today.minusDays(2)

            val trackedByYesterday = earliestDate != null && !yesterday.isBefore(earliestDate)
            val trackedByTwoDaysAgo = earliestDate != null && !twoDaysAgo.isBefore(earliestDate)

            val missedYesterday = yesterdayRec == null && trackedByYesterday
            val skippedYesterday = yesterdayRec?.status == DoseStatus.SKIPPED
            val missedOrSkippedTwoDaysAgo = (twoDaysAgoRec == null && trackedByTwoDaysAgo) ||
                twoDaysAgoRec?.status == DoseStatus.SKIPPED

            if ((skippedYesterday || missedYesterday) && todayRec?.status != DoseStatus.TAKEN) {
                if (missedOrSkippedTwoDaysAgo) {
                    signals += "${anchor.shortTitle} missed 2+ days in a row"
                    severityPoints += 2
                } else if (skippedYesterday) {
                    signals += "${anchor.shortTitle} was skipped yesterday"
                    severityPoints += 1
                }
            }
        }

        // 2. Check periodic anchors (Dandruff Shampoo every 4th day + Weekly Bedsheet)
        val shampooStatus = BedsheetCycleCalculator.calculateDandruffShampoo(settings, records, today)
        if (shampooStatus.enabled) {
            when {
                shampooStatus.daysOverdue >= 2 -> {
                    signals += "Dandruff shampoo overdue by ${shampooStatus.daysOverdue} days"
                    severityPoints += 1
                }
                shampooStatus.skippedToday -> {
                    signals += "Dandruff shampoo skipped today"
                    severityPoints += 1
                }
            }
        }

        if (bedsheetStatus.enabled) {
            when {
                bedsheetStatus.daysOverdue >= 3 -> {
                    signals += "Bedsheet overdue by ${bedsheetStatus.daysOverdue} days"
                    severityPoints += 2
                }
                bedsheetStatus.daysOverdue in 1..2 -> {
                    signals += "Bedsheet overdue by ${bedsheetStatus.daysOverdue} day${if (bedsheetStatus.daysOverdue == 1) "" else "s"}"
                    severityPoints += 1
                }
                bedsheetStatus.skippedToday -> {
                    signals += "Bedsheet change skipped today"
                    severityPoints += 1
                }
            }
        }

        // 3. Evening stall check: past 6 PM with 0 daily anchors done yet
        if (enabledDaily.isNotEmpty() &&
            dailyDoneCount == 0 &&
            pendingDaily.isNotEmpty() &&
            now.hour >= 18 &&
            dailySkippedToday.isEmpty()
        ) {
            signals += "Evening check-in: 0/${enabledDaily.size} daily anchors logged yet"
            severityPoints += 1
        }

        // Pick the lowest-friction pending anchor to suggest first
        val frictionOrder = listOf(
            AnchorType.SUPPLEMENTS,
            AnchorType.NASAL_SPRAY,
            AnchorType.SHOWER,
            AnchorType.DANDRUFF_SHAMPOO,
            AnchorType.COOKING,
            AnchorType.HOME_MEAL,
            AnchorType.BEDSHEET
        )
        val suggestedNext = frictionOrder.firstOrNull { anchor ->
            when {
                anchor.isDaily -> anchor in pendingDaily
                anchor == AnchorType.DANDRUFF_SHAMPOO -> shampooStatus.needsActionToday
                else -> bedsheetStatus.needsActionToday
            }
        }

        val level = when {
            severityPoints >= 3 -> DriftLevel.SLIP_ALERT
            severityPoints >= 1 -> DriftLevel.EARLY_DRIFT
            else -> DriftLevel.STEADY
        }

        val (headline, guidance) = when (level) {
            DriftLevel.STEADY -> {
                if (enabledDaily.isNotEmpty() &&
                    dailyDoneCount == enabledDaily.size &&
                    !bedsheetStatus.needsActionToday &&
                    !shampooStatus.needsActionToday
                ) {
                    "All Anchors Complete" to "You protected your baseline today. Solid momentum against avoidance."
                } else {
                    "Baseline Holding Steady" to "No drift signals detected. Knock out your remaining anchors as their windows open."
                }
            }
            DriftLevel.EARLY_DRIFT -> {
                val hint = suggestedNext?.let {
                    "Start with the smallest win right now: ${it.actionVerb.lowercase()}."
                } ?: "Be kind to yourself and reset with one small action tomorrow."
                "Early Drift Signal" to "Avoidance starts small. $hint"
            }
            DriftLevel.SLIP_ALERT -> {
                val hint = suggestedNext?.let {
                    "Forget doing everything — just do ONE thing right now: ${it.actionVerb.lowercase()}."
                } ?: "Multiple anchors slipped. Reset with just 1 anchor at your next window."
                "Depression Slip Warning" to "Multiple warning signs are active. $hint"
            }
        }

        return DriftWarningStatus(
            level = level,
            headline = headline,
            guidance = guidance,
            signals = signals.distinct(),
            dailyCompletedCount = dailyDoneCount,
            dailyTotalCount = enabledDaily.size,
            suggestedNextAnchor = suggestedNext
        )
    }
}
