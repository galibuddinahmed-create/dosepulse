package com.galib.dosepulse.model

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

data class DailyTime(
    val hour: Int,
    val minute: Int
) : Comparable<DailyTime> {
    init {
        require(hour in 0..23) { "Hour must be in 0..23, was $hour" }
        require(minute in 0..59) { "Minute must be in 0..59, was $minute" }
    }

    val totalMinutes: Int get() = hour * 60 + minute

    fun toLocalTime(): LocalTime = LocalTime.of(hour, minute)

    fun format12Hour(): String =
        toLocalTime().format(DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault()))

    fun format24Hour(): String =
        String.format(Locale.US, "%02d:%02d", hour, minute)

    override fun compareTo(other: DailyTime): Int = totalMinutes.compareTo(other.totalMinutes)
}

data class AnchorScheduleConfig(
    val enabled: Boolean,
    val time1: DailyTime,
    val time2: DailyTime
) {
    fun sortedTimes(): List<DailyTime> = listOf(time1, time2).distinct().sorted()
}

data class UserSettings(
    // Anchor 1: Daily Supplements
    val supplementsEnabled: Boolean = true,
    val criticalTime1: DailyTime = DailyTime(8, 0),
    val criticalTime2: DailyTime = DailyTime(20, 0),

    // Anchor 2: Allergy Nasal Spray
    val nasalSprayEnabled: Boolean = true,
    val nasalSprayTime1: DailyTime = DailyTime(8, 30),
    val nasalSprayTime2: DailyTime = DailyTime(20, 30),

    // Anchor 3: Daily Shower
    val showerEnabled: Boolean = true,
    val showerTime1: DailyTime = DailyTime(9, 0),
    val showerTime2: DailyTime = DailyTime(21, 0),

    // Anchor 4: Daily Cooking
    val cookingEnabled: Boolean = true,
    val cookingTime1: DailyTime = DailyTime(12, 0),
    val cookingTime2: DailyTime = DailyTime(18, 30),

    // Anchor 5: Healthy Home-Cooked Meal
    val mealEnabled: Boolean = true,
    val mealTime1: DailyTime = DailyTime(13, 0),
    val mealTime2: DailyTime = DailyTime(19, 30),

    // Anchor 6: Dandruff Shampoo (every 4th day by default)
    val dandruffShampooEnabled: Boolean = true,
    val dandruffShampooIntervalDays: Int = 4,
    val dandruffShampooTime1: DailyTime = DailyTime(9, 0),
    val dandruffShampooTime2: DailyTime = DailyTime(21, 0),

    // Anchor 7: Change Bedsheet (Weekly)
    val bedsheetEnabled: Boolean = true,
    val bedsheetIntervalDays: Int = 7,
    val bedsheetTargetDayOfWeek: Int = DayOfWeek.SUNDAY.value,
    val bedsheetTime1: DailyTime = DailyTime(11, 0),
    val bedsheetTime2: DailyTime = DailyTime(18, 0),

    // Global reminder & escalation controls
    val remindersEnabled: Boolean = true,
    val constantNagEnabled: Boolean = true,
    val nagIntervalMinutes: Int = 30,
    val intenseAlarmAfterWindow2: Boolean = true,
    val intenseNagIntervalMinutes: Int = 10,
    val snoozeMinutes: Int = 15,

    // Ashwagandha cycling (attached to Supplements anchor)
    val ashwagandhaEnabled: Boolean = true,
    val ashwagandhaOnWeeks: Int = 4,
    val ashwagandhaOffWeeks: Int = 1,
    val ashwagandhaCycleStartIso: String = LocalDate.now().toString(),

    // Stack label & appearance
    val supplementStackLabel: String = "Daily Supplements + Ashwagandha",
    val dynamicOledAccent: Boolean = false,

    // Assistant Webhook Export (strictly OFF by default; HTTPS only)
    val webhookEnabled: Boolean = false,
    val webhookUrl: String = "",
    val webhookDailySummaryEnabled: Boolean = true,
    val webhookDailySummaryTime: DailyTime = DailyTime(23, 59)
) {
    val ashwagandhaCycleStartDate: LocalDate
        get() = runCatching { LocalDate.parse(ashwagandhaCycleStartIso) }
            .getOrElse { LocalDate.now() }

    val bedsheetDayOfWeek: DayOfWeek
        get() = DayOfWeek.of(bedsheetTargetDayOfWeek.coerceIn(1, 7))

    fun scheduleFor(anchor: AnchorType): AnchorScheduleConfig = when (anchor) {
        AnchorType.SUPPLEMENTS -> AnchorScheduleConfig(supplementsEnabled, criticalTime1, criticalTime2)
        AnchorType.NASAL_SPRAY -> AnchorScheduleConfig(nasalSprayEnabled, nasalSprayTime1, nasalSprayTime2)
        AnchorType.SHOWER -> AnchorScheduleConfig(showerEnabled, showerTime1, showerTime2)
        AnchorType.COOKING -> AnchorScheduleConfig(cookingEnabled, cookingTime1, cookingTime2)
        AnchorType.HOME_MEAL -> AnchorScheduleConfig(mealEnabled, mealTime1, mealTime2)
        AnchorType.DANDRUFF_SHAMPOO -> AnchorScheduleConfig(dandruffShampooEnabled, dandruffShampooTime1, dandruffShampooTime2)
        AnchorType.BEDSHEET -> AnchorScheduleConfig(bedsheetEnabled, bedsheetTime1, bedsheetTime2)
    }

    fun sortedCriticalTimes(): List<DailyTime> = scheduleFor(AnchorType.SUPPLEMENTS).sortedTimes()
}
