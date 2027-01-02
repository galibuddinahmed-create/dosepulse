package com.galib.dosepulse.domain

import com.galib.dosepulse.model.AnchorType
import com.galib.dosepulse.model.DailyTime
import com.galib.dosepulse.model.DoseRecord
import com.galib.dosepulse.model.DoseStatus
import com.galib.dosepulse.model.ReminderKind
import com.galib.dosepulse.model.UserSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

class ReminderScheduleCalculatorTest {

    private val zone = ZoneId.of("UTC")
    private val today = LocalDate.of(2026, 12, 30) // Wednesday

    private val defaultSettings = UserSettings(
        criticalTime1 = DailyTime(8, 0),
        criticalTime2 = DailyTime(20, 0),
        showerTime1 = DailyTime(9, 0),
        showerTime2 = DailyTime(21, 0),
        mealTime1 = DailyTime(13, 0),
        mealTime2 = DailyTime(19, 30),
        bedsheetTargetDayOfWeek = DayOfWeek.SUNDAY.value,
        bedsheetTime1 = DailyTime(11, 0),
        bedsheetTime2 = DailyTime(18, 0),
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
        val now = ZonedDateTime.of(today, LocalTime.of(23, 55), zone)
        val result = ReminderScheduleCalculator.computeNextReminder(now, defaultSettings, null)

        assertNotNull(result)
        assertEquals(ReminderKind.CRITICAL_1, result!!.kind)
        assertEquals(today.plusDays(1), result.forDate)
        assertEquals(LocalTime.of(8, 0), result.triggerAt.toLocalTime())
    }

    @Test
    fun takenToday_schedulesTomorrowCritical1() {
        val now = ZonedDateTime.of(today, LocalTime.of(8, 10), zone)
        val record = DoseRecord(today.toString(), AnchorType.SUPPLEMENTS, DoseStatus.TAKEN, now.toInstant().toEpochMilli())
        val result = ReminderScheduleCalculator.computeNextReminder(now, defaultSettings, record)

        assertNotNull(result)
        assertEquals(ReminderKind.CRITICAL_1, result!!.kind)
        assertEquals(today.plusDays(1), result.forDate)
    }

