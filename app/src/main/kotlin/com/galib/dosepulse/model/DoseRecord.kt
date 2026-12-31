package com.galib.dosepulse.model

import java.time.LocalDate

/**
 * The six core depression & anxiety early-warning anchors tracked by DosePulse.
 */
enum class AnchorType(
    val dbValue: String,
    val title: String,
    val shortTitle: String,
    val actionVerb: String,
    val doneLabel: String,
    val isWeekly: Boolean,
    val notificationId: Int,
    val requestCodeBase: Int
) {
    SUPPLEMENTS(
        dbValue = "SUPPLEMENTS",
        title = "Daily Supplements",
        shortTitle = "Supplements",
        actionVerb = "Take supplements",
        doneLabel = "Taken",
        isWeekly = false,
        notificationId = 4101,
        requestCodeBase = 2100
    ),
    NASAL_SPRAY(
        dbValue = "NASAL_SPRAY",
        title = "Allergy Nasal Spray",
        shortTitle = "Nasal Spray",
        actionVerb = "Take allergy nasal spray",
        doneLabel = "Sprayed",
        isWeekly = false,
        notificationId = 4105,
        requestCodeBase = 2500
    ),
    SHOWER(
        dbValue = "SHOWER",
        title = "Daily Shower",
        shortTitle = "Shower",
        actionVerb = "Take a shower",
        doneLabel = "Showered",
        isWeekly = false,
        notificationId = 4102,
        requestCodeBase = 2200
    ),
    COOKING(
        dbValue = "COOKING",
        title = "Daily Cooking",
        shortTitle = "Cooking",
        actionVerb = "Cook something at home",
        doneLabel = "Cooked",
        isWeekly = false,
        notificationId = 4106,
        requestCodeBase = 2600
    ),
    HOME_MEAL(
        dbValue = "HOME_MEAL",
        title = "Healthy Home-Cooked Meal",
        shortTitle = "Home Meal",
        actionVerb = "Eat a home-cooked meal",
        doneLabel = "Ate Home-Cooked",
        isWeekly = false,
        notificationId = 4103,
        requestCodeBase = 2300
    ),
    BEDSHEET(
        dbValue = "BEDSHEET",
        title = "Change Bedsheet",
        shortTitle = "Bedsheet",
        actionVerb = "Change your bedsheet",
        doneLabel = "Sheets Changed",
        isWeekly = true,
        notificationId = 4104,
        requestCodeBase = 2400
    );

    val isDaily: Boolean get() = !isWeekly

    companion object {
        val dailyAnchors: List<AnchorType> = entries.filter { it.isDaily }

        fun fromDbValue(value: String?): AnchorType =
            entries.firstOrNull { it.dbValue == value } ?: SUPPLEMENTS
    }
}

enum class DoseStatus(val dbValue: String) {
    TAKEN("TAKEN"),
    SKIPPED("SKIPPED");

    companion object {
        fun fromDbValue(value: String): DoseStatus =
            entries.firstOrNull { it.dbValue == value } ?: SKIPPED
    }
}

data class DoseRecord(
    val dateIso: String,
    val anchorType: AnchorType = AnchorType.SUPPLEMENTS,
    val status: DoseStatus,
    val loggedAtEpochMillis: Long,
    val ashwagandhaSkipped: Boolean = false,
    val ashwagandhaOffWeek: Boolean = false,
    val note: String = ""
) {
    val date: LocalDate
        get() = LocalDate.parse(dateIso)

    val stableKey: String
        get() = "${dateIso}_${anchorType.dbValue}"
}
