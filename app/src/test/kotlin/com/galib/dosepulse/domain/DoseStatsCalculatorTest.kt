package com.galib.dosepulse.domain

import com.galib.dosepulse.model.DoseRecord
import com.galib.dosepulse.model.DoseStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class DoseStatsCalculatorTest {

    private val today = LocalDate.of(2026, 12, 29)
    private val nowMillis = 1_798_530_000_000L

    @Test
    fun emptyRecords_returnsZeroStats() {
        val stats = DoseStatsCalculator.calculate(emptyList(), today, nowMillis)
        assertEquals(0, stats.currentStreakDays)
        assertEquals(0, stats.longestStreakDays)
        assertEquals(0, stats.totalTaken)
        assertEquals(0, stats.totalSkipped)
        assertEquals(0, stats.last30DaysAdherencePercent)
        assertFalse(stats.isOver24HoursSinceLastTaken)
    }

    @Test
    fun pendingToday_preservesStreakEndingYesterday() {
        val records = listOf(
            DoseRecord(today.minusDays(1).toString(), DoseStatus.TAKEN, nowMillis - 20 * 3_600_000L),
            DoseRecord(today.minusDays(2).toString(), DoseStatus.TAKEN, nowMillis - 44 * 3_600_000L),
            DoseRecord(today.minusDays(3).toString(), DoseStatus.TAKEN, nowMillis - 68 * 3_600_000L)
        )
        val stats = DoseStatsCalculator.calculate(records, today, nowMillis)
        assertEquals(3, stats.currentStreakDays)
        assertEquals(3, stats.longestStreakDays)
        assertEquals(3, stats.totalTaken)
        assertEquals(0, stats.totalSkipped)
        assertEquals(100, stats.last30DaysAdherencePercent)
        assertFalse(stats.isOver24HoursSinceLastTaken)
    }

    @Test
    fun skippedToday_resetsCurrentStreakAndCountsInSkippedTotal() {
        val records = listOf(
            DoseRecord(today.toString(), DoseStatus.SKIPPED, nowMillis - 1_000L, note = "Fasting"),
            DoseRecord(today.minusDays(1).toString(), DoseStatus.TAKEN, nowMillis - 26 * 3_600_000L),
            DoseRecord(today.minusDays(2).toString(), DoseStatus.TAKEN, nowMillis - 50 * 3_600_000L)
        )
        val stats = DoseStatsCalculator.calculate(records, today, nowMillis)
        assertEquals(0, stats.currentStreakDays)
        assertEquals(2, stats.longestStreakDays)
        assertEquals(2, stats.totalTaken)
        assertEquals(1, stats.totalSkipped)
        assertEquals(67, stats.last30DaysAdherencePercent)
        assertTrue(stats.isOver24HoursSinceLastTaken)
    }
}
