package com.galib.dosepulse.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class AshwagandhaCycleCalculatorTest {

    @Test
    fun default4WeeksOn1WeekOff_first28DaysAreOn() {
        val start = LocalDate.of(2026, 1, 1)

        val day1 = AshwagandhaCycleCalculator.calculate(true, start, 4, 1, start)
        assertFalse(day1.isOffWeek)
        assertFalse(day1.isFirstDayBackOn)
        assertEquals(1, day1.dayInPhase)
        assertEquals(28, day1.totalDaysInPhase)
        assertEquals(27, day1.daysRemainingInPhase)
        assertEquals(LocalDate.of(2026, 1, 29), day1.nextOffWeekStart)
        assertEquals(LocalDate.of(2026, 2, 4), day1.nextOffWeekEnd)

        val day28 = AshwagandhaCycleCalculator.calculate(true, start, 4, 1, start.plusDays(27))
        assertFalse(day28.isOffWeek)
        assertEquals(28, day28.dayInPhase)
        assertEquals(0, day28.daysRemainingInPhase)
    }

    @Test
    fun default4WeeksOn1WeekOff_days29To35AreOffWeek() {
        val start = LocalDate.of(2026, 1, 1)

        val firstOff = AshwagandhaCycleCalculator.calculate(true, start, 4, 1, start.plusDays(28))
        assertTrue(firstOff.isOffWeek)
        assertTrue(firstOff.isFirstDayOfOffWeek)
        assertEquals(1, firstOff.dayInPhase)
        assertEquals(7, firstOff.totalDaysInPhase)
        assertEquals(6, firstOff.daysRemainingInPhase)
        assertEquals(LocalDate.of(2026, 2, 4), firstOff.currentPhaseEndDate)

        val lastOff = AshwagandhaCycleCalculator.calculate(true, start, 4, 1, start.plusDays(34))
        assertTrue(lastOff.isOffWeek)
        assertFalse(lastOff.isFirstDayOfOffWeek)
        assertEquals(7, lastOff.dayInPhase)
        assertEquals(0, lastOff.daysRemainingInPhase)
    }

    @Test
    fun day36_startsCycle2AndMarksFirstDayBackOn() {
        val start = LocalDate.of(2026, 1, 1)
        val day36 = AshwagandhaCycleCalculator.calculate(true, start, 4, 1, start.plusDays(35))

        assertFalse(day36.isOffWeek)
        assertTrue(day36.isFirstDayBackOn)
        assertEquals(1, day36.dayInPhase)
        assertEquals(2, day36.cycleNumber)
    }

    @Test
    fun customSchedule_3WeeksOn2WeeksOff() {
        val start = LocalDate.of(2026, 3, 1)
        val day21 = AshwagandhaCycleCalculator.calculate(true, start, 3, 2, start.plusDays(20))
        assertFalse(day21.isOffWeek)
        assertEquals(21, day21.dayInPhase)

        val day22 = AshwagandhaCycleCalculator.calculate(true, start, 3, 2, start.plusDays(21))
        assertTrue(day22.isOffWeek)
        assertEquals(1, day22.dayInPhase)
        assertEquals(14, day22.totalDaysInPhase)
    }

    @Test
    fun dateBeforeStartDate_doesNotCrashOrProduceNegativeDay() {
        val start = LocalDate.of(2026, 6, 15)
        val earlier = start.minusDays(3)
        val status = AshwagandhaCycleCalculator.calculate(true, start, 4, 1, earlier)

        assertTrue(status.isOffWeek)
        assertEquals(5, status.dayInPhase)
        assertEquals(7, status.totalDaysInPhase)
    }

    @Test
    fun disabledCycle_neverReportsOffWeekOrTransitions() {
        val start = LocalDate.of(2026, 1, 1)
        val offDay = AshwagandhaCycleCalculator.calculate(false, start, 4, 1, start.plusDays(28))

        assertFalse(offDay.enabled)
        assertFalse(offDay.isOffWeek)
        assertFalse(offDay.isFirstDayOfOffWeek)
        assertFalse(offDay.isFirstDayBackOn)
    }
}
