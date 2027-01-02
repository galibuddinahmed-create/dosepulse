package com.galib.dosepulse.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.galib.dosepulse.domain.AshwagandhaCycleCalculator
import com.galib.dosepulse.model.AnchorType
import com.galib.dosepulse.model.DoseRecord
import com.galib.dosepulse.model.DoseStatus
import com.galib.dosepulse.ui.components.CriticalTimePickerDialog
import com.galib.dosepulse.ui.components.CycleStartDatePickerDialog
import com.galib.dosepulse.ui.components.EditRecordDialog
import com.galib.dosepulse.ui.components.PickAnchorForDateDialog
import com.galib.dosepulse.ui.components.SkipReasonBottomSheet
import com.galib.dosepulse.ui.screens.HistoryScreen
import com.galib.dosepulse.ui.screens.SettingsScreen
import com.galib.dosepulse.ui.screens.TodayScreen
import com.galib.dosepulse.ui.theme.DosePulseTheme
import java.time.LocalDate

private enum class DoseTab(val label: String, val icon: ImageVector) {
    TODAY("Today", Icons.Rounded.HealthAndSafety),
    RECORD("Record", Icons.Rounded.History),
    SETTINGS("Settings", Icons.Rounded.Tune)
}

@Composable
fun DosePulseRoot(
    viewModel: DosePulseViewModel,
    hasNotificationPermission: Boolean,
    canScheduleExactAlarms: Boolean,
    canUseFullScreenIntent: Boolean,
    isIgnoringBatteryOptimizations: Boolean,
    onRequestNotificationPermission: () -> Unit,
    onOpenExactAlarmSettings: () -> Unit,
    onOpenFullScreenAlarmSettings: () -> Unit,
    onOpenBatterySettings: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var selectedTab by rememberSaveable { mutableStateOf(DoseTab.TODAY) }
    var editingTimeTarget by remember { mutableStateOf<Pair<AnchorType, Int>?>(null) }
    var showWebhookSummaryTimePicker by remember { mutableStateOf(false) }
    var skippingAnchor by remember { mutableStateOf<AnchorType?>(null) }
    var showStartDatePicker by remember { mutableStateOf(false) }
    var pickingAnchorForDate by remember { mutableStateOf<LocalDate?>(null) }
    var editingRecord by remember { mutableStateOf<Pair<DoseRecord, Boolean>?>(null) }

    fun openEditorFor(date: LocalDate, anchor: AnchorType) {
        val existing = state.records.firstOrNull { it.date == date && it.anchorType == anchor }
        if (existing != null) {
            editingRecord = existing to true
        } else {
            val isSupp = anchor == AnchorType.SUPPLEMENTS
            val cycle = if (isSupp) AshwagandhaCycleCalculator.calculate(state.settings, date) else null
            editingRecord = DoseRecord(
                dateIso = date.toString(),
                anchorType = anchor,
                status = DoseStatus.TAKEN,
                loggedAtEpochMillis = System.currentTimeMillis(),
                ashwagandhaSkipped = cycle?.isOffWeek == true,
                ashwagandhaOffWeek = cycle?.isOffWeek == true,
                note = ""
            ) to false
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    DosePulseTheme(dynamicAccent = state.settings.dynamicOledAccent) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                Column {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.background
                    ) {
                        DoseTab.entries.forEach { tab ->
                            val isSelected = selectedTab == tab
                            NavigationBarItem(
                                selected = isSelected,
                                onClick = { selectedTab = tab },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            when (selectedTab) {
                DoseTab.TODAY -> TodayScreen(
                    state = state,
                    hasNotificationPermission = hasNotificationPermission,
                    canScheduleExactAlarms = canScheduleExactAlarms,
                    canUseFullScreenIntent = canUseFullScreenIntent,
                    onRequestNotificationPermission = onRequestNotificationPermission,
                    onOpenExactAlarmSettings = onOpenExactAlarmSettings,
                    onOpenFullScreenAlarmSettings = onOpenFullScreenAlarmSettings,
                    onMarkDone = { anchor -> viewModel.markDone(anchor, state.today) },
                    onOpenSkipSheet = { anchor -> skippingAnchor = anchor },
                    onSnooze = { anchor -> viewModel.snoozeAnchor(anchor) },
                    onUndoToday = { anchor -> viewModel.undoRecord(state.today, anchor) },
                    onEditAnchorTime = { anchor, slot -> editingTimeTarget = anchor to slot },
                    onNavigateToSettings = { selectedTab = DoseTab.SETTINGS },
                    contentPadding = innerPadding
                )

                DoseTab.RECORD -> HistoryScreen(
                    state = state,
                    onAnchorFilterSelected = viewModel::setHistoryAnchorFilter,
                    onStatusFilterSelected = viewModel::setHistoryStatusFilter,
                    onEditRecord = { editingRecord = it to true },
                    onQuickLogDate = { date ->
                        val filterAnchor = state.historyAnchorFilter
                        if (filterAnchor != null) {
                            openEditorFor(date, filterAnchor)
                        } else {
                            pickingAnchorForDate = date
                        }
                    },
                    contentPadding = innerPadding
                )

                DoseTab.SETTINGS -> SettingsScreen(
                    state = state,
                    hasNotificationPermission = hasNotificationPermission,
                    canScheduleExactAlarms = canScheduleExactAlarms,
                    canUseFullScreenIntent = canUseFullScreenIntent,
                    isIgnoringBatteryOptimizations = isIgnoringBatteryOptimizations,
                    onToggleAnchor = viewModel::setAnchorEnabled,
                    onEditAnchorTime = { anchor, slot -> editingTimeTarget = anchor to slot },
                    onChangeShampooInterval = viewModel::setDandruffShampooIntervalDays,
                    onChangeBedsheetInterval = viewModel::setBedsheetIntervalDays,
                    onSelectBedsheetDay = viewModel::setBedsheetTargetDay,
                    onToggleReminders = viewModel::setRemindersEnabled,
                    onToggleConstantNag = viewModel::setConstantNagEnabled,
                    onSelectNagInterval = viewModel::setNagIntervalMinutes,
                    onToggleIntenseAlarmAfterWindow2 = viewModel::setIntenseAlarmAfterWindow2,
                    onSelectIntenseNagInterval = viewModel::setIntenseNagIntervalMinutes,
                    onSelectSnoozeMinutes = viewModel::setSnoozeMinutes,
                    onSendTestNotification = viewModel::sendTestNotification,
                    onTriggerTestIntenseAlarm = viewModel::triggerTestIntenseAlarm,
                    onToggleAshwagandha = viewModel::setAshwagandhaEnabled,
                    onChangeAshwaOnWeeks = viewModel::setAshwagandhaOnWeeks,
                    onChangeAshwaOffWeeks = viewModel::setAshwagandhaOffWeeks,
                    onPickAshwaStartDate = { showStartDatePicker = true },
                    onSaveStackLabel = viewModel::setSupplementStackLabel,
                    onToggleDynamicAccent = viewModel::setDynamicOledAccent,
                    onToggleWebhookEnabled = viewModel::setWebhookEnabled,
                    onSaveWebhookUrl = viewModel::saveWebhookUrl,
                    onSaveWebhookSecret = viewModel::saveWebhookSecret,
                    onClearWebhookSecret = viewModel::clearWebhookSecret,
                    onToggleWebhookDailySummary = viewModel::setWebhookDailySummaryEnabled,
                    onEditWebhookSummaryTime = { showWebhookSummaryTimePicker = true },
                    onSendWebhookTest = viewModel::sendWebhookTest,
                    onClearWebhookQueue = viewModel::clearWebhookQueue,
                    onRetryWebhookQueue = viewModel::retryWebhookQueue,
                    onRequestNotificationPermission = onRequestNotificationPermission,
                    onOpenExactAlarmSettings = onOpenExactAlarmSettings,
                    onOpenFullScreenAlarmSettings = onOpenFullScreenAlarmSettings,
                    onOpenBatterySettings = onOpenBatterySettings,
                    contentPadding = innerPadding
                )
            }
        }

        // Dialogs & Bottom Sheets
        editingTimeTarget?.let { (anchor, slot) ->
            val cfg = state.settings.scheduleFor(anchor)
            val initial = if (slot == 1) cfg.time1 else cfg.time2
            CriticalTimePickerDialog(
                title = "${anchor.shortTitle} — Window $slot",
                initialTime = initial,
                onDismiss = { editingTimeTarget = null },
                onConfirm = { picked ->
                    viewModel.updateAnchorTime(anchor, slot, picked)
                    editingTimeTarget = null
                }
            )
        }

        skippingAnchor?.let { anchor ->
            SkipReasonBottomSheet(
                anchor = anchor,
                onDismiss = { skippingAnchor = null },
                onConfirmSkip = { reason ->
                    viewModel.markSkipped(anchor, state.today, reason)
                    skippingAnchor = null
                }
            )
        }

        if (showStartDatePicker) {
            CycleStartDatePickerDialog(
                initialDate = state.settings.ashwagandhaCycleStartDate,
                onDismiss = { showStartDatePicker = false },
                onConfirm = { pickedDate ->
                    viewModel.setAshwagandhaStartDate(pickedDate)
                    showStartDatePicker = false
                }
            )
        }

        if (showWebhookSummaryTimePicker) {
            CriticalTimePickerDialog(
                title = "Daily Summary Time",
                initialTime = state.settings.webhookDailySummaryTime,
                onDismiss = { showWebhookSummaryTimePicker = false },
                onConfirm = { picked ->
                    viewModel.setWebhookDailySummaryTime(picked)
                    showWebhookSummaryTimePicker = false
                }
            )
        }

        pickingAnchorForDate?.let { date ->
            PickAnchorForDateDialog(
                date = date,
                onDismiss = { pickingAnchorForDate = null },
                onSelectAnchor = { anchor ->
                    pickingAnchorForDate = null
                    openEditorFor(date, anchor)
                }
            )
        }

        editingRecord?.let { (rec, isExisting) ->
            EditRecordDialog(
                record = rec,
                isExisting = isExisting,
                onDismiss = { editingRecord = null },
                onSave = { updated ->
                    viewModel.updateRecord(updated)
                    editingRecord = null
                },
                onDelete = { date, anchor ->
                    viewModel.undoRecord(date, anchor)
                    editingRecord = null
                }
            )
        }
    }
}
