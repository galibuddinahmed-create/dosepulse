package com.galib.dosepulse.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AlarmOn
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.galib.dosepulse.model.AnchorType
import com.galib.dosepulse.ui.DosePulseUiState
import com.galib.dosepulse.ui.components.OledCard
import com.galib.dosepulse.ui.components.StatusPill
import com.galib.dosepulse.ui.components.accentColor
import com.galib.dosepulse.ui.components.icon
import com.galib.dosepulse.webhook.WebhookUrlValidator
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    state: DosePulseUiState,
    hasNotificationPermission: Boolean,
    canScheduleExactAlarms: Boolean,
    canUseFullScreenIntent: Boolean,
    isIgnoringBatteryOptimizations: Boolean,
    onToggleAnchor: (AnchorType, Boolean) -> Unit,
    onEditAnchorTime: (AnchorType, Int) -> Unit,
    onChangeShampooInterval: (Int) -> Unit,
    onChangeBedsheetInterval: (Int) -> Unit,
    onSelectBedsheetDay: (DayOfWeek) -> Unit,
    onToggleReminders: (Boolean) -> Unit,
    onToggleConstantNag: (Boolean) -> Unit,
    onSelectNagInterval: (Int) -> Unit,
    onToggleIntenseAlarmAfterWindow2: (Boolean) -> Unit,
    onSelectIntenseNagInterval: (Int) -> Unit,
    onSelectSnoozeMinutes: (Int) -> Unit,
    onSendTestNotification: (AnchorType) -> Unit,
    onTriggerTestIntenseAlarm: () -> Unit,
    onToggleAshwagandha: (Boolean) -> Unit,
    onChangeAshwaOnWeeks: (Int) -> Unit,
    onChangeAshwaOffWeeks: (Int) -> Unit,
    onPickAshwaStartDate: () -> Unit,
    onSaveStackLabel: (String) -> Unit,
    onToggleDynamicAccent: (Boolean) -> Unit,
    onToggleWebhookEnabled: (Boolean) -> Unit,
    onSaveWebhookUrl: (String) -> Unit,
    onSaveWebhookSecret: (String) -> Unit,
    onClearWebhookSecret: () -> Unit,
    onToggleWebhookDailySummary: (Boolean) -> Unit,
    onEditWebhookSummaryTime: () -> Unit,
    onSendWebhookTest: (String?, String?) -> Unit,
    onClearWebhookQueue: () -> Unit,
    onRetryWebhookQueue: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onOpenExactAlarmSettings: () -> Unit,
    onOpenFullScreenAlarmSettings: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    contentPadding: PaddingValues
) {
    val dateFmt = remember { DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault()) }
    val shortDateFmt = remember { DateTimeFormatter.ofPattern("MMM d", Locale.getDefault()) }
    val dateTimeFmt = remember { DateTimeFormatter.ofPattern("MMM d, h:mm a", Locale.getDefault()) }
    var stackDraft by remember(state.settings.supplementStackLabel) {
        mutableStateOf(state.settings.supplementStackLabel)
    }
    var webhookUrlDraft by remember(state.settings.webhookUrl) {
        mutableStateOf(state.settings.webhookUrl)
    }
    var webhookSecretDraft by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 12.dp,
            bottom = contentPadding.calculateBottomPadding() + 28.dp
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(modifier = Modifier.padding(horizontal = 4.dp)) {
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Anchor reminder windows, intense Window-2 alarms & Ashwagandha cycle",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Global Persistent Nagging & Window-2 Intense Alarm Controls
        item {
            OledCard {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsActive,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary
                    )
                    Text(
                        text = "Persistent Reminders & Alarm Escalation",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                Spacer(Modifier.height(12.dp))

                SettingSwitchRow(
                    title = "Master Reminders",
                    subtitle = "Fire alarms for all enabled anchors",
                    checked = state.settings.remindersEnabled,
                    onCheckedChange = onToggleReminders
                )

                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 10.dp),
                    color = MaterialTheme.colorScheme.outlineVariant
                )

                SettingSwitchRow(
                    title = "Daytime Follow-Up (Nag)",
                    subtitle = "Keep nudging between Window 1 and Window 2 until marked Done or Skipped",
                    checked = state.settings.constantNagEnabled,
                    enabled = state.settings.remindersEnabled,
                    onCheckedChange = onToggleConstantNag
                )

                if (state.settings.remindersEnabled && state.settings.constantNagEnabled) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Daytime follow-up interval",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(15, 30, 45, 60).forEach { mins ->
                            FilterChip(
                                selected = state.settings.nagIntervalMinutes == mins,
                                onClick = { onSelectNagInterval(mins) },
                                label = { Text("${mins}m") }
                            )
                        }
                    }
                }

                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 12.dp),
                    color = MaterialTheme.colorScheme.outlineVariant
                )

                SettingSwitchRow(
                    title = "Intense Alarm After Window 2",
                    subtitle = "Rings an alarm and opens the app to acknowledge unfinished tasks once Window 2 passes (e.g., 9:00 PM)",
                    checked = state.settings.intenseAlarmAfterWindow2,
                    enabled = state.settings.remindersEnabled,
                    onCheckedChange = onToggleIntenseAlarmAfterWindow2
                )

                if (state.settings.remindersEnabled && state.settings.intenseAlarmAfterWindow2) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Post-Window-2 intense alarm repeat",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(5, 10, 15, 30).forEach { mins ->
                            FilterChip(
                                selected = state.settings.intenseNagIntervalMinutes == mins,
                                onClick = { onSelectIntenseNagInterval(mins) },
                                label = { Text("${mins}m") }
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = onTriggerTestIntenseAlarm,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.AlarmOn, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Test Intense Alarm Screen")
                    }
                }

                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Notification snooze duration",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(10, 15, 30, 60).forEach { mins ->
                        FilterChip(
                            selected = state.settings.snoozeMinutes == mins,
                            onClick = { onSelectSnoozeMinutes(mins) },
                            label = { Text("${mins}m") }
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Send test notification",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AnchorType.entries.forEach { anchor ->
                        OutlinedButton(
                            onClick = { onSendTestNotification(anchor) },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(anchor.shortTitle, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }

        // Anchor Schedules Section Header
        item {
            Text(
                text = "7 Anti-Avoidance Anchors",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }

        // Daily Anchor Schedule Cards (Supplements, Nasal Spray, Shower, Cooking, Home Meal)
        AnchorType.dailyAnchors.forEach { anchor ->
            item(key = "cfg_${anchor.dbValue}") {
                val cfg = state.settings.scheduleFor(anchor)
                val desc = when (anchor) {
                    AnchorType.SUPPLEMENTS -> "Once every 24h • 2 reminder windows"
                    AnchorType.NASAL_SPRAY -> "Daily allergy nasal spray • 2 reminder windows"
                    AnchorType.SHOWER -> "Daily baseline reset • 2 reminder windows"
                    AnchorType.COOKING -> "Cook something at home daily • 2 windows"
                    AnchorType.HOME_MEAL -> "At least 1 healthy home-cooked meal daily • 2 windows"
                    AnchorType.DANDRUFF_SHAMPOO, AnchorType.BEDSHEET -> ""
                }
                OledCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = anchor.icon(),
                                contentDescription = null,
                                tint = anchor.accentColor()
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(anchor.title, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = desc,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = cfg.enabled,
                            onCheckedChange = { onToggleAnchor(anchor, it) }
                        )
                    }

                    if (cfg.enabled) {
                        Spacer(Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            TimeSlotButton(
                                label = "Window 1",
                                timeText = cfg.time1.format12Hour(),
                                accent = anchor.accentColor(),
                                onClick = { onEditAnchorTime(anchor, 1) },
                                modifier = Modifier.weight(1f)
                            )
                            TimeSlotButton(
                                label = "Window 2 (Alarm)",
                                timeText = cfg.time2.format12Hour(),
                                accent = anchor.accentColor(),
                                onClick = { onEditAnchorTime(anchor, 2) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // Dandruff Shampoo Schedule Card (Every 4th Day)
        item {
            val cfg = state.settings.scheduleFor(AnchorType.DANDRUFF_SHAMPOO)
            val accent = AnchorType.DANDRUFF_SHAMPOO.accentColor()
            OledCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = AnchorType.DANDRUFF_SHAMPOO.icon(),
                            contentDescription = null,
                            tint = accent
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Dandruff Shampoo", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "Every ${ordinalDay(state.settings.dandruffShampooIntervalDays)} day • nags daily once overdue",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Switch(
                        checked = cfg.enabled,
                        onCheckedChange = { onToggleAnchor(AnchorType.DANDRUFF_SHAMPOO, it) }
                    )
                }

                if (cfg.enabled) {
                    Spacer(Modifier.height(12.dp))
                    NumericStepperRow(
                        title = "Use cadence",
                        subtitle = "Repeat interval (default: every 4th day)",
                        valueText = "${state.settings.dandruffShampooIntervalDays}d",
                        value = state.settings.dandruffShampooIntervalDays,
                        min = 2,
                        max = 14,
                        onChange = onChangeShampooInterval
                    )

                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        TimeSlotButton(
                            label = "Window 1",
                            timeText = cfg.time1.format12Hour(),
                            accent = accent,
                            onClick = { onEditAnchorTime(AnchorType.DANDRUFF_SHAMPOO, 1) },
                            modifier = Modifier.weight(1f)
                        )
                        TimeSlotButton(
                            label = "Window 2 (Alarm)",
                            timeText = cfg.time2.format12Hour(),
                            accent = accent,
                            onClick = { onEditAnchorTime(AnchorType.DANDRUFF_SHAMPOO, 2) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Weekly Bedsheet Schedule Card
        item {
            val cfg = state.settings.scheduleFor(AnchorType.BEDSHEET)
            val accent = AnchorType.BEDSHEET.accentColor()
            OledCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = AnchorType.BEDSHEET.icon(),
                            contentDescription = null,
                            tint = accent
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Change Bedsheet (Weekly)", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "Nags daily once overdue until changed",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Switch(
                        checked = cfg.enabled,
                        onCheckedChange = { onToggleAnchor(AnchorType.BEDSHEET, it) }
                    )
                }

                if (cfg.enabled) {
                    Spacer(Modifier.height(12.dp))
                    NumericStepperRow(
                        title = "Change cadence",
                        subtitle = "Freshness interval (default: 7 days / weekly)",
                        valueText = "${state.settings.bedsheetIntervalDays}d",
                        value = state.settings.bedsheetIntervalDays,
                        min = 3,
                        max = 21,
                        onChange = onChangeBedsheetInterval
                    )

                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Preferred sheet-change day (initial target)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        DayOfWeek.entries.forEach { dow ->
                            FilterChip(
                                selected = state.settings.bedsheetDayOfWeek == dow,
                                onClick = { onSelectBedsheetDay(dow) },
                                label = {
                                    Text(dow.getDisplayName(TextStyle.SHORT, Locale.getDefault()))
                                }
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        TimeSlotButton(
                            label = "Window 1",
                            timeText = cfg.time1.format12Hour(),
                            accent = accent,
                            onClick = { onEditAnchorTime(AnchorType.BEDSHEET, 1) },
                            modifier = Modifier.weight(1f)
                        )
                        TimeSlotButton(
                            label = "Window 2 (Alarm)",
                            timeText = cfg.time2.format12Hour(),
                            accent = accent,
                            onClick = { onEditAnchorTime(AnchorType.BEDSHEET, 2) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Ashwagandha Cycling Configuration
        item {
            OledCard(
                borderColor = if (state.cycleStatus.isOffWeek) {
                    MaterialTheme.colorScheme.secondary.copy(alpha = 0.65f)
                } else {
                    MaterialTheme.colorScheme.outlineVariant
                }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Spa,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary
                        )
                        Text(
                            text = "Ashwagandha Cycling",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    Switch(
                        checked = state.settings.ashwagandhaEnabled,
                        onCheckedChange = onToggleAshwagandha
                    )
                }

                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Reminds you to skip Ashwagandha during scheduled off-weeks (default: 4 weeks ON, 1 week OFF).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (state.settings.ashwagandhaEnabled) {
                    Spacer(Modifier.height(14.dp))
                    NumericStepperRow(
                        title = "Weeks ON",
                        subtitle = "Take Ashwagandha normally",
                        valueText = "${state.settings.ashwagandhaOnWeeks}w",
                        value = state.settings.ashwagandhaOnWeeks,
                        min = 1,
                        max = 12,
                        onChange = onChangeAshwaOnWeeks
                    )
                    Spacer(Modifier.height(10.dp))
                    NumericStepperRow(
                        title = "Weeks OFF (Skip)",
                        subtitle = "Pause Ashwagandha & warn in reminders",
                        valueText = "${state.settings.ashwagandhaOffWeeks}w",
                        value = state.settings.ashwagandhaOffWeeks,
                        min = 1,
                        max = 4,
                        onChange = onChangeAshwaOffWeeks
                    )
                    Spacer(Modifier.height(12.dp))
                    Surface(
                        onClick = onPickAshwaStartDate,
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Cycle Start Date (Day 1 ON)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = state.settings.ashwagandhaCycleStartDate.format(dateFmt),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.CalendarMonth,
                                contentDescription = "Pick start date",
                                tint = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = if (state.cycleStatus.isOffWeek) {
                                    "Current: OFF-WEEK (Day ${state.cycleStatus.dayInPhase}/${state.cycleStatus.totalDaysInPhase}) • ends ${state.cycleStatus.currentPhaseEndDate.format(shortDateFmt)}"
                                } else {
                                    "Current: ON Phase (Day ${state.cycleStatus.dayInPhase}/${state.cycleStatus.totalDaysInPhase})"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = if (state.cycleStatus.isOffWeek) {
                                    MaterialTheme.colorScheme.secondary
                                } else {
                                    MaterialTheme.colorScheme.primary
                                }
                            )
                            state.cycleStatus.upcomingOffWeeks.forEachIndexed { idx, (start, end) ->
                                Text(
                                    text = "Upcoming skip week ${idx + 1}: ${start.format(shortDateFmt)} – ${end.format(shortDateFmt)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // Stack & OLED Appearance
        item {
            OledCard {
                Text(
                    text = "Stack & OLED Appearance",
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(Modifier.height(10.dp))

                OutlinedTextField(
                    value = stackDraft,
                    onValueChange = { stackDraft = it.take(80) },
                    label = { Text("Supplement stack label") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                )
                if (stackDraft.trim() != state.settings.supplementStackLabel) {
                    Spacer(Modifier.height(8.dp))
                    FilledTonalButton(
                        onClick = { onSaveStackLabel(stackDraft.trim()) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Save Stack Label")
                    }
                }

                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 12.dp),
                    color = MaterialTheme.colorScheme.outlineVariant
                )

                SettingSwitchRow(
                    title = "Material You Dynamic Accent",
                    subtitle = "Use wallpaper accents while preserving pure #000000 OLED black surfaces",
                    checked = state.settings.dynamicOledAccent,
                    onCheckedChange = onToggleDynamicAccent
                )
            }
        }

        // Assistant Webhook Export Section
        item {
            val wh = state.webhookStatus
            val urlValidationError = remember(webhookUrlDraft) {
                if (webhookUrlDraft.isBlank()) null else WebhookUrlValidator.validate(webhookUrlDraft)
            }
            val effectiveUrlValid = WebhookUrlValidator.isValid(webhookUrlDraft)
            val canSendTest = effectiveUrlValid && (webhookSecretDraft.isNotBlank() || wh.hasSecretSaved)

            OledCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CloudUpload,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Assistant Webhook",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "HTTPS + HMAC-SHA256 export of anchor events (off by default)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Switch(
                        checked = state.settings.webhookEnabled,
                        onCheckedChange = { enable ->
                            if (enable) {
                                if (effectiveUrlValid && webhookUrlDraft.trim() != state.settings.webhookUrl) {
                                    onSaveWebhookUrl(webhookUrlDraft.trim())
                                }
                                if (webhookSecretDraft.isNotBlank()) {
                                    onSaveWebhookSecret(webhookSecretDraft)
                                    webhookSecretDraft = ""
                                }
                            }
                            onToggleWebhookEnabled(enable)
                        }
                    )
                }

                Spacer(Modifier.height(12.dp))

                // Webhook URL field (HTTPS only, inline validation)
                OutlinedTextField(
                    value = webhookUrlDraft,
                    onValueChange = { webhookUrlDraft = it.take(300) },
                    label = { Text("Webhook URL (https://...)") },
                    placeholder = { Text("https://assistant.example.com/dosepulse") },
                    singleLine = true,
                    isError = urlValidationError != null,
                    supportingText = {
                        when {
                            urlValidationError != null -> Text(urlValidationError)
                            state.settings.webhookEnabled && webhookUrlDraft.isBlank() ->
                                Text("Enter an HTTPS URL to queue and deliver events")
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                )

                if (webhookUrlDraft.trim() != state.settings.webhookUrl) {
                    Spacer(Modifier.height(6.dp))
                    FilledTonalButton(
                        onClick = { onSaveWebhookUrl(webhookUrlDraft.trim()) },
                        enabled = effectiveUrlValid,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Save Webhook URL")
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Shared Secret field (password masked, hardware-encrypted via AndroidKeyStore)
                OutlinedTextField(
                    value = webhookSecretDraft,
                    onValueChange = { webhookSecretDraft = it.take(256) },
                    label = {
                        Text(
                            if (wh.hasSecretSaved) "Replace shared secret (encrypted)"
                            else "Shared secret (HMAC-SHA256)"
                        )
                    },
                    placeholder = {
                        Text(if (wh.hasSecretSaved) "•••••••••••• (saved securely)" else "Enter shared secret")
                    },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                )

                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (webhookSecretDraft.isNotBlank()) {
                        FilledTonalButton(
                            onClick = {
                                onSaveWebhookSecret(webhookSecretDraft)
                                webhookSecretDraft = ""
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Save Secret")
                        }
                    } else if (wh.hasSecretSaved) {
                        StatusPill(
                            text = "Secret saved (AES-GCM)",
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.primary,
                            icon = Icons.Rounded.Lock
                        )
                        Spacer(Modifier.weight(1f))
                        OutlinedButton(
                            onClick = onClearWebhookSecret,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text("Clear", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }

                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 12.dp),
                    color = MaterialTheme.colorScheme.outlineVariant
                )

                // Daily summary toggle & time picker
                SettingSwitchRow(
                    title = "Daily Summary Event",
                    subtitle = "Sends per-anchor taken/skipped counts once daily (catches up on next open if phone was off)",
                    checked = state.settings.webhookDailySummaryEnabled,
                    enabled = state.settings.webhookEnabled,
                    onCheckedChange = onToggleWebhookDailySummary
                )

                if (state.settings.webhookDailySummaryEnabled) {
                    Spacer(Modifier.height(8.dp))
                    TimeSlotButton(
                        label = "Daily summary time",
                        timeText = state.settings.webhookDailySummaryTime.format12Hour(),
                        accent = MaterialTheme.colorScheme.tertiary,
                        onClick = onEditWebhookSummaryTime,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Spacer(Modifier.height(12.dp))

                // Send test event button
                Button(
                    onClick = {
                        onSendWebhookTest(
                            webhookUrlDraft.trim().takeIf { it.isNotBlank() },
                            webhookSecretDraft.trim().takeIf { it.isNotBlank() }
                        )
                    },
                    enabled = canSendTest && !state.webhookTestInProgress,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    if (state.webhookTestInProgress) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Sending test event...")
                    } else {
                        Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Send Test Event")
                    }
                }

                state.lastWebhookTestResult?.let { testRes ->
                    Spacer(Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (testRes.success) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                        } else {
                            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f)
                        },
                        border = BorderStroke(
                            1.dp,
                            if (testRes.success) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                            else MaterialTheme.colorScheme.error.copy(alpha = 0.5f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = testRes.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (testRes.success) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                // Status & Offline Queue Readout
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val lastSentLabel = wh.lastSuccessAtMillis?.let { ms ->
                            Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).format(dateTimeFmt)
                        } ?: "Never"

                        Text(
                            text = "Last successful send: $lastSentLabel",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        val q = wh.queueStats
                        val queueLine = buildString {
                            append("Queued unsent events: ${q.totalQueued}")
                            val details = mutableListOf<String>()
                            if (q.pendingCount > 0) details += "${q.pendingCount} pending"
                            if (q.permanentFailCount > 0) details += "${q.permanentFailCount} permanent fail"
                            if (q.exhaustedCount > 0) details += "${q.exhaustedCount} exhausted"
                            if (details.isNotEmpty()) append(" (${details.joinToString(", ")})")
                        }
                        Text(
                            text = queueLine,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (q.permanentFailCount > 0 || q.exhaustedCount > 0) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )

                        if (!wh.lastError.isNullOrBlank()) {
                            Text(
                                text = "Last error: ${wh.lastError}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onClearWebhookQueue,
                        enabled = wh.queueStats.totalQueued > 0,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Clear Queue")
                    }
                    FilledTonalButton(
                        onClick = onRetryWebhookQueue,
                        enabled = state.settings.webhookEnabled && wh.queueStats.totalQueued > 0,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Retry Now")
                    }
                }
            }
        }

        // Reliability Diagnostics
        item {
            OledCard {
                Text(
                    text = "Alarm Reliability & Permissions",
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(Modifier.height(10.dp))

                DiagnosticRow(
                    title = "Notifications",
                    ok = hasNotificationPermission,
                    actionLabel = "Grant",
                    onAction = onRequestNotificationPermission
                )
                Spacer(Modifier.height(8.dp))
                DiagnosticRow(
                    title = "Exact Alarms",
                    ok = canScheduleExactAlarms,
                    actionLabel = "Enable",
                    onAction = onOpenExactAlarmSettings
                )
                Spacer(Modifier.height(8.dp))
                DiagnosticRow(
                    title = "Full-Screen Alarms",
                    ok = canUseFullScreenIntent,
                    actionLabel = "Allow",
                    onAction = onOpenFullScreenAlarmSettings
                )
                Spacer(Modifier.height(8.dp))
                DiagnosticRow(
                    title = "Unrestricted Battery",
                    ok = isIgnoringBatteryOptimizations,
                    actionLabel = "Optimize",
                    onAction = onOpenBatterySettings
                )
                if (!isIgnoringBatteryOptimizations) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Tip: Setting battery to Unrestricted and allowing Full-Screen Alarms ensures Window-2 alarms ring immediately even on aggressive OEMs.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

private fun ordinalDay(n: Int): String {
    val mod100 = n % 100
    val suffix = if (mod100 in 11..13) {
        "th"
    } else {
        when (n % 10) {
            1 -> "st"
            2 -> "nd"
            3 -> "rd"
            else -> "th"
        }
    }
    return "$n$suffix"
}

@Composable
private fun TimeSlotButton(
    label: String,
    timeText: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = accent
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = timeText,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange
        )
    }
}

@Composable
private fun NumericStepperRow(
    title: String,
    subtitle: String,
    valueText: String,
    value: Int,
    min: Int,
    max: Int,
    onChange: (Int) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilledTonalIconButton(
                onClick = { if (value > min) onChange(value - 1) },
                enabled = value > min,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(Icons.Rounded.Remove, contentDescription = "Decrease $title", modifier = Modifier.size(18.dp))
            }
            Text(
                text = valueText,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.width(36.dp)
            )
            FilledTonalIconButton(
                onClick = { if (value < max) onChange(value + 1) },
                enabled = value < max,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Increase $title", modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun DiagnosticRow(
    title: String,
    ok: Boolean,
    actionLabel: String,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = if (ok) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                contentDescription = null,
                tint = if (ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        if (ok) {
            StatusPill(
                text = "OK",
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.primary
            )
        } else {
            OutlinedButton(
                onClick = onAction,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Text(actionLabel, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}