    @Test
    fun skippedToday_schedulesTomorrowCritical1() {
        val now = ZonedDateTime.of(today, LocalTime.of(9, 0), zone)
        val record = DoseRecord(today.toString(), AnchorType.SUPPLEMENTS, DoseStatus.SKIPPED, now.toInstant().toEpochMilli(), note = "Traveling")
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

    @Test
    fun multiAnchor_completingSupplementsAdvancesToNasalSprayAt0830() {
        val now = ZonedDateTime.of(today, LocalTime.of(8, 15), zone)
        val records = listOf(
            DoseRecord(today.toString(), AnchorType.SUPPLEMENTS, DoseStatus.TAKEN, now.toInstant().toEpochMilli())
        )
        val next = ReminderScheduleCalculator.computeNextAlarmAcrossAnchors(now, defaultSettings, records)

        assertNotNull(next)
        assertEquals(AnchorType.NASAL_SPRAY, next!!.anchorType)
        assertEquals(ReminderKind.CRITICAL_1, next.kind)
        assertEquals(LocalTime.of(8, 30), next.triggerAt.toLocalTime())
    }

    @Test
    fun multiAnchor_simultaneousSupplementsNagAndShowerCritical1_bothFireAt0900() {
        val at0900 = ZonedDateTime.of(today, LocalTime.of(9, 0), zone)
        val lastNotified = mapOf(
            AnchorType.SUPPLEMENTS to ZonedDateTime.of(today, LocalTime.of(8, 30), zone).toInstant().toEpochMilli()
        )
        val due = ReminderScheduleCalculator.findDueAnchorsNow(
            now = at0900,
            settings = defaultSettings.copy(
                nasalSprayEnabled = false,
                cookingEnabled = false,
                dandruffShampooEnabled = false
            ),
            records = emptyList(),
            lastNotifiedByAnchor = lastNotified
        )

        val dueAnchors = due.map { it.first }.toSet()
        assertTrue(AnchorType.SUPPLEMENTS in dueAnchors)
        assertTrue(AnchorType.SHOWER in dueAnchors)
        assertEquals(2, due.size)
    }

    @Test
    fun multiAnchor_weeklyBedsheetStaysQuietWhenFreshAndFiresWhenOverdue() {
        val at1100 = ZonedDateTime.of(today, LocalTime.of(11, 0), zone)
        val freshRecs = listOf(
            DoseRecord(today.minusDays(2).toString(), AnchorType.BEDSHEET, DoseStatus.TAKEN, 1000L)
        )
        val nextFresh = ReminderScheduleCalculator.computeNextReminderForAnchor(
            AnchorType.BEDSHEET, at1100, defaultSettings, freshRecs
        )
        assertEquals(today.plusDays(5), nextFresh!!.forDate)

        val overdueRecs = listOf(
            DoseRecord(today.minusDays(8).toString(), AnchorType.BEDSHEET, DoseStatus.TAKEN, 1000L)
        )
        val dueNow = ReminderScheduleCalculator.findDueAnchorsNow(
            now = at1100,
            settings = defaultSettings.copy(
                supplementsEnabled = false,
                nasalSprayEnabled = false,
                showerEnabled = false,
                cookingEnabled = false,
                mealEnabled = false,
                dandruffShampooEnabled = false
            ),
            records = overdueRecs
        )
        assertEquals(1, dueNow.size)
        assertEquals(AnchorType.BEDSHEET, dueNow.first().first)
    }

    @Test
    fun window2AndPostWindow2_escalateToIntenseAlarmWithFasterInterval() {
        // Shower set to 9:00 AM and 9:00 PM; intense nag interval = 10 min
        val showerOnly = defaultSettings.copy(
            supplementsEnabled = false,
            nasalSprayEnabled = false,
            cookingEnabled = false,
            mealEnabled = false,
            dandruffShampooEnabled = false,
            bedsheetEnabled = false,
            showerEnabled = true,
            showerTime1 = DailyTime(9, 0),
            showerTime2 = DailyTime(21, 0),
            intenseAlarmAfterWindow2 = true,
            intenseNagIntervalMinutes = 10
        )

        // At 9:00 PM -> CRITICAL_2 fires (intense!)
        val at2100 = ZonedDateTime.of(today, LocalTime.of(21, 0), zone)
        val dueAt2100 = ReminderScheduleCalculator.findDueAnchorsNow(
            now = at2100,
            settings = showerOnly,
            records = emptyList(),
            lastNotifiedByAnchor = mapOf(
                AnchorType.SHOWER to ZonedDateTime.of(today, LocalTime.of(20, 30), zone).toInstant().toEpochMilli()
            )
        )
        assertEquals(1, dueAt2100.size)
        assertEquals(ReminderKind.CRITICAL_2, dueAt2100.first().second)
        assertTrue(dueAt2100.first().second.isIntenseTrigger)

        // Next scheduled reminder after 9:00 PM is INTENSE_NAG at 9:10 PM (not 9:30 PM!)
        val nextAfter2100 = ReminderScheduleCalculator.computeNextReminderForAnchor(
            anchor = AnchorType.SHOWER,
            now = at2100,
            settings = showerOnly,
            records = emptyList(),
            lastNotifiedEpochMillis = at2100.toInstant().toEpochMilli()
        )
        assertNotNull(nextAfter2100)
        assertEquals(ReminderKind.INTENSE_NAG, nextAfter2100!!.kind)
        assertTrue(nextAfter2100.kind.isIntenseTrigger)
        assertEquals(LocalTime.of(21, 10), nextAfter2100.triggerAt.toLocalTime())

        // At 9:10 PM -> INTENSE_NAG fires
        val at2110 = ZonedDateTime.of(today, LocalTime.of(21, 10), zone)
        val dueAt2110 = ReminderScheduleCalculator.findDueAnchorsNow(
            now = at2110,
            settings = showerOnly,
            records = emptyList(),
            lastNotifiedByAnchor = mapOf(AnchorType.SHOWER to at2100.toInstant().toEpochMilli())
        )
        assertEquals(1, dueAt2110.size)
        assertEquals(ReminderKind.INTENSE_NAG, dueAt2110.first().second)
    }

    @Test
    fun cookingAndNasalSpray_scheduleIndependentlyAtTheirConfiguredWindows() {
        val now = ZonedDateTime.of(today, LocalTime.of(11, 30), zone)
        val doneEarlier = listOf(
            DoseRecord(today.toString(), AnchorType.SUPPLEMENTS, DoseStatus.TAKEN, 1000L),
            DoseRecord(today.toString(), AnchorType.NASAL_SPRAY, DoseStatus.TAKEN, 1000L),
            DoseRecord(today.toString(), AnchorType.SHOWER, DoseStatus.TAKEN, 1000L)
        )
        val next = ReminderScheduleCalculator.computeNextAlarmAcrossAnchors(
            now = now,
            settings = defaultSettings.copy(dandruffShampooEnabled = false, bedsheetEnabled = false),
            records = doneEarlier
        )
        assertNotNull(next)
        assertEquals(AnchorType.COOKING, next!!.anchorType)
        assertEquals(LocalTime.of(12, 0), next.triggerAt.toLocalTime())
    }

    @Test
    fun dandruffShampoo_quietFor3DaysAfterUseThenFiresOnDay4() {
        val used3DaysAgo = listOf(
            DoseRecord(today.minusDays(3).toString(), AnchorType.DANDRUFF_SHAMPOO, DoseStatus.TAKEN, 1000L)
        )
        val at0900 = ZonedDateTime.of(today, LocalTime.of(9, 0), zone)
        val nextQuiet = ReminderScheduleCalculator.computeNextReminderForAnchor(
            AnchorType.DANDRUFF_SHAMPOO, at0900, defaultSettings, used3DaysAgo
        )
        assertEquals(today.plusDays(1), nextQuiet!!.forDate)

        val used4DaysAgo = listOf(
            DoseRecord(today.minusDays(4).toString(), AnchorType.DANDRUFF_SHAMPOO, DoseStatus.TAKEN, 1000L)
        )
        val dueOnDay4 = ReminderScheduleCalculator.findDueAnchorsNow(
            now = at0900,
            settings = defaultSettings.copy(
                supplementsEnabled = false,
                nasalSprayEnabled = false,
                showerEnabled = false,
                cookingEnabled = false,
                mealEnabled = false,
                bedsheetEnabled = false,
                dandruffShampooEnabled = true
            ),
            records = used4DaysAgo
        )
        assertEquals(1, dueOnDay4.size)
        assertEquals(AnchorType.DANDRUFF_SHAMPOO, dueOnDay4.first().first)
    }
}
