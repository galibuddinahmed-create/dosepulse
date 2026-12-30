package com.galib.dosepulse.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bed
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Shower
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.galib.dosepulse.model.AnchorType
import com.galib.dosepulse.ui.theme.CoralMeal
import com.galib.dosepulse.ui.theme.CoralMealContainer
import com.galib.dosepulse.ui.theme.EmeraldContainer
import com.galib.dosepulse.ui.theme.EmeraldPrimary
import com.galib.dosepulse.ui.theme.SkyContainer
import com.galib.dosepulse.ui.theme.SkyTertiary
import com.galib.dosepulse.ui.theme.VioletBedsheet
import com.galib.dosepulse.ui.theme.VioletBedsheetContainer

fun AnchorType.icon(): ImageVector = when (this) {
    AnchorType.SUPPLEMENTS -> Icons.Rounded.Medication
    AnchorType.SHOWER -> Icons.Rounded.Shower
    AnchorType.HOME_MEAL -> Icons.Rounded.Restaurant
    AnchorType.BEDSHEET -> Icons.Rounded.Bed
}

fun AnchorType.accentColor(): Color = when (this) {
    AnchorType.SUPPLEMENTS -> EmeraldPrimary
    AnchorType.SHOWER -> SkyTertiary
    AnchorType.HOME_MEAL -> CoralMeal
    AnchorType.BEDSHEET -> VioletBedsheet
}

fun AnchorType.accentContainerColor(): Color = when (this) {
    AnchorType.SUPPLEMENTS -> EmeraldContainer
    AnchorType.SHOWER -> SkyContainer
    AnchorType.HOME_MEAL -> CoralMealContainer
    AnchorType.BEDSHEET -> VioletBedsheetContainer
}

fun AnchorType.skipPresets(): List<String> = when (this) {
    AnchorType.SUPPLEMENTS -> listOf(
        "Ran out",
        "Low energy",
        "Stomach / fasting",
        "Traveling",
        "Forgot until late"
    )
    AnchorType.SHOWER -> listOf(
        "Low energy / exhaustion",
        "Overwhelmed today",
        "Sick / unwell",
        "Will shower first thing tomorrow"
    )
    AnchorType.HOME_MEAL -> listOf(
        "No energy to cook",
        "No groceries at home",
        "Ordered food instead",
        "Low appetite"
    )
    AnchorType.BEDSHEET -> listOf(
        "No clean sheets ready",
        "Low energy today",
        "Doing laundry tomorrow",
        "Away from home"
    )
}
