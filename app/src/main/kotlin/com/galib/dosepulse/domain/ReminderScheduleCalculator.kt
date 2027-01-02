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
 * Pure scheduling engine across all 6 depression/anxiety avoidance anchors:
 * - 5 daily anchors (Supplements, Allergy Nasal Spray, Shower, Cooking, Home-Cooked Meal),
 *   each with 2 configurable reminder windows.
 * - 1 weekly anchor (Change Bedsheet), due every N days (default 7) with 2 reminder windows & daily nagging once overdue.
 *
 * Escalation behavior:
 * - Window 1 -> standard notification + daytime constant nagging every [UserSettings.nagIntervalMinutes] (default 30m).
 * - Window 2 (e.g., 9:00 PM) and AFTER Window 2 -> if [UserSettings.intenseAlarmAfterWindow2] is enabled,
 *   escalates to a full-screen ringing alarm ([ReminderKind.CRITICAL_2] and [ReminderKind.INTENSE_NAG])
 *   repeating every [UserSettings.intenseNagIntervalMinutes] (default 10m) until acknowledged (Done or Skipped)!
 */
object ReminderScheduleCalculator {

    /** 60-second guard prevents double-firing if AlarmManager wakes slightly early due to clock drift. */
    private const val MIN_LEAD_SECONDS = 60L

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
     * Returns whether an anchor has already passed its 2nd daily window today and is eligible for intense escalation.
     */
    fun isPastSecondWindowToday(
        anchor: AnchorType,
        now: ZonedDateTime,
        settings: UserSettings
    ): Boolean {
        val sortedTimes = settings.scheduleFor(anchor).sortedTimes()
        val secondTime = sortedTimes.getOrNull(1) ?: return false
        val secondToday = ZonedDateTime.of(now.toLocalDate(), secondTime.toLocalTime(), now.zone)
        return !now.plusSeconds(MIN_LEAD_SECONDS).isBefore(secondToday)
    }

