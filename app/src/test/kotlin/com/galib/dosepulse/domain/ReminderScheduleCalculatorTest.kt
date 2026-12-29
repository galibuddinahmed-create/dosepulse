package com.galib.dosepulse.domain

import com.galib.dosepulse.model.DailyTime
import com.galib.dosepulse.model.DoseRecord
import com.galib.dosepulse.model.DoseStatus
import com.galib.dosepulse.model.ReminderKind
import com.galib.dosepulse.model.UserSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

class ReminderScheduleCalculatorTest {

    private val zone = ZoneId.of("UTC")
    private val today = LocalDate.of(2026, 12, 29)

    private val defaultSettings = UserSettings(
        criticalTime1 = DailyTime(8, 0),
        criticalTime2 = DailyTime(20, 0),
        remindersEnabled = true,
        constantNagEnabled = true,
        nagIntervalMinutes = 30,
        snoozeMinutes = 15
    )

    @Test
    fun disabledReminders_returnsNull() {
        val now = ZonedDateTime.of(today, LocalTime.of(7, 0), zone)
        val result = ReminderScheduleCalculator.computeNextReminder(
            now = now,
            settings = defaultSettings.copy(remindersEnabled = false),
            todayRecord = null
        )
        assertNull(result)
    }

    @Test
    fun beforeCriticalTime1_schedulesCritical1Today() {
        val now = ZonedDateTime.of(today, LocalTime.of(7, 15), zone)
        val result = ReminderScheduleCalculator.computeNextReminder(now, defaultSettings, null)

        assertNotNull(result)
        assertEquals(ReminderKind.CRITICAL_1, result!!.kind)
        assertEquals(today, result.forDate)
        assertEquals(LocalTime.of(8, 0), result.triggerAt.toLocalTime())
    }

    @Test
    fun afterCritical1Pending_withConstantNag_schedulesNagBeforeCritical2() {
        val now = ZonedDateTime.of(today, LocalTime.of(8, 0), zone)
        val result = ReminderScheduleCalculator.computeNextReminder(now, defaultSettings, null)

        assertNotNull(result)
        assertEquals(ReminderKind.CONSTANT_NAG, result!!.kind)
        assertEquals(today, result.forDate)
        assertEquals(LocalTime.of(8, 30), result.triggerAt.toLocalTime())
    }

    @Test
    fun rightBeforeCritical2_prefersCritical2OverNag() {
        val now = ZonedDateTime.of(today, LocalTime.of(19, 30), zone)
        val result = ReminderScheduleCalculator.computeNextReminder(now, defaultSettings, null)

        assertNotNull(result)
        assertEquals(ReminderKind.CRITICAL_2, result!!.kind)
        assertEquals(LocalTime.of(20, 0), result.triggerAt.toLocalTime())
    }

    @Test
    fun afterCritical1Pending_withoutConstantNag_schedulesCritical2() {
        val now = ZonedDateTime.of(today, LocalTime.of(8, 5), zone)
        val result = ReminderScheduleCalculator.computeNextReminder(
            now = now,
            settings = defaultSettings.copy(constantNagEnabled = false),
            todayRecord = null
        )

        assertNotNull(result)
        assertEquals(ReminderKind.CRITICAL_2, result!!.kind)
        assertEquals(LocalTime.of(20, 0), result.triggerAt.toLocalTime())
    }

    @Test
    fun afterCritical2LateNight_nagWouldCrossMidnight_schedulesTomorrowCritical1() {
        val now = ZonedDateTime.of(today, LocalTime.of(23, 45), zone)
        val result = ReminderScheduleCalculator.computeNextReminder(now, defaultSettings, null)

        assertNotNull(result)
        assertEquals(ReminderKind.CRITICAL_1, result!!.kind)
        assertEquals(today.plusDays(1), result.forDate)
        assertEquals(LocalTime.of(8, 0), result.triggerAt.toLocalTime())
    }

    @Test
    fun takenToday_schedulesTomorrowCritical1() {
        val now = ZonedDateTime.of(today, LocalTime.of(8, 10), zone)
        val record = DoseRecord(today.toString(), DoseStatus.TAKEN, now.toInstant().toEpochMilli())
        val result = ReminderScheduleCalculator.computeNextReminder(now, defaultSettings, record)

        assertNotNull(result)
        assertEquals(ReminderKind.CRITICAL_1, result!!.kind)
        assertEquals(today.plusDays(1), result.forDate)
    }

    @Test
    fun skippedToday_schedulesTomorrowCritical1() {
        val now = ZonedDateTime.of(today, LocalTime.of(9, 0), zone)
        val record = DoseRecord(today.toString(), DoseStatus.SKIPPED, now.toInstant().toEpochMilli(), note = "Traveling")
        val result = ReminderScheduleCalculator.computeNextReminder(now, defaultSettings, record)

        assertNotNull(result)
        assertEquals(ReminderKind.CRITICAL_1, result!!.kind)
        assertEquals(today.plusDays(1), result.forDate)
    }

    @Test
    fun reversedCriticalTimes_areSortedChronologically() {
        val reversed = defaultSettings.copy(
            criticalTime1 = DailyTime(21, 0),
            criticalTime2 = DailyTime(7, 30),
            constantNagEnabled = false
        )
        val now = ZonedDateTime.of(today, LocalTime.of(6, 0), zone)
        val result = ReminderScheduleCalculator.computeNextReminder(now, reversed, null)

        assertNotNull(result)
        assertEquals(ReminderKind.CRITICAL_1, result!!.kind)
        assertEquals(LocalTime.of(7, 30), result.triggerAt.toLocalTime())
    }

    @Test
    fun activeSnooze_takesPrecedenceWhenPending() {
        val now = ZonedDateTime.of(today, LocalTime.of(8, 10), zone)
        val snoozeUntil = now.plusMinutes(15).toInstant().toEpochMilli()
        val result = ReminderScheduleCalculator.computeNextReminder(
            now = now,
            settings = defaultSettings,
            todayRecord = null,
            snoozeUntilEpochMillis = snoozeUntil
        )

        assertNotNull(result)
        assertEquals(ReminderKind.SNOOZE, result!!.kind)
        assertEquals(LocalTime.of(8, 25), result.triggerAt.toLocalTime())
    }

    @Test
    fun identicalCriticalTimes_deduplicateAndAdvanceCleanly() {
        val dup = defaultSettings.copy(
            criticalTime1 = DailyTime(9, 0),
            criticalTime2 = DailyTime(9, 0),
            constantNagEnabled = false
        )
        val now = ZonedDateTime.of(today, LocalTime.of(9, 0), zone)
        val result = ReminderScheduleCalculator.computeNextReminder(now, dup, null)

        assertNotNull(result)
        assertEquals(ReminderKind.CRITICAL_1, result!!.kind)
        assertEquals(today.plusDays(1), result.forDate)
    }

    @Test
    fun alarmDelivered30SecondsEarly_doesNotDoubleFireCritical1() {
        val now = ZonedDateTime.of(today, LocalTime.of(7, 59, 30), zone)
        val result = ReminderScheduleCalculator.computeNextReminder(now, defaultSettings, null)

        assertNotNull(result)
        assertEquals(ReminderKind.CONSTANT_NAG, result!!.kind)
        assertEquals(LocalTime.of(8, 29), result.triggerAt.toLocalTime())
    }
}
