package com.galib.dosepulse.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bed
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Sanitizer
import androidx.compose.material.icons.rounded.Shower
import androidx.compose.material.icons.rounded.SoupKitchen
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.galib.dosepulse.model.AnchorType
import com.galib.dosepulse.ui.theme.CoralMeal
import com.galib.dosepulse.ui.theme.CoralMealContainer
import com.galib.dosepulse.ui.theme.EmeraldContainer
import com.galib.dosepulse.ui.theme.EmeraldPrimary
import com.galib.dosepulse.ui.theme.GoldCooking
import com.galib.dosepulse.ui.theme.GoldCookingContainer
import com.galib.dosepulse.ui.theme.MistShampoo
import com.galib.dosepulse.ui.theme.MistShampooContainer
import com.galib.dosepulse.ui.theme.SkyContainer
import com.galib.dosepulse.ui.theme.SkyTertiary
import com.galib.dosepulse.ui.theme.TealSpray
import com.galib.dosepulse.ui.theme.TealSprayContainer
import com.galib.dosepulse.ui.theme.VioletBedsheet
import com.galib.dosepulse.ui.theme.VioletBedsheetContainer

fun AnchorType.icon(): ImageVector = when (this) {
    AnchorType.SUPPLEMENTS -> Icons.Rounded.Medication
    AnchorType.NASAL_SPRAY -> Icons.Rounded.WaterDrop
    AnchorType.SHOWER -> Icons.Rounded.Shower
    AnchorType.COOKING -> Icons.Rounded.SoupKitchen
    AnchorType.HOME_MEAL -> Icons.Rounded.Restaurant
    AnchorType.DANDRUFF_SHAMPOO -> Icons.Rounded.Sanitizer
    AnchorType.BEDSHEET -> Icons.Rounded.Bed
}

fun AnchorType.accentColor(): Color = when (this) {
    AnchorType.SUPPLEMENTS -> EmeraldPrimary
    AnchorType.NASAL_SPRAY -> TealSpray
    AnchorType.SHOWER -> SkyTertiary
    AnchorType.COOKING -> GoldCooking
    AnchorType.HOME_MEAL -> CoralMeal
    AnchorType.DANDRUFF_SHAMPOO -> MistShampoo
    AnchorType.BEDSHEET -> VioletBedsheet
}

fun AnchorType.accentContainerColor(): Color = when (this) {
    AnchorType.SUPPLEMENTS -> EmeraldContainer
    AnchorType.NASAL_SPRAY -> TealSprayContainer
    AnchorType.SHOWER -> SkyContainer
    AnchorType.COOKING -> GoldCookingContainer
    AnchorType.HOME_MEAL -> CoralMealContainer
    AnchorType.DANDRUFF_SHAMPOO -> MistShampooContainer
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
    AnchorType.NASAL_SPRAY -> listOf(
        "Ran out / empty bottle",
        "Left spray at home",
        "Nose irritated today",
        "Forgot until late"
    )
    AnchorType.SHOWER -> listOf(
        "Low energy / exhaustion",
        "Overwhelmed today",
        "Sick / unwell",
        "Will shower first thing tomorrow"
    )
    AnchorType.COOKING -> listOf(
        "No energy to cook",
        "Eating yesterday's leftovers",
        "No groceries at home",
        "Away from kitchen"
    )
    AnchorType.HOME_MEAL -> listOf(
        "No energy to cook",
        "No groceries at home",
        "Ordered food instead",
        "Low appetite"
    )
    AnchorType.DANDRUFF_SHAMPOO -> listOf(
        "Skipped shower today",
        "Ran out of shampoo",
        "Used regular shampoo",
        "Will use tomorrow"
    )
    AnchorType.BEDSHEET -> listOf(
        "No clean sheets ready",
        "Low energy today",
        "Doing laundry tomorrow",
        "Away from home"
    )
}
