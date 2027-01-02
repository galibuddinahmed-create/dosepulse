package com.galib.dosepulse.domain

import com.galib.dosepulse.model.AnchorType
import com.galib.dosepulse.model.DoseRecord
import com.galib.dosepulse.model.DoseStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class DoseStatsCalculatorTest {

    private val today = LocalDate.of(2026, 12, 30)
    private val nowMillis = 1_798_616_400_000L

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
            DoseRecord(today.minusDays(1).toString(), AnchorType.SUPPLEMENTS, DoseStatus.TAKEN, nowMillis - 20 * 3_600_000L),
            DoseRecord(today.minusDays(2).toString(), AnchorType.SUPPLEMENTS, DoseStatus.TAKEN, nowMillis - 44 * 3_600_000L),
            DoseRecord(today.minusDays(3).toString(), AnchorType.SUPPLEMENTS, DoseStatus.TAKEN, nowMillis - 68 * 3_600_000L)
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
            DoseRecord(today.toString(), AnchorType.SHOWER, DoseStatus.SKIPPED, nowMillis - 1_000L, note = "Low energy"),
            DoseRecord(today.minusDays(1).toString(), AnchorType.SHOWER, DoseStatus.TAKEN, nowMillis - 26 * 3_600_000L),
            DoseRecord(today.minusDays(2).toString(), AnchorType.SHOWER, DoseStatus.TAKEN, nowMillis - 50 * 3_600_000L)
        )
        val stats = DoseStatsCalculator.calculate(records, today, nowMillis)
        assertEquals(0, stats.currentStreakDays)
        assertEquals(2, stats.longestStreakDays)
        assertEquals(2, stats.totalTaken)
        assertEquals(1, stats.totalSkipped)
        assertEquals(67, stats.last30DaysAdherencePercent)
        assertTrue(stats.isOver24HoursSinceLastTaken)
    }

    @Test
    fun calculateForAnchor_isolatesPerAnchorMetrics() {
        val mixed = listOf(
            DoseRecord(today.toString(), AnchorType.SUPPLEMENTS, DoseStatus.TAKEN, nowMillis - 1_000L),
            DoseRecord(today.toString(), AnchorType.SHOWER, DoseStatus.SKIPPED, nowMillis - 1_000L),
            DoseRecord(today.toString(), AnchorType.HOME_MEAL, DoseStatus.TAKEN, nowMillis - 1_000L)
        )
        val suppStats = DoseStatsCalculator.calculateForAnchor(AnchorType.SUPPLEMENTS, mixed, today, nowMillis)
        val showerStats = DoseStatsCalculator.calculateForAnchor(AnchorType.SHOWER, mixed, today, nowMillis)

        assertEquals(1, suppStats.totalTaken)
        assertEquals(0, suppStats.totalSkipped)
        assertEquals(0, showerStats.totalTaken)
        assertEquals(1, showerStats.totalSkipped)
    }

    @Test
    fun multiAnchorSameDay_mixedTakenAndSkipped_preservesActiveStreakRegardlessOfOrder() {
        val skippedLast = listOf(
            DoseRecord(today.toString(), AnchorType.SUPPLEMENTS, DoseStatus.TAKEN, nowMillis - 2_000L),
            DoseRecord(today.toString(), AnchorType.SHOWER, DoseStatus.TAKEN, nowMillis - 1_500L),
            DoseRecord(today.toString(), AnchorType.DANDRUFF_SHAMPOO, DoseStatus.SKIPPED, nowMillis - 1_000L),
            DoseRecord(today.minusDays(1).toString(), AnchorType.SUPPLEMENTS, DoseStatus.TAKEN, nowMillis - 24 * 3_600_000L),
            DoseRecord(today.minusDays(1).toString(), AnchorType.COOKING, DoseStatus.SKIPPED, nowMillis - 23 * 3_600_000L)
        )
        val skippedFirst = skippedLast.reversed()

        val statsLast = DoseStatsCalculator.calculate(skippedLast, today, nowMillis)
        val statsFirst = DoseStatsCalculator.calculate(skippedFirst, today, nowMillis)

        assertEquals(2, statsLast.currentStreakDays)
        assertEquals(2, statsLast.longestStreakDays)
        assertEquals(3, statsLast.totalTaken)
        assertEquals(2, statsLast.totalSkipped)

        assertEquals(2, statsFirst.currentStreakDays)
        assertEquals(2, statsFirst.longestStreakDays)
    }
}
