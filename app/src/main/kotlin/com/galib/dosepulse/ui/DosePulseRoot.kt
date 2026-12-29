package com.galib.dosepulse.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Medication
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
import com.galib.dosepulse.model.DoseRecord
import com.galib.dosepulse.model.DoseStatus
import com.galib.dosepulse.ui.components.CriticalTimePickerDialog
import com.galib.dosepulse.ui.components.CycleStartDatePickerDialog
import com.galib.dosepulse.ui.components.EditRecordDialog
import com.galib.dosepulse.ui.components.SkipReasonBottomSheet
import com.galib.dosepulse.ui.screens.HistoryScreen
import com.galib.dosepulse.ui.screens.SettingsScreen
import com.galib.dosepulse.ui.screens.TodayScreen
import com.galib.dosepulse.ui.theme.DosePulseTheme

private enum class DoseTab(val label: String, val icon: ImageVector) {
    TODAY("Today", Icons.Rounded.Medication),
    RECORD("Record", Icons.Rounded.History),
    SETTINGS("Settings", Icons.Rounded.Tune)
}

@Composable
fun DosePulseRoot(
    viewModel: DosePulseViewModel,
    hasNotificationPermission: Boolean,
    canScheduleExactAlarms: Boolean,
    isIgnoringBatteryOptimizations: Boolean,
    onRequestNotificationPermission: () -> Unit,
    onOpenExactAlarmSettings: () -> Unit,
    onOpenBatterySettings: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var selectedTab by rememberSaveable { mutableStateOf(DoseTab.TODAY) }
    var editingTimeSlot by remember { mutableStateOf<Int?>(null) }
    var showSkipSheet by remember { mutableStateOf(false) }
    var showStartDatePicker by remember { mutableStateOf(false) }
    var editingRecord by remember { mutableStateOf<Pair<DoseRecord, Boolean>?>(null) }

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
                    onRequestNotificationPermission = onRequestNotificationPermission,
                    onOpenExactAlarmSettings = onOpenExactAlarmSettings,
                    onMarkTaken = { viewModel.markTaken(state.today) },
                    onOpenSkipSheet = { showSkipSheet = true },
                    onSnooze = { viewModel.snoozeNow() },
                    onUndoToday = { viewModel.undoRecord(state.today) },
                    onEditCriticalTime1 = { editingTimeSlot = 1 },
                    onEditCriticalTime2 = { editingTimeSlot = 2 },
                    onNavigateToSettings = { selectedTab = DoseTab.SETTINGS },
                    onNavigateToHistory = { selectedTab = DoseTab.RECORD },
                    contentPadding = innerPadding
                )

                DoseTab.RECORD -> HistoryScreen(
                    state = state,
                    onFilterSelected = viewModel::setHistoryFilter,
                    onEditRecord = { editingRecord = it to true },
                    onQuickLogPastDay = { date ->
                        val existing = state.records.firstOrNull { it.date == date }
                        if (existing != null) {
                            editingRecord = existing to true
                        } else {
                            val cycle = AshwagandhaCycleCalculator.calculate(state.settings, date)
                            editingRecord = DoseRecord(
                                dateIso = date.toString(),
                                status = DoseStatus.TAKEN,
                                loggedAtEpochMillis = System.currentTimeMillis(),
                                ashwagandhaSkipped = cycle.isOffWeek,
                                ashwagandhaOffWeek = cycle.isOffWeek,
                                note = ""
                            ) to false
                        }
                    },
                    contentPadding = innerPadding
                )

                DoseTab.SETTINGS -> SettingsScreen(
                    state = state,
                    hasNotificationPermission = hasNotificationPermission,
                    canScheduleExactAlarms = canScheduleExactAlarms,
                    isIgnoringBatteryOptimizations = isIgnoringBatteryOptimizations,
                    onEditCriticalTime1 = { editingTimeSlot = 1 },
                    onEditCriticalTime2 = { editingTimeSlot = 2 },
                    onToggleReminders = viewModel::setRemindersEnabled,
                    onToggleConstantNag = viewModel::setConstantNagEnabled,
                    onSelectNagInterval = viewModel::setNagIntervalMinutes,
                    onSelectSnoozeMinutes = viewModel::setSnoozeMinutes,
                    onSendTestNotification = viewModel::sendTestNotification,
                    onToggleAshwagandha = viewModel::setAshwagandhaEnabled,
                    onChangeAshwaOnWeeks = viewModel::setAshwagandhaOnWeeks,
                    onChangeAshwaOffWeeks = viewModel::setAshwagandhaOffWeeks,
                    onPickAshwaStartDate = { showStartDatePicker = true },
                    onSaveStackLabel = viewModel::setSupplementStackLabel,
                    onToggleDynamicAccent = viewModel::setDynamicOledAccent,
                    onRequestNotificationPermission = onRequestNotificationPermission,
                    onOpenExactAlarmSettings = onOpenExactAlarmSettings,
                    onOpenBatterySettings = onOpenBatterySettings,
                    contentPadding = innerPadding
                )
            }
        }

        // Dialogs & Bottom Sheets
        editingTimeSlot?.let { slot ->
            val initial = if (slot == 1) state.settings.criticalTime1 else state.settings.criticalTime2
            CriticalTimePickerDialog(
                title = "Critical Time $slot",
                initialTime = initial,
                onDismiss = { editingTimeSlot = null },
                onConfirm = { picked ->
                    if (slot == 1) {
                        viewModel.updateCriticalTime1(picked)
                    } else {
                        viewModel.updateCriticalTime2(picked)
                    }
                    editingTimeSlot = null
                }
            )
        }

        if (showSkipSheet) {
            SkipReasonBottomSheet(
                onDismiss = { showSkipSheet = false },
                onConfirmSkip = { reason ->
                    viewModel.markSkipped(state.today, reason)
                    showSkipSheet = false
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

        editingRecord?.let { (rec, isExisting) ->
            EditRecordDialog(
                record = rec,
                isExisting = isExisting,
                onDismiss = { editingRecord = null },
                onSave = { updated ->
                    viewModel.updateRecord(updated)
                    editingRecord = null
                },
                onDelete = { date ->
                    viewModel.undoRecord(date)
                    editingRecord = null
                }
            )
        }
    }
}
