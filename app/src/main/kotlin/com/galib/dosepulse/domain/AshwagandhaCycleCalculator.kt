package com.galib.dosepulse.domain

import com.galib.dosepulse.model.AshwagandhaCycleStatus
import com.galib.dosepulse.model.UserSettings
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Pure date-based calculator for the Ashwagandha ON/OFF cycling schedule.
 *
 * Default: 4 weeks ON (28 days) followed by 1 week OFF (7 days) -> 35-day repeating cycle.
 * Both ON weeks (1..12) and OFF weeks (1..4) and the cycle start date are user-configurable.
 */
object AshwagandhaCycleCalculator {

    fun calculate(
        settings: UserSettings,
        date: LocalDate = LocalDate.now()
    ): AshwagandhaCycleStatus = calculate(
        enabled = settings.ashwagandhaEnabled,
        startDate = settings.ashwagandhaCycleStartDate,
        onWeeks = settings.ashwagandhaOnWeeks,
        offWeeks = settings.ashwagandhaOffWeeks,
        date = date
    )

    fun calculate(
        enabled: Boolean,
        startDate: LocalDate,
        onWeeks: Int,
        offWeeks: Int,
        date: LocalDate
    ): AshwagandhaCycleStatus {
        val safeOnWeeks = onWeeks.coerceIn(1, 12)
        val safeOffWeeks = offWeeks.coerceIn(1, 4)
        val onDays = safeOnWeeks * 7
        val offDays = safeOffWeeks * 7
        val cycleLength = onDays + offDays

        val daysSinceStart = ChronoUnit.DAYS.between(startDate, date)
        val dayInCycle = Math.floorMod(daysSinceStart, cycleLength.toLong()).toInt()
        val cycleIndex = Math.floorDiv(daysSinceStart, cycleLength.toLong()).toInt()
        val cycleNumber = if (cycleIndex >= 0) cycleIndex + 1 else 1

        val currentCycleStart = startDate.plusDays(cycleIndex.toLong() * cycleLength.toLong())
        val currentOffStart = currentCycleStart.plusDays(onDays.toLong())
        val currentOffEnd = currentOffStart.plusDays((offDays - 1).toLong())

        val isOffWeek = dayInCycle >= onDays
        val dayInPhase: Int
        val totalDaysInPhase: Int
        val currentPhaseEndDate: LocalDate
        val nextOffStart: LocalDate
        val nextOffEnd: LocalDate

        if (isOffWeek) {
            dayInPhase = (dayInCycle - onDays) + 1
            totalDaysInPhase = offDays
            currentPhaseEndDate = currentOffEnd
            nextOffStart = currentOffStart
            nextOffEnd = currentOffEnd
        } else {
            dayInPhase = dayInCycle + 1
            totalDaysInPhase = onDays
            currentPhaseEndDate = currentOffStart.minusDays(1)
            nextOffStart = currentOffStart
            nextOffEnd = currentOffEnd
        }

        val daysRemainingInPhase = (totalDaysInPhase - dayInPhase).coerceAtLeast(0)
        val isFirstDayOfOffWeek = enabled && isOffWeek && dayInPhase == 1
        // Only treat day 1 of ON phase as "back on" if at least one full cycle has elapsed
        val isFirstDayBackOn = enabled && !isOffWeek && dayInPhase == 1 && daysSinceStart >= cycleLength

        val upcomingOffWeeks = buildList {
            var cursorStart = if (isOffWeek) {
                currentOffStart.plusDays(cycleLength.toLong())
            } else {
                currentOffStart
            }
            repeat(2) {
                add(cursorStart to cursorStart.plusDays((offDays - 1).toLong()))
                cursorStart = cursorStart.plusDays(cycleLength.toLong())
            }
        }

        return AshwagandhaCycleStatus(
            enabled = enabled,
            isOffWeek = enabled && isOffWeek,
            isFirstDayOfOffWeek = isFirstDayOfOffWeek,
            isFirstDayBackOn = isFirstDayBackOn,
            dayInPhase = dayInPhase,
            totalDaysInPhase = totalDaysInPhase,
            daysRemainingInPhase = daysRemainingInPhase,
            cycleNumber = cycleNumber,
            currentPhaseEndDate = currentPhaseEndDate,
            nextOffWeekStart = nextOffStart,
            nextOffWeekEnd = nextOffEnd,
            upcomingOffWeeks = upcomingOffWeeks,
            onWeeks = safeOnWeeks,
            offWeeks = safeOffWeeks
        )
    }
}
