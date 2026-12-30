package com.galib.dosepulse.domain

import com.galib.dosepulse.model.AnchorType
import com.galib.dosepulse.model.DoseRecord
import com.galib.dosepulse.model.ReminderKind
import com.galib.dosepulse.model.ScheduledReminder
import com.galib.dosepulse.model.UserSettings
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * Pure scheduling engine across all 4 depression/anxiety avoidance anchors:
 * - 3 daily anchors (Supplements, Shower, Home-Cooked Meal), each with 2 configurable critical times.
 * - 1 weekly anchor (Change Bedsheet), due every N days (default 7) with 2 reminder windows & daily nagging once due/overdue.
 *
 * Per-anchor [lastNotifiedMillisByAnchor] keeps each anchor's constant-nag cadence strictly independent
 * so firing or completing one anchor never resets or delays nagging for another pending anchor.
 */
object ReminderScheduleCalculator {

    /** 60-second guard prevents double-firing if AlarmManager wakes slightly early due to clock drift. */
    private const val MIN_LEAD_SECONDS = 60L

    /** Legacy single-anchor helper kept for direct unit testing of Supplements logic. */
    fun computeNextReminder(
        now: ZonedDateTime,
        settings: UserSettings,
        todayRecord: DoseRecord?,
        snoozeUntilEpochMillis: Long? = null,
        lastNotifiedEpochMillis: Long? = null
    ): ScheduledReminder? {
        val records = listOfNotNull(todayRecord)
        return computeNextReminderForAnchor(
            anchor = AnchorType.SUPPLEMENTS,
            now = now,
            settings = settings,
            records = records,
            snoozeUntilEpochMillis = snoozeUntilEpochMillis,
            lastNotifiedEpochMillis = lastNotifiedEpochMillis
        )
    }

    /** Computes the earliest upcoming reminder across all 4 enabled anchors. */
    fun computeNextAlarmAcrossAnchors(
        now: ZonedDateTime,
        settings: UserSettings,
        records: List<DoseRecord>,
        snoozeByAnchor: Map<AnchorType, Long> = emptyMap(),
        lastNotifiedByAnchor: Map<AnchorType, Long> = emptyMap()
    ): ScheduledReminder? {
        if (!settings.remindersEnabled) return null

        return AnchorType.entries
            .mapNotNull { anchor ->
                computeNextReminderForAnchor(
                    anchor = anchor,
                    now = now,
                    settings = settings,
                    records = records,
                    snoozeUntilEpochMillis = snoozeByAnchor[anchor],
                    lastNotifiedEpochMillis = lastNotifiedByAnchor[anchor]
                )
            }
            .minWithOrNull(
                compareBy<ScheduledReminder> { it.triggerAtMillis }
                    .thenBy { priorityRank(it.kind) }
                    .thenBy { it.anchorType.ordinal }
            )
    }

