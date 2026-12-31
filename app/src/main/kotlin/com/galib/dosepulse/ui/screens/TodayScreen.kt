package com.galib.dosepulse.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AccessAlarm
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.galib.dosepulse.model.AnchorType
import com.galib.dosepulse.model.DoseRecord
import com.galib.dosepulse.model.DoseStatus
import com.galib.dosepulse.model.DriftLevel
import com.galib.dosepulse.model.ReminderKind
import com.galib.dosepulse.ui.DosePulseUiState
import com.galib.dosepulse.ui.components.OledCard
import com.galib.dosepulse.ui.components.StatusPill
import com.galib.dosepulse.ui.components.accentColor
import com.galib.dosepulse.ui.components.accentContainerColor
import com.galib.dosepulse.ui.components.icon
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun TodayScreen(
    state: DosePulseUiState,
    hasNotificationPermission: Boolean,
    canScheduleExactAlarms: Boolean,
    canUseFullScreenIntent: Boolean,
    onRequestNotificationPermission: () -> Unit,
    onOpenExactAlarmSettings: () -> Unit,
    onOpenFullScreenAlarmSettings: () -> Unit,
    onMarkDone: (AnchorType) -> Unit,
    onOpenSkipSheet: (AnchorType) -> Unit,
    onSnooze: (AnchorType) -> Unit,
    onUndoToday: (AnchorType) -> Unit,
    onEditAnchorTime: (AnchorType, Int) -> Unit,
    onNavigateToSettings: () -> Unit,
    contentPadding: PaddingValues
) {
    val dateHeaderFmt = remember { DateTimeFormatter.ofPattern("EEEE, MMM d", Locale.getDefault()) }
    val timeFmt = remember { DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault()) }
    val shortDateFmt = remember { DateTimeFormatter.ofPattern("MMM d", Locale.getDefault()) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 12.dp,
            bottom = contentPadding.calculateBottomPadding() + 24.dp
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "DosePulse",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "${state.today.format(dateHeaderFmt)} • Daily Anchors",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                val dailyDone = state.driftStatus.dailyCompletedCount
                val dailyTotal = state.driftStatus.dailyTotalCount
                val allDailyDone = dailyTotal > 0 && dailyDone == dailyTotal
                StatusPill(
                    text = "$dailyDone/$dailyTotal daily",
                    containerColor = if (allDailyDone) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = if (allDailyDone) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                )
            }
        }

        // Permission banners
        if (!hasNotificationPermission) {
            item {
                OledCard(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.5f)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsOff,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Notifications are off",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Text(
                                text = "Allow notifications so DosePulse can persistently nudge you through avoidance.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.85f)
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = onRequestNotificationPermission,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Allow Notifications")
                    }
                }
            }
        } else if (!canScheduleExactAlarms) {
            item {
                OledCard(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    borderColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AccessAlarm,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Enable Exact Alarms",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                text = "Grant exact alarms for on-the-minute anchor reminders even in Doze mode.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    FilledTonalButton(
                        onClick = onOpenExactAlarmSettings,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Open Alarm Permission")
                    }
                }
            }
        } else if (state.settings.intenseAlarmAfterWindow2 && !canUseFullScreenIntent) {
            item {
                OledCard(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    borderColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AccessAlarm,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Allow Full-Screen Alarms",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                text = "Required on Android 14+ so Window-2 intense alarms automatically open the app over your lock screen.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    FilledTonalButton(
                        onClick = onOpenFullScreenAlarmSettings,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Enable Full-Screen Alarms")
                    }
                }
            }
        }

        // Depression & Anxiety Drift Radar Card
        item {
            val drift = state.driftStatus
            val (accent, bg, icon) = when (drift.level) {
                DriftLevel.STEADY -> Triple(
                    MaterialTheme.colorScheme.primary,
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                    Icons.Rounded.HealthAndSafety
                )
                DriftLevel.EARLY_DRIFT -> Triple(
                    MaterialTheme.colorScheme.secondary,
                    MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                    Icons.Rounded.WarningAmber
                )
                DriftLevel.SLIP_ALERT -> Triple(
                    MaterialTheme.colorScheme.error,
                    MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                    Icons.Rounded.WarningAmber
                )
            }

            OledCard(
                containerColor = bg,
                borderColor = accent.copy(alpha = 0.55f)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusPill(
                        text = when (drift.level) {
                            DriftLevel.STEADY -> "STEADY"
                            DriftLevel.EARLY_DRIFT -> "EARLY DRIFT"
                            DriftLevel.SLIP_ALERT -> "SLIP WARNING"
                        },
                        containerColor = MaterialTheme.colorScheme.background.copy(alpha = 0.85f),
                        contentColor = accent,
                        icon = icon
                    )
                    if (drift.signals.isNotEmpty()) {
                        Text(
                            text = "${drift.signals.size} signal${if (drift.signals.size == 1) "" else "s"}",
                            style = MaterialTheme.typography.labelMedium,
                            color = accent
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))
                Text(
                    text = drift.headline,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = drift.guidance,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (drift.signals.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        drift.signals.forEach { signal ->
                            Text(
                                text = "• $signal",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                if (drift.level != DriftLevel.STEADY && drift.suggestedNextAnchor != null) {
                    Spacer(Modifier.height(12.dp))
                    val target = drift.suggestedNextAnchor
                    Button(
                        onClick = { onMarkDone(target) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accent,
                            contentColor = MaterialTheme.colorScheme.background
                        ),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(target.icon(), contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Quick Win: ${target.doneLabel}")
                    }
                }
            }
        }

        // Ashwagandha OFF-WEEK high-visibility alert banner when active
        if (state.settings.supplementsEnabled && state.cycleStatus.enabled && state.cycleStatus.isOffWeek) {
            item {
                OledCard(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    borderColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.7f),
                    onClick = onNavigateToSettings
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusPill(
                            text = "ASHWAGANDHA OFF-WEEK",
                            containerColor = MaterialTheme.colorScheme.background,
                            contentColor = MaterialTheme.colorScheme.secondary,
                            icon = Icons.Rounded.Spa
                        )
                        Text(
                            text = "Day ${state.cycleStatus.dayInPhase}/${state.cycleStatus.totalDaysInPhase}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Skip Ashwagandha today (through ${state.cycleStatus.currentPhaseEndDate.format(shortDateFmt)})",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { state.cycleStatus.progressFraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = MaterialTheme.colorScheme.secondary,
                        trackColor = MaterialTheme.colorScheme.background.copy(alpha = 0.65f),
                        strokeCap = StrokeCap.Round
                    )
                }
            }
        }

        // Daily Anchors Section Header
        item {
            Text(
                text = "Daily Anchors",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }

        // Anchor 1: Daily Supplements
        if (state.settings.supplementsEnabled) {
            item {
                val stats = state.statsByAnchor[AnchorType.SUPPLEMENTS]
                val subtitle = buildString {
                    append(state.settings.supplementStackLabel.ifBlank { "Once every 24 hours" })
                    if (state.cycleStatus.enabled && !state.cycleStatus.isOffWeek) {
                        append(" • Ashwa ON ${state.cycleStatus.dayInPhase}/${state.cycleStatus.totalDaysInPhase} (off ${state.cycleStatus.nextOffWeekStart.format(shortDateFmt)})")
                    }
                }
                val doneButtonText = if (state.cycleStatus.isOffWeek) {
                    "Mark Taken (No Ashwa)"
                } else {
                    "Mark Taken"
                }
                DailyAnchorCard(
                    anchor = AnchorType.SUPPLEMENTS,
                    subtitle = subtitle,
                    doneButtonText = doneButtonText,
                    todayRecord = state.todayRecordsByAnchor[AnchorType.SUPPLEMENTS],
                    streakDays = stats?.currentStreakDays ?: 0,
                    hoursSinceLast = stats?.hoursSinceLastTaken,
                    schedule = state.settings.scheduleFor(AnchorType.SUPPLEMENTS),
                    snoozeMinutes = state.settings.snoozeMinutes,
                    timeFmt = timeFmt,
                    onMarkDone = { onMarkDone(AnchorType.SUPPLEMENTS) },
                    onSkip = { onOpenSkipSheet(AnchorType.SUPPLEMENTS) },
                    onSnooze = { onSnooze(AnchorType.SUPPLEMENTS) },
                    onUndo = { onUndoToday(AnchorType.SUPPLEMENTS) },
                    onEditTime1 = { onEditAnchorTime(AnchorType.SUPPLEMENTS, 1) },
                    onEditTime2 = { onEditAnchorTime(AnchorType.SUPPLEMENTS, 2) }
                )
            }
        }

        // Anchor 2: Allergy Nasal Spray
        if (state.settings.nasalSprayEnabled) {
            item {
                val stats = state.statsByAnchor[AnchorType.NASAL_SPRAY]
                DailyAnchorCard(
                    anchor = AnchorType.NASAL_SPRAY,
                    subtitle = "Daily allergy nasal spray — takes 10 seconds to prevent sinus fog and poor sleep.",
                    doneButtonText = "Sprayed",
                    todayRecord = state.todayRecordsByAnchor[AnchorType.NASAL_SPRAY],
                    streakDays = stats?.currentStreakDays ?: 0,
                    hoursSinceLast = stats?.hoursSinceLastTaken,
                    schedule = state.settings.scheduleFor(AnchorType.NASAL_SPRAY),
                    snoozeMinutes = state.settings.snoozeMinutes,
                    timeFmt = timeFmt,
                    onMarkDone = { onMarkDone(AnchorType.NASAL_SPRAY) },
                    onSkip = { onOpenSkipSheet(AnchorType.NASAL_SPRAY) },
                    onSnooze = { onSnooze(AnchorType.NASAL_SPRAY) },
                    onUndo = { onUndoToday(AnchorType.NASAL_SPRAY) },
                    onEditTime1 = { onEditAnchorTime(AnchorType.NASAL_SPRAY, 1) },
                    onEditTime2 = { onEditAnchorTime(AnchorType.NASAL_SPRAY, 2) }
                )
            }
        }

        // Anchor 3: Daily Shower
        if (state.settings.showerEnabled) {
            item {
                val stats = state.statsByAnchor[AnchorType.SHOWER]
                DailyAnchorCard(
                    anchor = AnchorType.SHOWER,
                    subtitle = "Even a quick 3-minute warm shower breaks inertia and clears mental fog.",
                    doneButtonText = "Showered",
                    todayRecord = state.todayRecordsByAnchor[AnchorType.SHOWER],
                    streakDays = stats?.currentStreakDays ?: 0,
                    hoursSinceLast = stats?.hoursSinceLastTaken,
                    schedule = state.settings.scheduleFor(AnchorType.SHOWER),
                    snoozeMinutes = state.settings.snoozeMinutes,
                    timeFmt = timeFmt,
                    onMarkDone = { onMarkDone(AnchorType.SHOWER) },
                    onSkip = { onOpenSkipSheet(AnchorType.SHOWER) },
                    onSnooze = { onSnooze(AnchorType.SHOWER) },
                    onUndo = { onUndoToday(AnchorType.SHOWER) },
                    onEditTime1 = { onEditAnchorTime(AnchorType.SHOWER, 1) },
                    onEditTime2 = { onEditAnchorTime(AnchorType.SHOWER, 2) }
                )
            }
        }

        // Anchor 4: Daily Cooking
        if (state.settings.cookingEnabled) {
            item {
                val stats = state.statsByAnchor[AnchorType.COOKING]
                DailyAnchorCard(
                    anchor = AnchorType.COOKING,
                    subtitle = "Cook something simple at home today — eggs, stir-fry, pasta, anything real.",
                    doneButtonText = "Cooked",
                    todayRecord = state.todayRecordsByAnchor[AnchorType.COOKING],
                    streakDays = stats?.currentStreakDays ?: 0,
                    hoursSinceLast = stats?.hoursSinceLastTaken,
                    schedule = state.settings.scheduleFor(AnchorType.COOKING),
                    snoozeMinutes = state.settings.snoozeMinutes,
                    timeFmt = timeFmt,
                    onMarkDone = { onMarkDone(AnchorType.COOKING) },
                    onSkip = { onOpenSkipSheet(AnchorType.COOKING) },
                    onSnooze = { onSnooze(AnchorType.COOKING) },
                    onUndo = { onUndoToday(AnchorType.COOKING) },
                    onEditTime1 = { onEditAnchorTime(AnchorType.COOKING, 1) },
                    onEditTime2 = { onEditAnchorTime(AnchorType.COOKING, 2) }
                )
            }
        }

        // Anchor 5: Healthy Home-Cooked Meal
        if (state.settings.mealEnabled) {
            item {
                val stats = state.statsByAnchor[AnchorType.HOME_MEAL]
                DailyAnchorCard(
                    anchor = AnchorType.HOME_MEAL,
                    subtitle = "At least one real, nourishing home-cooked meal today — simple counts.",
                    doneButtonText = "Ate Home-Cooked",
                    todayRecord = state.todayRecordsByAnchor[AnchorType.HOME_MEAL],
                    streakDays = stats?.currentStreakDays ?: 0,
                    hoursSinceLast = stats?.hoursSinceLastTaken,
                    schedule = state.settings.scheduleFor(AnchorType.HOME_MEAL),
                    snoozeMinutes = state.settings.snoozeMinutes,
                    timeFmt = timeFmt,
                    onMarkDone = { onMarkDone(AnchorType.HOME_MEAL) },
                    onSkip = { onOpenSkipSheet(AnchorType.HOME_MEAL) },
                    onSnooze = { onSnooze(AnchorType.HOME_MEAL) },
                    onUndo = { onUndoToday(AnchorType.HOME_MEAL) },
                    onEditTime1 = { onEditAnchorTime(AnchorType.HOME_MEAL, 1) },
                    onEditTime2 = { onEditAnchorTime(AnchorType.HOME_MEAL, 2) }
                )
            }
        }

        // Weekly Anchor Section Header + Bedsheet Card
        if (state.settings.bedsheetEnabled) {
            item {
                Text(
                    text = "Weekly Environment Anchor",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }

            item {
                BedsheetAnchorCard(
                    state = state,
                    shortDateFmt = shortDateFmt,
                    timeFmt = timeFmt,
                    onMarkChanged = { onMarkDone(AnchorType.BEDSHEET) },
                    onSkipToday = { onOpenSkipSheet(AnchorType.BEDSHEET) },
                    onSnooze = { onSnooze(AnchorType.BEDSHEET) },
                    onUndoToday = { onUndoToday(AnchorType.BEDSHEET) },
                    onEditTime1 = { onEditAnchorTime(AnchorType.BEDSHEET, 1) },
                    onEditTime2 = { onEditAnchorTime(AnchorType.BEDSHEET, 2) }
                )
            }
        }

        // Next Scheduled Reminder across all 4 anchors
        item {
            OledCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = state.nextReminder?.anchorType?.accentColor()
                                    ?: MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Next Reminder",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            val next = state.nextReminder
                            val mainLine = if (!state.settings.remindersEnabled || next == null) {
                                "Reminders paused"
                            } else {
                                val dayWord = when (next.forDate) {
                                    state.today -> "Today"
                                    state.today.plusDays(1) -> "Tomorrow"
                                    else -> next.forDate.format(shortDateFmt)
                                }
                                "${next.anchorType.shortTitle} • $dayWord ${next.triggerAt.format(timeFmt)}"
                            }
                            Text(
                                text = mainLine,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    state.nextReminder?.let { next ->
                        val isIntense = state.settings.intenseAlarmAfterWindow2 && next.kind.isIntenseTrigger
                        val tag = when (next.kind) {
                            ReminderKind.CRITICAL_1 -> "Window 1"
                            ReminderKind.CRITICAL_2 -> if (isIntense) "W2 Alarm" else "Window 2"
                            ReminderKind.CONSTANT_NAG -> "Nag"
                            ReminderKind.INTENSE_NAG -> "Alarm Nag"
                            ReminderKind.SNOOZE -> "Snooze"
                        }
                        StatusPill(
                            text = tag,
                            containerColor = if (isIntense) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = if (isIntense) MaterialTheme.colorScheme.error else next.anchorType.accentColor()
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (state.settings.remindersEnabled && state.settings.intenseAlarmAfterWindow2) {
                            "Daytime nag every ${state.settings.nagIntervalMinutes}m; intense ringing alarm every ${state.settings.intenseNagIntervalMinutes}m after Window 2."
                        } else if (state.settings.remindersEnabled && state.settings.constantNagEnabled) {
                            "Constant nag every ${state.settings.nagIntervalMinutes}m per pending anchor."
                        } else if (state.settings.remindersEnabled) {
                            "Fires at each anchor's 2 windows (constant nag off)."
                        } else {
                            "Turn on reminders in Settings."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onNavigateToSettings) {
                        Text("Settings")
                    }
                }
            }
        }
    }
}

@Composable
private fun DailyAnchorCard(
    anchor: AnchorType,
    subtitle: String,
    doneButtonText: String,
    todayRecord: DoseRecord?,
    streakDays: Int,
    hoursSinceLast: Double?,
    schedule: com.galib.dosepulse.model.AnchorScheduleConfig,
    snoozeMinutes: Int,
    timeFmt: DateTimeFormatter,
    onMarkDone: () -> Unit,
    onSkip: () -> Unit,
    onSnooze: () -> Unit,
    onUndo: () -> Unit,
    onEditTime1: () -> Unit,
    onEditTime2: () -> Unit
) {
    val accent = anchor.accentColor()
    val isDone = todayRecord?.status == DoseStatus.TAKEN
    val isSkipped = todayRecord?.status == DoseStatus.SKIPPED
    val isOver24h = !isDone && !isSkipped && hoursSinceLast != null && hoursSinceLast >= 24.0

    val cardBg = when {
        isDone -> anchor.accentContainerColor().copy(alpha = 0.45f)
        isSkipped -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
        else -> MaterialTheme.colorScheme.surfaceContainer
    }
    val borderColor = when {
        isDone -> accent.copy(alpha = 0.5f)
        isSkipped -> MaterialTheme.colorScheme.error.copy(alpha = 0.5f)
        isOver24h -> MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
        else -> MaterialTheme.colorScheme.outlineVariant
    }

    OledCard(containerColor = cardBg, borderColor = borderColor) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(anchor.accentContainerColor()),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = anchor.icon(),
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column {
                    Text(
                        text = anchor.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    val metaText = buildString {
                        if (streakDays > 0) append("${streakDays}d streak")
                        if (hoursSinceLast != null) {
                            if (isNotEmpty()) append(" • ")
                            append(String.format(Locale.US, "%.0fh ago", hoursSinceLast))
                        }
                        if (isEmpty()) append("Daily anchor")
                    }
                    Text(
                        text = metaText,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isOver24h) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            val (pillText, pillColor, pillIcon) = when {
                isDone -> Triple(anchor.doneLabel.uppercase(Locale.getDefault()), accent, Icons.Rounded.CheckCircle)
                isSkipped -> Triple("SKIPPED", MaterialTheme.colorScheme.error, Icons.Rounded.Block)
                isOver24h -> Triple(">24H DUE", MaterialTheme.colorScheme.error, Icons.Rounded.WarningAmber)
                else -> Triple("PENDING", accent, null)
            }
            StatusPill(
                text = pillText,
                containerColor = MaterialTheme.colorScheme.background.copy(alpha = 0.85f),
                contentColor = pillColor,
                icon = pillIcon
            )
        }

        Spacer(Modifier.height(8.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        // Compact tappable 2 reminder windows row
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CompactTimeChip(
                label = "W1",
                timeText = schedule.time1.format12Hour(),
                accent = accent,
                onClick = onEditTime1,
                modifier = Modifier.weight(1f)
            )
            CompactTimeChip(
                label = "W2",
                timeText = schedule.time2.format12Hour(),
                accent = accent,
                onClick = onEditTime2,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(Modifier.height(12.dp))

        when {
            isDone -> {
                val loggedTime = Instant.ofEpochMilli(todayRecord.loggedAtEpochMillis)
                    .atZone(ZoneId.systemDefault())
                    .format(timeFmt)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = buildString {
                            append("Logged at $loggedTime")
                            if (todayRecord.ashwagandhaSkipped && anchor == AnchorType.SUPPLEMENTS) {
                                append(" • Ashwa skipped")
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onUndo) {
                        Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Undo")
                    }
                }
            }

            isSkipped -> {
                val loggedTime = Instant.ofEpochMilli(todayRecord.loggedAtEpochMillis)
                    .atZone(ZoneId.systemDefault())
                    .format(timeFmt)
                Text(
                    text = buildString {
                        append("Skipped at $loggedTime")
                        if (todayRecord.note.isNotBlank()) append(" — ${todayRecord.note}")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onMarkDone,
                        modifier = Modifier.weight(1.3f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accent,
                            contentColor = MaterialTheme.colorScheme.background
                        )
                    ) {
                        Text("Did It After All")
                    }
                    OutlinedButton(
                        onClick = onUndo,
                        modifier = Modifier.weight(0.8f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Text("Undo")
                    }
                }
            }

            else -> {
                Button(
                    onClick = onMarkDone,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent,
                        contentColor = MaterialTheme.colorScheme.background
                    )
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(doneButtonText, fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onSkip,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        )
                    ) {
                        Icon(Icons.Rounded.Block, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Skip")
                    }
                    FilledTonalButton(
                        onClick = onSnooze,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.Bedtime, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Snooze ${snoozeMinutes}m")
                    }
                }
            }
        }
    }
}

@Composable
private fun BedsheetAnchorCard(
    state: DosePulseUiState,
    shortDateFmt: DateTimeFormatter,
    timeFmt: DateTimeFormatter,
    onMarkChanged: () -> Unit,
    onSkipToday: () -> Unit,
    onSnooze: () -> Unit,
    onUndoToday: () -> Unit,
    onEditTime1: () -> Unit,
    onEditTime2: () -> Unit
) {
    val bs = state.bedsheetStatus
    val todayRec = state.todayRecordsByAnchor[AnchorType.BEDSHEET]
    val accent = AnchorType.BEDSHEET.accentColor()
    val schedule = state.settings.scheduleFor(AnchorType.BEDSHEET)

    val statusColor = when {
        todayRec?.status == DoseStatus.TAKEN -> accent
        bs.isOverdue -> MaterialTheme.colorScheme.error
        bs.isDueToday -> MaterialTheme.colorScheme.secondary
        else -> accent
    }
    val cardBg = when {
        todayRec?.status == DoseStatus.TAKEN -> AnchorType.BEDSHEET.accentContainerColor().copy(alpha = 0.45f)
        bs.isOverdue && !bs.skippedToday -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f)
        bs.isDueToday && !bs.skippedToday -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
        else -> MaterialTheme.colorScheme.surfaceContainer
    }

    OledCard(
        containerColor = cardBg,
        borderColor = statusColor.copy(alpha = if (bs.needsActionToday || todayRec != null) 0.55f else 0.25f)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(AnchorType.BEDSHEET.accentContainerColor()),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = AnchorType.BEDSHEET.icon(),
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column {
                    Text(
                        text = "Change Bedsheet",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    val sub = when {
                        bs.lastChangedDate != null -> "Last changed ${bs.lastChangedDate.format(shortDateFmt)} • every ${bs.intervalDays}d"
                        else -> "Weekly reset • target ${state.settings.bedsheetDayOfWeek.name.lowercase().replaceFirstChar { it.uppercase() }}"
                    }
                    Text(
                        text = sub,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            val badgeText = when {
                todayRec?.status == DoseStatus.TAKEN -> "FRESH TODAY"
                bs.skippedToday -> "SKIPPED TODAY"
                bs.isOverdue -> "OVERDUE ${bs.daysOverdue}D"
                bs.isDueToday -> "DUE TODAY"
                else -> "IN ${bs.daysUntilDue}D"
            }
            StatusPill(
                text = badgeText,
                containerColor = MaterialTheme.colorScheme.background.copy(alpha = 0.85f),
                contentColor = if (bs.skippedToday) MaterialTheme.colorScheme.error else statusColor
            )
        }

        Spacer(Modifier.height(10.dp))

        if (bs.lastChangedDate != null) {
            LinearProgressIndicator(
                progress = { bs.freshnessFraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(999.dp)),
                color = statusColor,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                strokeCap = StrokeCap.Round
            )
            Spacer(Modifier.height(8.dp))
        }

        Text(
            text = when {
                todayRec?.status == DoseStatus.TAKEN ->
                    "Fresh sheets! Next change due ${bs.nextDueDate.format(shortDateFmt)}."
                bs.skippedToday ->
                    "Skipped today (saved in Record). Will gently remind you again tomorrow."
                bs.isOverdue ->
                    "Overdue by ${bs.daysOverdue} day${if (bs.daysOverdue == 1) "" else "s"} — fresh sheets make your bedroom feel like a reset."
                bs.isDueToday ->
                    "Scheduled weekly sheet change is due today. Nagging stays active until done or skipped."
                else ->
                    "Fresh sheets. Next reminder on ${bs.nextDueDate.format(shortDateFmt)} at ${schedule.time1.format12Hour()}."
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CompactTimeChip(
                label = "W1",
                timeText = schedule.time1.format12Hour(),
                accent = accent,
                onClick = onEditTime1,
                modifier = Modifier.weight(1f)
            )
            CompactTimeChip(
                label = "W2",
                timeText = schedule.time2.format12Hour(),
                accent = accent,
                onClick = onEditTime2,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(Modifier.height(12.dp))

        when {
            todayRec?.status == DoseStatus.TAKEN -> {
                val loggedTime = Instant.ofEpochMilli(todayRec.loggedAtEpochMillis)
                    .atZone(ZoneId.systemDefault())
                    .format(timeFmt)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Changed at $loggedTime",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TextButton(onClick = onUndoToday) {
                        Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Undo")
                    }
                }
            }

            bs.needsActionToday -> {
                Button(
                    onClick = onMarkChanged,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent,
                        contentColor = MaterialTheme.colorScheme.background
                    )
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Sheets Changed", fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onSkipToday,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) {
                        Icon(Icons.Rounded.Block, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Skip Today")
                    }
                    FilledTonalButton(
                        onClick = onSnooze,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.Bedtime, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Snooze ${state.settings.snoozeMinutes}m")
                    }
                }
            }

            bs.skippedToday -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onMarkChanged,
                        modifier = Modifier.weight(1.3f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accent,
                            contentColor = MaterialTheme.colorScheme.background
                        )
                    ) {
                        Text("Changed After All")
                    }
                    OutlinedButton(
                        onClick = onUndoToday,
                        modifier = Modifier.weight(0.8f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Text("Undo")
                    }
                }
            }

            else -> {
                FilledTonalButton(
                    onClick = onMarkChanged,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Log Early Bedsheet Change")
                }
            }
        }
    }
}

@Composable
private fun CompactTimeChip(
    label: String,
    timeText: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = accent
                )
                Text(
                    text = timeText,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Icon(
                imageVector = Icons.Rounded.Edit,
                contentDescription = "Edit reminder time",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(13.dp)
            )
        }
    }
}
