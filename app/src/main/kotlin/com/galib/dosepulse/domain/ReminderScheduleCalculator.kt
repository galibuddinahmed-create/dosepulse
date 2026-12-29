package com.galib.dosepulse.domain

import com.galib.dosepulse.model.DoseRecord
import com.galib.dosepulse.model.ReminderKind
import com.galib.dosepulse.model.ScheduledReminder
import com.galib.dosepulse.model.UserSettings
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * Pure scheduling engine for DosePulse's once-per-24h supplement reminders:
 *
 * - User defines 2 critical times in a day (automatically ordered chronologically).
 * - If today's dose is already resolved (TAKEN or SKIPPED), the next reminder is Critical Time 1 tomorrow.
 * - If today's dose is PENDING:
 *   1. Before Critical Time 1 -> schedule Critical Time 1 today.
 *   2. At or after Critical Time 1:
 *      - If a Snooze timestamp is in the future (and still today), honor the Snooze time unless
 *        Critical Time 2 falls even earlier (rare, e.g. long snooze across Critical Time 2).
 *      - If Constant Reminder (Nag) is enabled, schedule follow-up nudges every `nagIntervalMinutes`
 *        until resolved or end of day, still prioritizing Critical Time 2 when it arrives.
 *      - Once past midnight (or no nag left today), schedule Critical Time 1 tomorrow.
 */
object ReminderScheduleCalculator {

    /** 60-second guard prevents double-firing if AlarmManager wakes slightly early due to clock drift. */
    private const val MIN_LEAD_SECONDS = 60L

    fun computeNextReminder(
        now: ZonedDateTime,
        settings: UserSettings,
        todayRecord: DoseRecord?,
        snoozeUntilEpochMillis: Long? = null
    ): ScheduledReminder? {
        if (!settings.remindersEnabled) return null

        val zone = now.zone
        val today = now.toLocalDate()
        val sortedTimes = settings.sortedCriticalTimes()
        val firstTime = sortedTimes.first()
        val secondTime = sortedTimes.getOrNull(1)

        // If today's dose is already Taken or Skipped -> schedule tomorrow's Critical Time 1.
        if (todayRecord != null && todayRecord.dateIso == today.toString()) {
            val tomorrow = today.plusDays(1)
            return ScheduledReminder(
                triggerAt = ZonedDateTime.of(tomorrow, firstTime.toLocalTime(), zone),
                kind = ReminderKind.CRITICAL_1,
                forDate = tomorrow
            )
        }

        val threshold = now.plusSeconds(MIN_LEAD_SECONDS)
        val firstToday = ZonedDateTime.of(today, firstTime.toLocalTime(), zone)
        val secondToday = secondTime?.let { ZonedDateTime.of(today, it.toLocalTime(), zone) }
        val tomorrow = today.plusDays(1)
        val firstTomorrow = ZonedDateTime.of(tomorrow, firstTime.toLocalTime(), zone)

        // Check active snooze first (only valid if still in the future today).
        val snoozeTime = snoozeUntilEpochMillis
            ?.takeIf { it > 0L }
            ?.let { Instant.ofEpochMilli(it).atZone(zone) }
            ?.takeIf { it.isAfter(threshold) && it.toLocalDate() == today }

        if (snoozeTime != null) {
            return ScheduledReminder(
                triggerAt = snoozeTime,
                kind = ReminderKind.SNOOZE,
                forDate = today
            )
        }

        // Case 1: Before Critical Time 1 today.
        if (firstToday.isAfter(threshold)) {
            return ScheduledReminder(
                triggerAt = firstToday,
                kind = ReminderKind.CRITICAL_1,
                forDate = today
            )
        }

        // Case 2: At or after Critical Time 1 today, dose still PENDING.
        val candidates = mutableListOf<ScheduledReminder>()

        if (secondToday != null && secondToday.isAfter(threshold)) {
            candidates += ScheduledReminder(
                triggerAt = secondToday,
                kind = ReminderKind.CRITICAL_2,
                forDate = today
            )
        }

        if (settings.constantNagEnabled && settings.nagIntervalMinutes > 0) {
            val interval = settings.nagIntervalMinutes.coerceIn(5, 240).toLong()
            val nextNag = now.plusMinutes(interval).withSecond(0).withNano(0)
            // Keep nags within the same calendar day; after midnight, wait for tomorrow's Critical Time 1.
            if (nextNag.toLocalDate() == today && nextNag.isAfter(threshold)) {
                candidates += ScheduledReminder(
                    triggerAt = nextNag,
                    kind = ReminderKind.CONSTANT_NAG,
                    forDate = today
                )
            }
        }

        // Always include tomorrow's Critical Time 1 as the fallback floor.
        candidates += ScheduledReminder(
            triggerAt = firstTomorrow,
            kind = ReminderKind.CRITICAL_1,
            forDate = tomorrow
        )

        // Pick the earliest candidate; on tie prefer CRITICAL_2 over CONSTANT_NAG.
        return candidates.minWith(
            compareBy<ScheduledReminder> { it.triggerAtMillis }
                .thenBy { priorityRank(it.kind) }
        )
    }

    private fun priorityRank(kind: ReminderKind): Int = when (kind) {
        ReminderKind.CRITICAL_1 -> 0
        ReminderKind.CRITICAL_2 -> 1
        ReminderKind.SNOOZE -> 2
        ReminderKind.CONSTANT_NAG -> 3
    }

    fun isPastFirstCriticalTimeToday(
        now: ZonedDateTime,
        settings: UserSettings
    ): Boolean {
        val firstTime = settings.sortedCriticalTimes().first()
        val firstToday = ZonedDateTime.of(now.toLocalDate(), firstTime.toLocalTime(), now.zone)
        return !now.isBefore(firstToday)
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