    /**
     * Determines which anchors are due RIGHT NOW when an alarm fires at [now].
     * Uses the same 60-second tolerance so simultaneous anchors (e.g., two reminders at 09:00)
     * both fire cleanly in the same wake-up.
     */
    fun findDueAnchorsNow(
        now: ZonedDateTime,
        settings: UserSettings,
        records: List<DoseRecord>,
        snoozeByAnchor: Map<AnchorType, Long> = emptyMap(),
        lastNotifiedByAnchor: Map<AnchorType, Long> = emptyMap(),
        triggeredAnchorHint: AnchorType? = null,
        triggeredKindHint: ReminderKind? = null
    ): List<Pair<AnchorType, ReminderKind>> {
        if (!settings.remindersEnabled) return emptyList()

        val zone = now.zone
        val today = now.toLocalDate()
        val due = mutableListOf<Pair<AnchorType, ReminderKind>>()

        for (anchor in AnchorType.entries) {
            val config = settings.scheduleFor(anchor)
            if (!config.enabled) continue

            if (!isAnchorActiveForDate(anchor, today, settings, records)) continue

            // Respect active snooze if still >60s in the future
            val snoozeMillis = snoozeByAnchor[anchor]
            if (snoozeMillis != null && snoozeMillis > 0L) {
                val snoozeZdt = Instant.ofEpochMilli(snoozeMillis).atZone(zone)
                if (snoozeZdt.isAfter(now.plusSeconds(MIN_LEAD_SECONDS))) {
                    continue
                }
                if (snoozeZdt.toLocalDate() == today && !snoozeZdt.isAfter(now.plusSeconds(MIN_LEAD_SECONDS))) {
                    due += anchor to ReminderKind.SNOOZE
                    continue
                }
            }

            val sortedTimes = config.sortedTimes()
            val firstToday = ZonedDateTime.of(today, sortedTimes.first().toLocalTime(), zone)
            val secondToday = sortedTimes.getOrNull(1)?.let { ZonedDateTime.of(today, it.toLocalTime(), zone) }
            val lastNotifiedToday = lastNotifiedByAnchor[anchor]
                ?.takeIf { it > 0L }
                ?.let { Instant.ofEpochMilli(it).atZone(zone) }
                ?.takeIf { it.toLocalDate() == today }

            // Haven't reached Critical Time 1 today yet
            if (now.plusSeconds(MIN_LEAD_SECONDS).isBefore(firstToday)) {
                continue
            }

            // Did we already notify very recently (< 2 min ago)? Skip to prevent double-fires.
            if (lastNotifiedToday != null && lastNotifiedToday.plusSeconds(120).isAfter(now)) {
                continue
            }

            // Check Critical Time 2 arrival
            if (secondToday != null &&
                !now.plusSeconds(MIN_LEAD_SECONDS).isBefore(secondToday) &&
                (lastNotifiedToday == null || lastNotifiedToday.isBefore(secondToday.minusSeconds(MIN_LEAD_SECONDS)))
            ) {
                due += anchor to ReminderKind.CRITICAL_2
                continue
            }

            // First notification of the day (Critical Time 1)
            if (lastNotifiedToday == null) {
                due += anchor to ReminderKind.CRITICAL_1
                continue
            }

            // Constant nag interval elapsed since last notification today
            if (settings.constantNagEnabled && settings.nagIntervalMinutes > 0) {
                val interval = settings.nagIntervalMinutes.coerceIn(5, 240).toLong()
                val nextNag = lastNotifiedToday.plusMinutes(interval)
                if (!now.plusSeconds(MIN_LEAD_SECONDS).isBefore(nextNag)) {
                    due += anchor to ReminderKind.CONSTANT_NAG
                    continue
                }
            }

            // Fallback: if this specific anchor was explicitly scheduled for this alarm instant
            if (anchor == triggeredAnchorHint && triggeredKindHint != null) {
                due += anchor to triggeredKindHint
            }
        }

        return due
    }