    /**
     * Determines which anchors are due RIGHT NOW when an alarm fires at [now].
     * Also returns whether intense escalation applies for each due anchor.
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

            val sortedTimes = config.sortedTimes()
            val firstToday = ZonedDateTime.of(today, sortedTimes.first().toLocalTime(), zone)
            val secondToday = sortedTimes.getOrNull(1)?.let { ZonedDateTime.of(today, it.toLocalTime(), zone) }
            val pastSecondWindow = secondToday != null && !now.plusSeconds(MIN_LEAD_SECONDS).isBefore(secondToday)

            // Respect active snooze if still >60s in the future
            val snoozeMillis = snoozeByAnchor[anchor]
            if (snoozeMillis != null && snoozeMillis > 0L) {
                val snoozeZdt = Instant.ofEpochMilli(snoozeMillis).atZone(zone)
                if (snoozeZdt.isAfter(now.plusSeconds(MIN_LEAD_SECONDS))) {
                    continue
                }
                if (snoozeZdt.toLocalDate() == today && !snoozeZdt.isAfter(now.plusSeconds(MIN_LEAD_SECONDS))) {
                    val kind = if (pastSecondWindow && settings.intenseAlarmAfterWindow2) {
                        ReminderKind.INTENSE_NAG
                    } else {
                        ReminderKind.SNOOZE
                    }
                    due += anchor to kind
                    continue
                }
            }

            val lastNotifiedToday = lastNotifiedByAnchor[anchor]
                ?.takeIf { it > 0L }
                ?.let { Instant.ofEpochMilli(it).atZone(zone) }
                ?.takeIf { it.toLocalDate() == today }

            // Haven't reached Critical Time 1 today yet
            if (now.plusSeconds(MIN_LEAD_SECONDS).isBefore(firstToday)) {
                continue
            }

            // Guard against double-firing within 2 minutes of last notification
            if (lastNotifiedToday != null && lastNotifiedToday.plusSeconds(120).isAfter(now)) {
                continue
            }

            // Critical Time 2 arrival
            if (secondToday != null &&
                pastSecondWindow &&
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

            // Follow-up nagging (uses faster intense interval once past Window 2!)
            val nagEnabled = settings.constantNagEnabled || (pastSecondWindow && settings.intenseAlarmAfterWindow2)
            if (nagEnabled) {
                val interval = if (pastSecondWindow && settings.intenseAlarmAfterWindow2) {
                    settings.intenseNagIntervalMinutes.coerceIn(5, 120).toLong()
                } else {
                    settings.nagIntervalMinutes.coerceIn(5, 240).toLong()
                }
                val nextNag = lastNotifiedToday.plusMinutes(interval)
                if (!now.plusSeconds(MIN_LEAD_SECONDS).isBefore(nextNag)) {
                    val kind = if (pastSecondWindow && settings.intenseAlarmAfterWindow2) {
                        ReminderKind.INTENSE_NAG
                    } else {
                        ReminderKind.CONSTANT_NAG
                    }
                    due += anchor to kind
                    continue
                }
            }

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

        if (anchor.isPeriodic) {
            val periodic = BedsheetCycleCalculator.calculatePeriodic(anchor, settings, records, today)
            if (!periodic.isDueToday && !periodic.isOverdue) {
                return ScheduledReminder(
                    anchorType = anchor,
                    triggerAt = ZonedDateTime.of(periodic.nextDueDate, firstTime.toLocalTime(), zone),
                    kind = ReminderKind.CRITICAL_1,
                    forDate = periodic.nextDueDate
                )
            }
            if (periodic.skippedToday) {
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
        val pastSecondWindow = secondToday != null && !threshold.isBefore(secondToday)

        // Active snooze takes precedence while still in the future today.
        val snoozeTime = snoozeUntilEpochMillis
            ?.takeIf { it > 0L }
            ?.let { Instant.ofEpochMilli(it).atZone(zone) }
            ?.takeIf { it.isAfter(threshold) && it.toLocalDate() == today }

        if (snoozeTime != null) {
            val snoozeIsIntense = secondToday != null &&
                settings.intenseAlarmAfterWindow2 &&
                !snoozeTime.isBefore(secondToday)
            return ScheduledReminder(
                anchorType = anchor,
                triggerAt = snoozeTime,
                kind = if (snoozeIsIntense) ReminderKind.INTENSE_NAG else ReminderKind.SNOOZE,
                forDate = today
            )
        }

        // Before Window 1 today.
        if (firstToday.isAfter(threshold)) {
            return ScheduledReminder(
                anchorType = anchor,
                triggerAt = firstToday,
                kind = ReminderKind.CRITICAL_1,
                forDate = today
            )
        }

        // At or after Window 1 today, anchor still pending.
        val candidates = mutableListOf<ScheduledReminder>()

        if (secondToday != null && secondToday.isAfter(threshold)) {
            candidates += ScheduledReminder(
                anchorType = anchor,
                triggerAt = secondToday,
                kind = ReminderKind.CRITICAL_2,
                forDate = today
            )
        }

        val shouldNag = if (pastSecondWindow && settings.intenseAlarmAfterWindow2) {
            settings.intenseNagIntervalMinutes > 0
        } else {
            settings.constantNagEnabled && settings.nagIntervalMinutes > 0
        }

        if (shouldNag) {
            val isIntense = pastSecondWindow && settings.intenseAlarmAfterWindow2
            val interval = if (isIntense) {
                settings.intenseNagIntervalMinutes.coerceIn(5, 120).toLong()
            } else {
                settings.nagIntervalMinutes.coerceIn(5, 240).toLong()
            }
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
                    kind = if (isIntense) ReminderKind.INTENSE_NAG else ReminderKind.CONSTANT_NAG,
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
        return if (anchor.isPeriodic) {
            val periodic = BedsheetCycleCalculator.calculatePeriodic(anchor, settings, records, today)
            periodic.needsActionToday
        } else {
            records.none { it.anchorType == anchor && it.dateIso == today.toString() }
        }
    }

    private fun priorityRank(kind: ReminderKind): Int = when (kind) {
        ReminderKind.CRITICAL_2 -> 0
        ReminderKind.INTENSE_NAG -> 1
        ReminderKind.CRITICAL_1 -> 2
        ReminderKind.SNOOZE -> 3
        ReminderKind.CONSTANT_NAG -> 4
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
