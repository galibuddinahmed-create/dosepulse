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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.WarningAmber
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
import androidx.compose.ui.unit.dp
import com.galib.dosepulse.ui.DosePulseUiState
import com.galib.dosepulse.ui.components.OledCard
import com.galib.dosepulse.ui.components.StatusPill
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    state: DosePulseUiState,
    hasNotificationPermission: Boolean,
    canScheduleExactAlarms: Boolean,
    isIgnoringBatteryOptimizations: Boolean,
    onEditCriticalTime1: () -> Unit,
    onEditCriticalTime2: () -> Unit,
    onToggleReminders: (Boolean) -> Unit,
    onToggleConstantNag: (Boolean) -> Unit,
    onSelectNagInterval: (Int) -> Unit,
    onSelectSnoozeMinutes: (Int) -> Unit,
    onSendTestNotification: () -> Unit,
    onToggleAshwagandha: (Boolean) -> Unit,
    onChangeAshwaOnWeeks: (Int) -> Unit,
    onChangeAshwaOffWeeks: (Int) -> Unit,
    onPickAshwaStartDate: () -> Unit,
    onSaveStackLabel: (String) -> Unit,
    onToggleDynamicAccent: (Boolean) -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onOpenExactAlarmSettings: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    contentPadding: PaddingValues
) {
    val dateFmt = remember { DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault()) }
    val shortDateFmt = remember { DateTimeFormatter.ofPattern("MMM d", Locale.getDefault()) }
    var stackDraft by remember(state.settings.supplementStackLabel) {
        mutableStateOf(state.settings.supplementStackLabel)
    }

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
                    text = "Critical times, constant reminders & Ashwagandha cycle",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // 2 Critical Daily Times
        item {
            OledCard {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Schedule,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "2 Critical Daily Times",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Set the two daily moments you usually take your supplements. Once you log Taken or Skip, reminders pause until tomorrow.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TimeSlotButton(
                        label = "Critical Time 1",
                        timeText = state.settings.criticalTime1.format12Hour(),
                        onClick = onEditCriticalTime1,
                        modifier = Modifier.weight(1f)
                    )
                    TimeSlotButton(
                        label = "Critical Time 2",
                        timeText = state.settings.criticalTime2.format12Hour(),
                        onClick = onEditCriticalTime2,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Constant Reminder & Snooze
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
                        text = "24-Hour Constant Reminders",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                Spacer(Modifier.height(12.dp))

                SettingSwitchRow(
                    title = "Daily Reminders",
                    subtitle = "Schedule alarms at your 2 critical times every 24h",
                    checked = state.settings.remindersEnabled,
                    onCheckedChange = onToggleReminders
                )

                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 10.dp),
                    color = MaterialTheme.colorScheme.outlineVariant
                )

                SettingSwitchRow(
                    title = "Constant Follow-Up (Nag)",
                    subtitle = "Keep reminding repeatedly after Critical Time 1 until marked Taken or Skipped",
                    checked = state.settings.constantNagEnabled,
                    enabled = state.settings.remindersEnabled,
                    onCheckedChange = onToggleConstantNag
                )

                if (state.settings.remindersEnabled && state.settings.constantNagEnabled) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "Follow-up interval",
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

                Spacer(Modifier.height(14.dp))
                FilledTonalButton(
                    onClick = onSendTestNotification,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Send Test Reminder Notification")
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
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                    text = "Automatically reminds you to skip Ashwagandha during scheduled off-weeks (default: 4 weeks ON, 1 week OFF).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (state.settings.ashwagandhaEnabled) {
                    Spacer(Modifier.height(14.dp))

                    WeekStepperRow(
                        title = "Weeks ON",
                        subtitle = "Take Ashwagandha normally",
                        value = state.settings.ashwagandhaOnWeeks,
                        min = 1,
                        max = 12,
                        onChange = onChangeAshwaOnWeeks
                    )

                    Spacer(Modifier.height(10.dp))

                    WeekStepperRow(
                        title = "Weeks OFF (Skip)",
                        subtitle = "Pause Ashwagandha & warn in reminders",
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
                            Column {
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

                    // Live preview of upcoming off-weeks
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

        // Daily Stack & OLED Theme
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
                    subtitle = "Use wallpaper accent colors while keeping pure #000000 OLED black surfaces",
                    checked = state.settings.dynamicOledAccent,
                    onCheckedChange = onToggleDynamicAccent
                )
            }
        }

        // System Reliability Diagnostics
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
                    title = "Unrestricted Battery",
                    ok = isIgnoringBatteryOptimizations,
                    actionLabel = "Optimize",
                    onAction = onOpenBatterySettings
                )
                if (!isIgnoringBatteryOptimizations) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Tip: Setting battery to Unrestricted prevents aggressive OEMs from delaying your 24h reminders.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun TimeSlotButton(
    label: String,
    timeText: String,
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
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = timeText,
                style = MaterialTheme.typography.titleLarge,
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
private fun WeekStepperRow(
    title: String,
    subtitle: String,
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
        Column(modifier = Modifier.weight(1f)) {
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
                text = "${value}w",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.width(34.dp)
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