    fun computeNextReminderForAnchor(
        anchor: AnchorType,
        now: ZonedDateTime,
        settings: UserSettings,
        records: List<DoseRecord>,
        snoozeUntilEpochMillis: Long? = null,
        lastNotifiedEpochMillis: Long? = null
    ): ScheduledReminder? {
        if (!settings.remindersEnabled) return null
        val config = settings.scheduleFor(anchor)
        if (!config.enabled) return null

        val zone = now.zone
        val today = now.toLocalDate()
        val sortedTimes = config.sortedTimes()
        val firstTime = sortedTimes.first()
        val secondTime = sortedTimes.getOrNull(1)

        // Check whether this anchor needs reminders today or on a future date
        if (anchor.isWeekly) {
            val bedsheet = BedsheetCycleCalculator.calculate(settings, records, today)
            if (!bedsheet.isDueToday && !bedsheet.isOverdue) {
                return ScheduledReminder(
                    anchorType = anchor,
                    triggerAt = ZonedDateTime.of(bedsheet.nextDueDate, firstTime.toLocalTime(), zone),
                    kind = ReminderKind.CRITICAL_1,
                    forDate = bedsheet.nextDueDate
                )
            }
            if (bedsheet.skippedToday) {
                val tomorrow = today.plusDays(1)
                return ScheduledReminder(
                    anchorType = anchor,
                    triggerAt = ZonedDateTime.of(tomorrow, firstTime.toLocalTime(), zone),
                    kind = ReminderKind.CRITICAL_1,
                    forDate = tomorrow
                )
            }
        } else {
            val todayRecord = records.firstOrNull {
                it.anchorType == anchor && it.dateIso == today.toString()
            }
            if (todayRecord != null) {
                val tomorrow = today.plusDays(1)
                return ScheduledReminder(
                    anchorType = anchor,
                    triggerAt = ZonedDateTime.of(tomorrow, firstTime.toLocalTime(), zone),
                    kind = ReminderKind.CRITICAL_1,
                    forDate = tomorrow
                )
            }
        }

        val threshold = now.plusSeconds(MIN_LEAD_SECONDS)
        val firstToday = ZonedDateTime.of(today, firstTime.toLocalTime(), zone)
        val secondToday = secondTime?.let { ZonedDateTime.of(today, it.toLocalTime(), zone) }
        val tomorrow = today.plusDays(1)
        val firstTomorrow = ZonedDateTime.of(tomorrow, firstTime.toLocalTime(), zone)

        // Active snooze takes precedence while still in the future today.
        val snoozeTime = snoozeUntilEpochMillis
            ?.takeIf { it > 0L }
            ?.let { Instant.ofEpochMilli(it).atZone(zone) }
            ?.takeIf { it.isAfter(threshold) && it.toLocalDate() == today }

        if (snoozeTime != null) {
            return ScheduledReminder(
                anchorType = anchor,
                triggerAt = snoozeTime,
                kind = ReminderKind.SNOOZE,
                forDate = today
            )
        }

        // Before Critical Time 1 today.
        if (firstToday.isAfter(threshold)) {
            return ScheduledReminder(
                anchorType = anchor,
                triggerAt = firstToday,
                kind = ReminderKind.CRITICAL_1,
                forDate = today
            )
        }

        // At or after Critical Time 1 today, anchor still pending.
        val candidates = mutableListOf<ScheduledReminder>()

        if (secondToday != null && secondToday.isAfter(threshold)) {
            candidates += ScheduledReminder(
                anchorType = anchor,
                triggerAt = secondToday,
                kind = ReminderKind.CRITICAL_2,
                forDate = today
            )
        }

        if (settings.constantNagEnabled && settings.nagIntervalMinutes > 0) {
            val interval = settings.nagIntervalMinutes.coerceIn(5, 240).toLong()
            val lastNotifiedToday = lastNotifiedEpochMillis
                ?.takeIf { it > 0L }
                ?.let { Instant.ofEpochMilli(it).atZone(zone) }
                ?.takeIf { it.toLocalDate() == today }

            val baseTime = lastNotifiedToday ?: now
            var nextNag = baseTime.plusMinutes(interval).withSecond(0).withNano(0)
            if (!nextNag.isAfter(threshold)) {
                nextNag = now.plusMinutes(interval).withSecond(0).withNano(0)
            }
            if (nextNag.toLocalDate() == today && nextNag.isAfter(threshold)) {
                candidates += ScheduledReminder(
                    anchorType = anchor,
                    triggerAt = nextNag,
                    kind = ReminderKind.CONSTANT_NAG,
                    forDate = today
                )
            }
        }

        candidates += ScheduledReminder(
            anchorType = anchor,
            triggerAt = firstTomorrow,
            kind = ReminderKind.CRITICAL_1,
            forDate = tomorrow
        )

        return candidates.minWith(
            compareBy<ScheduledReminder> { it.triggerAtMillis }
                .thenBy { priorityRank(it.kind) }
        )
    }

    private fun isAnchorActiveForDate(
        anchor: AnchorType,
        today: LocalDate,
        settings: UserSettings,
        records: List<DoseRecord>
    ): Boolean {
        return if (anchor.isWeekly) {
            val bedsheet = BedsheetCycleCalculator.calculate(settings, records, today)
            bedsheet.needsActionToday
        } else {
            records.none { it.anchorType == anchor && it.dateIso == today.toString() }
        }
    }

    private fun priorityRank(kind: ReminderKind): Int = when (kind) {
        ReminderKind.CRITICAL_1 -> 0
        ReminderKind.CRITICAL_2 -> 1
        ReminderKind.SNOOZE -> 2
        ReminderKind.CONSTANT_NAG -> 3
    }

    fun computeSnoozeTargetMillis(
        nowEpochMillis: Long,
        snoozeMinutes: Int,
        zone: ZoneId = ZoneId.systemDefault()
    ): Long {
        val safeMinutes = snoozeMinutes.coerceIn(5, 180).toLong()
        val nowZoned = Instant.ofEpochMilli(nowEpochMillis).atZone(zone)
        return nowZoned.plusMinutes(safeMinutes).toInstant().toEpochMilli()
    }
}
