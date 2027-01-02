package com.galib.dosepulse.domain

import com.galib.dosepulse.model.AnchorType
import com.galib.dosepulse.model.DoseRecord
import com.galib.dosepulse.model.DoseStatus
import com.galib.dosepulse.model.DriftLevel
import com.galib.dosepulse.model.UserSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

class DriftWarningCalculatorTest {

    private val zone = ZoneId.of("UTC")
    private val today = LocalDate.of(2026, 12, 30)
    private val morning = ZonedDateTime.of(today, LocalTime.of(10, 0), zone)
    private val evening = ZonedDateTime.of(today, LocalTime.of(19, 0), zone)

    @Test
    fun allAnchorsOnTrack_isSteady() {
        val settings = UserSettings()
        val recs = listOf(
            DoseRecord(today.toString(), AnchorType.SUPPLEMENTS, DoseStatus.TAKEN, 1000L),
            DoseRecord(today.toString(), AnchorType.NASAL_SPRAY, DoseStatus.TAKEN, 1500L),
            DoseRecord(today.toString(), AnchorType.SHOWER, DoseStatus.TAKEN, 2000L),
            DoseRecord(today.toString(), AnchorType.COOKING, DoseStatus.TAKEN, 2500L),
            DoseRecord(today.toString(), AnchorType.HOME_MEAL, DoseStatus.TAKEN, 3000L),
            DoseRecord(today.minusDays(1).toString(), AnchorType.DANDRUFF_SHAMPOO, DoseStatus.TAKEN, 3500L),
            DoseRecord(today.minusDays(2).toString(), AnchorType.BEDSHEET, DoseStatus.TAKEN, 4000L)
        )
        val bs = BedsheetCycleCalculator.calculate(settings, recs, today)
        val drift = DriftWarningCalculator.calculate(settings, recs, bs, evening)

        assertEquals(DriftLevel.STEADY, drift.level)
        assertEquals("All Anchors Complete", drift.headline)
        assertEquals(5, drift.dailyCompletedCount)
        assertTrue(drift.signals.isEmpty())
    }

    @Test
    fun allDailyDone_butDandruffShampooDueToday_doesNotClaimAllComplete() {
        val settings = UserSettings(dandruffShampooIntervalDays = 4)
        val recs = listOf(
            DoseRecord(today.toString(), AnchorType.SUPPLEMENTS, DoseStatus.TAKEN, 1000L),
            DoseRecord(today.toString(), AnchorType.NASAL_SPRAY, DoseStatus.TAKEN, 1500L),
            DoseRecord(today.toString(), AnchorType.SHOWER, DoseStatus.TAKEN, 2000L),
            DoseRecord(today.toString(), AnchorType.COOKING, DoseStatus.TAKEN, 2500L),
            DoseRecord(today.toString(), AnchorType.HOME_MEAL, DoseStatus.TAKEN, 3000L),
            DoseRecord(today.minusDays(4).toString(), AnchorType.DANDRUFF_SHAMPOO, DoseStatus.TAKEN, 3500L),
            DoseRecord(today.minusDays(2).toString(), AnchorType.BEDSHEET, DoseStatus.TAKEN, 4000L)
        )
        val bs = BedsheetCycleCalculator.calculate(settings, recs, today)
        val drift = DriftWarningCalculator.calculate(settings, recs, bs, evening)

        assertEquals(DriftLevel.STEADY, drift.level)
        assertEquals("Baseline Holding Steady", drift.headline)
        assertEquals(AnchorType.DANDRUFF_SHAMPOO, drift.suggestedNextAnchor)
    }

    @Test
    fun singleAnchorSkippedToday_triggersEarlyDriftAndSuggestsNextLowestFriction() {
        val settings = UserSettings()
        val recs = listOf(
            DoseRecord(today.toString(), AnchorType.SHOWER, DoseStatus.SKIPPED, 1000L),
            DoseRecord(today.minusDays(2).toString(), AnchorType.BEDSHEET, DoseStatus.TAKEN, 2000L)
        )
        val bs = BedsheetCycleCalculator.calculate(settings, recs, today)
        val drift = DriftWarningCalculator.calculate(settings, recs, bs, morning)

        assertEquals(DriftLevel.EARLY_DRIFT, drift.level)
        assertEquals(AnchorType.SUPPLEMENTS, drift.suggestedNextAnchor)
        assertTrue(drift.signals.any { it.contains("Shower skipped today") })
    }

    @Test
    fun multipleSkipsAndOverdueBedsheet_triggersSlipAlert() {
        val settings = UserSettings()
        val recs = listOf(
            DoseRecord(today.minusDays(1).toString(), AnchorType.SHOWER, DoseStatus.SKIPPED, 1000L),
            DoseRecord(today.minusDays(2).toString(), AnchorType.SHOWER, DoseStatus.SKIPPED, 500L),
            DoseRecord(today.toString(), AnchorType.HOME_MEAL, DoseStatus.SKIPPED, 2000L),
            DoseRecord(today.minusDays(10).toString(), AnchorType.BEDSHEET, DoseStatus.TAKEN, 100L)
        )
        val bs = BedsheetCycleCalculator.calculate(settings, recs, today)
        val drift = DriftWarningCalculator.calculate(settings, recs, bs, evening)

        assertEquals(DriftLevel.SLIP_ALERT, drift.level)
        assertTrue(drift.signals.size >= 3)
        assertEquals(AnchorType.SUPPLEMENTS, drift.suggestedNextAnchor)
    }

    @Test
    fun eveningWithZeroDailyAnchorsDone_triggersEarlyDriftCheckIn() {
        val settings = UserSettings()
        val recs = listOf(
            DoseRecord(today.minusDays(2).toString(), AnchorType.BEDSHEET, DoseStatus.TAKEN, 100L)
        )
        val bs = BedsheetCycleCalculator.calculate(settings, recs, today)
        val drift = DriftWarningCalculator.calculate(settings, recs, bs, evening)

        assertEquals(DriftLevel.EARLY_DRIFT, drift.level)
        assertTrue(drift.signals.any { it.contains("Evening check-in") })
    }
}
