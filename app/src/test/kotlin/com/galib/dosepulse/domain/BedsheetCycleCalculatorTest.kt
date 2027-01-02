package com.galib.dosepulse.domain

import com.galib.dosepulse.model.AnchorType
import com.galib.dosepulse.model.DoseRecord
import com.galib.dosepulse.model.DoseStatus
import com.galib.dosepulse.model.UserSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class BedsheetCycleCalculatorTest {

    @Test
    fun noPriorRecord_targetsNextPreferredDayOfWeek() {
        // 2026-12-30 is Wednesday
        val wednesday = LocalDate.of(2026, 12, 30)
        val settings = UserSettings(bedsheetTargetDayOfWeek = DayOfWeek.SUNDAY.value)

        val status = BedsheetCycleCalculator.calculate(settings, emptyList(), wednesday)
        assertEquals(LocalDate.of(2027, 1, 3), status.nextDueDate)
        assertEquals(4, status.daysUntilDue)
        assertFalse(status.isDueToday)
        assertFalse(status.isOverdue)
        assertFalse(status.needsActionToday)
    }

    @Test
    fun changed3DaysAgo_isFreshWith4DaysLeft() {
        val today = LocalDate.of(2026, 12, 30)
        val recs = listOf(
            DoseRecord(today.minusDays(3).toString(), AnchorType.BEDSHEET, DoseStatus.TAKEN, 1000L)
        )
        val status = BedsheetCycleCalculator.calculate(UserSettings(), recs, today)
        assertEquals(3, status.daysSinceLastChange)
        assertEquals(4, status.daysUntilDue)
        assertEquals(0, status.daysOverdue)
        assertFalse(status.needsActionToday)
    }

    @Test
    fun changed7DaysAgo_isDueTodayAndNeedsAction() {
        val today = LocalDate.of(2026, 12, 30)
        val recs = listOf(
            DoseRecord(today.minusDays(7).toString(), AnchorType.BEDSHEET, DoseStatus.TAKEN, 1000L)
        )
        val status = BedsheetCycleCalculator.calculate(UserSettings(), recs, today)
        assertTrue(status.isDueToday)
        assertFalse(status.isOverdue)
        assertTrue(status.needsActionToday)
    }

    @Test
    fun changed10DaysAgo_isOverdueBy3Days() {
        val today = LocalDate.of(2026, 12, 30)
        val recs = listOf(
            DoseRecord(today.minusDays(10).toString(), AnchorType.BEDSHEET, DoseStatus.TAKEN, 1000L)
        )
        val status = BedsheetCycleCalculator.calculate(UserSettings(), recs, today)
        assertTrue(status.isOverdue)
        assertEquals(3, status.daysOverdue)
        assertTrue(status.needsActionToday)
    }

    @Test
    fun overdueButSkippedToday_pausesActionForToday() {
        val today = LocalDate.of(2026, 12, 30)
        val recs = listOf(
            DoseRecord(today.minusDays(9).toString(), AnchorType.BEDSHEET, DoseStatus.TAKEN, 1000L),
            DoseRecord(today.toString(), AnchorType.BEDSHEET, DoseStatus.SKIPPED, 2000L, note = "Laundry tomorrow")
        )
        val status = BedsheetCycleCalculator.calculate(UserSettings(), recs, today)
        assertTrue(status.isOverdue)
        assertTrue(status.skippedToday)
        assertFalse(status.needsActionToday)
    }

    @Test
    fun dandruffShampoo_neverLogged_isDueToday() {
        val today = LocalDate.of(2027, 1, 2)
        val status = BedsheetCycleCalculator.calculateDandruffShampoo(UserSettings(), emptyList(), today)
        assertTrue(status.isDueToday)
        assertEquals(4, status.intervalDays)
        assertTrue(status.needsActionToday)
    }

    @Test
    fun dandruffShampoo_every4thDay_freshOnDays1To3AndDueOnDay4() {
        val usedOn = LocalDate.of(2027, 1, 2)
        val recs = listOf(
            DoseRecord(usedOn.toString(), AnchorType.DANDRUFF_SHAMPOO, DoseStatus.TAKEN, 1000L)
        )
        val day3 = BedsheetCycleCalculator.calculateDandruffShampoo(UserSettings(), recs, usedOn.plusDays(3))
        assertFalse(day3.isDueToday)
        assertFalse(day3.isOverdue)
        assertEquals(1, day3.daysUntilDue)
        assertFalse(day3.needsActionToday)

        val day4 = BedsheetCycleCalculator.calculateDandruffShampoo(UserSettings(), recs, usedOn.plusDays(4))
        assertTrue(day4.isDueToday)
        assertEquals(0, day4.daysUntilDue)
        assertTrue(day4.needsActionToday)

        val day6 = BedsheetCycleCalculator.calculateDandruffShampoo(UserSettings(), recs, usedOn.plusDays(6))
        assertTrue(day6.isOverdue)
        assertEquals(2, day6.daysOverdue)
        assertTrue(day6.needsActionToday)
    }
}
