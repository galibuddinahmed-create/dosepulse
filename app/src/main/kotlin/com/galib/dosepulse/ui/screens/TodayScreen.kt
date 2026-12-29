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
import androidx.compose.material.icons.rounded.NotificationsActive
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.galib.dosepulse.model.DoseStatus
import com.galib.dosepulse.model.ReminderKind
import com.galib.dosepulse.ui.DosePulseUiState
import com.galib.dosepulse.ui.components.OledCard
import com.galib.dosepulse.ui.components.StatusPill
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun TodayScreen(
    state: DosePulseUiState,
    hasNotificationPermission: Boolean,
    canScheduleExactAlarms: Boolean,
    onRequestNotificationPermission: () -> Unit,
    onOpenExactAlarmSettings: () -> Unit,
    onMarkTaken: () -> Unit,
    onOpenSkipSheet: () -> Unit,
    onSnooze: () -> Unit,
    onUndoToday: () -> Unit,
    onEditCriticalTime1: () -> Unit,
    onEditCriticalTime2: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateToHistory: () -> Unit,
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
                    .padding(horizontal = 4.dp, vertical = 4.dp),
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
                        text = state.today.format(dateHeaderFmt),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (state.stats.currentStreakDays > 0) {
                    StatusPill(
                        text = "${state.stats.currentStreakDays}d streak",
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // Permission callouts when needed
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
                                text = "Allow notifications so DosePulse can remind you at your 2 critical times.",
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
                                text = "Grant exact alarms for on-the-minute 24h reminders even in Doze mode.",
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
        }

        // Ashwagandha OFF-WEEK high-visibility alert banner right at the top when active!
        if (state.cycleStatus.enabled && state.cycleStatus.isOffWeek) {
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
                            icon = Icons.Rounded.WarningAmber
                        )
                        Text(
                            text = "Day ${state.cycleStatus.dayInPhase}/${state.cycleStatus.totalDaysInPhase}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Skip Ashwagandha today",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Take the rest of your stack, but pause Ashwagandha through ${state.cycleStatus.currentPhaseEndDate.format(shortDateFmt)} (${state.cycleStatus.daysRemainingInPhase} day${if (state.cycleStatus.daysRemainingInPhase == 1) "" else "s"} left after today).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.9f)
                    )
                    Spacer(Modifier.height(12.dp))
                    LinearProgressIndicator(
                        progress = { state.cycleStatus.progressFraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = MaterialTheme.colorScheme.secondary,
                        trackColor = MaterialTheme.colorScheme.background.copy(alpha = 0.65f),
                        strokeCap = StrokeCap.Round
                    )
                }
            }
        }

        // Hero 24h Dose Status Card
        item {
            val todayRecord = state.todayRecord
            val statusColor = when (todayRecord?.status) {
                DoseStatus.TAKEN -> MaterialTheme.colorScheme.primary
                DoseStatus.SKIPPED -> MaterialTheme.colorScheme.error
                null -> if (state.stats.isOver24HoursSinceLastTaken) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.tertiary
                }
            }
            val heroBg = when (todayRecord?.status) {
                DoseStatus.TAKEN -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                DoseStatus.SKIPPED -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
                null -> MaterialTheme.colorScheme.surfaceContainer
            }

            OledCard(
                containerColor = heroBg,
                borderColor = statusColor.copy(alpha = 0.45f)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val pillText = when (todayRecord?.status) {
                        DoseStatus.TAKEN -> "TAKEN TODAY"
                        DoseStatus.SKIPPED -> "SKIPPED TODAY"
                        null -> if (state.stats.isOver24HoursSinceLastTaken) "OVER 24H DUE" else "PENDING TODAY"
                    }
                    val pillIcon = when (todayRecord?.status) {
                        DoseStatus.TAKEN -> Icons.Rounded.CheckCircle
                        DoseStatus.SKIPPED -> Icons.Rounded.Block
                        null -> Icons.Rounded.NotificationsActive
                    }
                    StatusPill(
                        text = pillText,
                        containerColor = MaterialTheme.colorScheme.background.copy(alpha = 0.85f),
                        contentColor = statusColor,
                        icon = pillIcon
                    )

                    val elapsedText = state.stats.hoursSinceLastTaken?.let { hrs ->
                        String.format(Locale.US, "%.1fh ago", hrs)
                    } ?: "No doses yet"
                    Text(
                        text = elapsedText,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(Modifier.height(14.dp))

                Text(
                    text = state.settings.supplementStackLabel.ifBlank { "Daily Supplements" },
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Spacer(Modifier.height(6.dp))

                when (todayRecord?.status) {
                    DoseStatus.TAKEN -> {
                        val loggedTime = Instant.ofEpochMilli(todayRecord.loggedAtEpochMillis)
                            .atZone(ZoneId.systemDefault())
                            .format(timeFmt)
                        Text(
                            text = buildString {
                                append("Logged at $loggedTime.")
                                if (todayRecord.ashwagandhaSkipped) {
                                    append(" Ashwagandha skipped for this dose.")
                                }
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = onUndoToday,
                                modifier = Modifier.weight(1f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Undo")
                            }
                            FilledTonalButton(
                                onClick = onNavigateToHistory,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("View Record")
                            }
                        }
                    }

                    DoseStatus.SKIPPED -> {
                        val loggedTime = Instant.ofEpochMilli(todayRecord.loggedAtEpochMillis)
                            .atZone(ZoneId.systemDefault())
                            .format(timeFmt)
                        Text(
                            text = buildString {
                                append("Marked Skipped at $loggedTime — saved in your Record.")
                                if (todayRecord.note.isNotBlank()) {
                                    append("\nReason: ${todayRecord.note}")
                                }
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = onMarkTaken,
                                modifier = Modifier.weight(1.3f)
                            ) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Actually Took It")
                            }
                            OutlinedButton(
                                onClick = onUndoToday,
                                modifier = Modifier.weight(0.9f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Text("Undo")
                            }
                        }
                    }

                    null -> {
                        Text(
                            text = if (state.cycleStatus.isOffWeek) {
                                "Once-per-24h dose pending. Remember to skip Ashwagandha today."
                            } else if (state.cycleStatus.isFirstDayBackOn) {
                                "Ashwagandha is back ON today. Log your daily dose once taken."
                            } else {
                                "Once-per-24h dose pending. Constant reminders stay active until you mark Taken or Skip."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Spacer(Modifier.height(16.dp))

                        Button(
                            onClick = onMarkTaken,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (state.cycleStatus.isOffWeek) {
                                    "Mark Taken (No Ashwagandha)"
                                } else {
                                    "Mark Supplements Taken"
                                },
                                style = MaterialTheme.typography.titleSmall
                            )
                        }

                        Spacer(Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = onOpenSkipSheet,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(46.dp),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f)),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = MaterialTheme.colorScheme.error
                                )
                            ) {
                                Icon(Icons.Rounded.Block, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Skip Today")
                            }

                            FilledTonalButton(
                                onClick = onSnooze,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(46.dp),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Rounded.Bedtime, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Snooze ${state.settings.snoozeMinutes}m")
                            }
                        }
                    }
                }
            }
        }

        // Next Scheduled Reminder Card
        item {
            OledCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.tertiaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary,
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
                                "$dayWord at ${next.triggerAt.format(timeFmt)}"
                            }
                            Text(
                                text = mainLine,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    state.nextReminder?.let { next ->
                        val tag = when (next.kind) {
                            ReminderKind.CRITICAL_1 -> "Critical 1"
                            ReminderKind.CRITICAL_2 -> "Critical 2"
                            ReminderKind.CONSTANT_NAG -> "Nag"
                            ReminderKind.SNOOZE -> "Snooze"
                        }
                        StatusPill(
                            text = tag,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.tertiary
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))
                Text(
                    text = if (state.settings.remindersEnabled && state.settings.constantNagEnabled) {
                        "Constant reminders active: follows up every ${state.settings.nagIntervalMinutes} min after Critical Time 1 until marked Taken or Skipped."
                    } else if (state.settings.remindersEnabled) {
                        "Fires at your 2 critical times daily (constant follow-up nags are off)."
                    } else {
                        "Enable reminders in Settings to receive daily notifications."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // 2 Critical Times Interactive Section
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "2 Critical Daily Times",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Tap to adjust",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OledCard(
                        modifier = Modifier.weight(1f),
                        onClick = onEditCriticalTime1
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "TIME 1",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Edit Critical Time 1",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = state.settings.criticalTime1.format12Hour(),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "Primary window",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    OledCard(
                        modifier = Modifier.weight(1f),
                        onClick = onEditCriticalTime2
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "TIME 2",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Edit Critical Time 2",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = state.settings.criticalTime2.format12Hour(),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "Backup window",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Ashwagandha ON-phase tracker card (when enabled and not currently off-week)
        if (state.cycleStatus.enabled && !state.cycleStatus.isOffWeek) {
            item {
                OledCard(onClick = onNavigateToSettings) {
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
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Ashwagandha Cycle",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        StatusPill(
                            text = "ON • Day ${state.cycleStatus.dayInPhase}/${state.cycleStatus.totalDaysInPhase}",
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.primary
                        )
                    }

                    Spacer(Modifier.height(10.dp))

                    LinearProgressIndicator(
                        progress = { state.cycleStatus.progressFraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        strokeCap = StrokeCap.Round
                    )

                    Spacer(Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Next skip week: ${state.cycleStatus.nextOffWeekStart.format(shortDateFmt)} – ${state.cycleStatus.nextOffWeekEnd.format(shortDateFmt)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Schedule: ${state.cycleStatus.onWeeks}w ON → ${state.cycleStatus.offWeeks}w OFF",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(onClick = onNavigateToSettings) {
                            Text("Configure")
                        }
                    }
                }
            }
        }
    }
}
