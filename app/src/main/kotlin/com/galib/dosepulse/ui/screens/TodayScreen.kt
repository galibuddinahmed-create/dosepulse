package com.galib.dosepulse.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.galib.dosepulse.model.AnchorType
import com.galib.dosepulse.model.BedsheetStatus
import com.galib.dosepulse.model.DoseRecord
import com.galib.dosepulse.model.DoseStatus
import com.galib.dosepulse.model.DriftLevel
import com.galib.dosepulse.model.ReminderKind
import com.galib.dosepulse.ui.DosePulseUiState
import com.galib.dosepulse.ui.components.OledCard
import com.galib.dosepulse.ui.components.StatusPill
import com.galib.dosepulse.ui.components.accentColor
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
    val dateHeaderFmt = remember { DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault()) }
    val timeFmt = remember { DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault()) }
    val shortDateFmt = remember { DateTimeFormatter.ofPattern("MMM d", Locale.getDefault()) }

    var expandedAnchor by remember { mutableStateOf<AnchorType?>(null) }

    val enabledDaily = remember(state.settings) {
        AnchorType.dailyAnchors.filter { state.settings.scheduleFor(it).enabled }
    }
    val enabledPeriodic = remember(state.settings) {
        AnchorType.periodicAnchors.filter { state.settings.scheduleFor(it).enabled }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(
            start = 14.dp,
            end = 14.dp,
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 16.dp
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Minimalist 1-row header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "DosePulse",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = state.today.format(dateHeaderFmt),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 2.dp)
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val dailyDone = state.driftStatus.dailyCompletedCount
                    val dailyTotal = state.driftStatus.dailyTotalCount
                    val allDone = dailyTotal > 0 && dailyDone == dailyTotal
                    StatusPill(
                        text = "$dailyDone/$dailyTotal",
                        containerColor = if (allDone) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = if (allDone) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    val driftDotColor = when (state.driftStatus.level) {
                        DriftLevel.STEADY -> MaterialTheme.colorScheme.primary
                        DriftLevel.EARLY_DRIFT -> MaterialTheme.colorScheme.secondary
                        DriftLevel.SLIP_ALERT -> MaterialTheme.colorScheme.error
                    }
                    val driftLabel = when (state.driftStatus.level) {
                        DriftLevel.STEADY -> "Steady"
                        DriftLevel.EARLY_DRIFT -> "Drift"
                        DriftLevel.SLIP_ALERT -> "Slip"
                    }
                    StatusPill(
                        text = driftLabel,
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        contentColor = driftDotColor
                    )
                }
            }
        }

        // Compact permission callout (only when missing)
        if (!hasNotificationPermission) {
            item {
                CompactBanner(
                    icon = Icons.Rounded.NotificationsOff,
                    accent = MaterialTheme.colorScheme.error,
                    text = "Notifications off — reminders won't fire",
                    actionLabel = "Allow",
                    onAction = onRequestNotificationPermission
                )
            }
        } else if (!canScheduleExactAlarms) {
            item {
                CompactBanner(
                    icon = Icons.Rounded.AccessAlarm,
                    accent = MaterialTheme.colorScheme.secondary,
                    text = "Enable Exact Alarms for on-time reminders",
                    actionLabel = "Enable",
                    onAction = onOpenExactAlarmSettings
                )
            }
        } else if (state.settings.intenseAlarmAfterWindow2 && !canUseFullScreenIntent) {
            item {
                CompactBanner(
                    icon = Icons.Rounded.AccessAlarm,
                    accent = MaterialTheme.colorScheme.secondary,
                    text = "Allow Full-Screen Alarms for Window-2 wakeups",
                    actionLabel = "Allow",
                    onAction = onOpenFullScreenAlarmSettings
                )
            }
        }

        // Compact Drift Alert strip (only shown when Early Drift or Slip Warning is active!)
        if (state.driftStatus.level != DriftLevel.STEADY) {
            item {
                val drift = state.driftStatus
                val accent = if (drift.level == DriftLevel.SLIP_ALERT) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.secondary
                }
                val bg = if (drift.level == DriftLevel.SLIP_ALERT) {
                    MaterialTheme.colorScheme.errorContainer
                } else {
                    MaterialTheme.colorScheme.secondaryContainer
                }

                OledCard(
                    containerColor = bg,
                    borderColor = accent.copy(alpha = 0.35f),
                    contentPadding = 12.dp,
                    cornerRadius = 14.dp
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(16.dp)
                            )
                            Column {
                                Text(
                                    text = drift.headline,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = drift.signals.take(2).joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        drift.suggestedNextAnchor?.let { nextWin ->
                            Surface(
                                onClick = { onMarkDone(nextWin) },
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.background,
                                border = BorderStroke(1.dp, accent.copy(alpha = 0.45f))
                            ) {
                                Text(
                                    text = nextWin.doneLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accent,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Compact 1-line Ashwagandha OFF-WEEK strip (only shown during off-week)
        if (state.settings.supplementsEnabled && state.cycleStatus.enabled && state.cycleStatus.isOffWeek) {
            item {
                CompactBanner(
                    icon = Icons.Rounded.Spa,
                    accent = MaterialTheme.colorScheme.secondary,
                    text = "Skip Ashwagandha today · Off-week Day ${state.cycleStatus.dayInPhase}/${state.cycleStatus.totalDaysInPhase} (thru ${state.cycleStatus.currentPhaseEndDate.format(shortDateFmt)})",
                    actionLabel = "Cycle",
                    onAction = onNavigateToSettings
                )
            }
        }

        // Unified Compact Daily Anchors Checklist Card
        if (enabledDaily.isNotEmpty()) {
            item {
                Text(
                    text = "DAILY",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 6.dp)
                )
                Spacer(Modifier.height(4.dp))
                OledCard(contentPadding = 0.dp, cornerRadius = 16.dp) {
                    enabledDaily.forEachIndexed { idx, anchor ->
                        val rec = state.todayRecordsByAnchor[anchor]
                        val stats = state.statsByAnchor[anchor]
                        val schedule = state.settings.scheduleFor(anchor)
                        val extraMeta = if (anchor == AnchorType.SUPPLEMENTS && state.cycleStatus.enabled) {
                            if (state.cycleStatus.isOffWeek) "No Ashwa"
                            else "Ashwa ${state.cycleStatus.dayInPhase}/${state.cycleStatus.totalDaysInPhase}"
                        } else {
                            null
                        }

                        CompactDailyRow(
                            anchor = anchor,
                            record = rec,
                            streakDays = stats?.currentStreakDays ?: 0,
                            hoursSinceLast = stats?.hoursSinceLastTaken,
                            schedule = schedule,
                            extraMeta = extraMeta,
                            snoozeMinutes = state.settings.snoozeMinutes,
                            timeFmt = timeFmt,
                            expanded = expandedAnchor == anchor,
                            onToggleExpand = {
                                expandedAnchor = if (expandedAnchor == anchor) null else anchor
                            },
                            onMarkDone = { onMarkDone(anchor) },
                            onSkip = { onOpenSkipSheet(anchor) },
                            onSnooze = { onSnooze(anchor) },
                            onUndo = { onUndoToday(anchor) },
                            onEditTime1 = { onEditAnchorTime(anchor, 1) },
                            onEditTime2 = { onEditAnchorTime(anchor, 2) }
                        )

                        if (idx < enabledDaily.lastIndex) {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant,
                                thickness = 0.75.dp,
                                modifier = Modifier.padding(horizontal = 14.dp)
                            )
                        }
                    }
                }
            }
        }

        // Unified Compact Periodic / Scheduled Anchors Card (Dandruff Shampoo every 4d + Bedsheet every 7d)
        if (enabledPeriodic.isNotEmpty()) {
            item {
                Text(
                    text = "SCHEDULED CYCLES",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 6.dp)
                )
                Spacer(Modifier.height(4.dp))
                OledCard(contentPadding = 0.dp, cornerRadius = 16.dp) {
                    enabledPeriodic.forEachIndexed { idx, anchor ->
                        val status = if (anchor == AnchorType.DANDRUFF_SHAMPOO) {
                            state.shampooStatus
                        } else {
                            state.bedsheetStatus
                        }
                        val todayRec = state.todayRecordsByAnchor[anchor]
                        val schedule = state.settings.scheduleFor(anchor)

                        CompactPeriodicRow(
                            anchor = anchor,
                            status = status,
                            todayRecord = todayRec,
                            schedule = schedule,
                            snoozeMinutes = state.settings.snoozeMinutes,
                            shortDateFmt = shortDateFmt,
                            timeFmt = timeFmt,
                            expanded = expandedAnchor == anchor,
                            onToggleExpand = {
                                expandedAnchor = if (expandedAnchor == anchor) null else anchor
                            },
                            onMarkDone = { onMarkDone(anchor) },
                            onSkip = { onOpenSkipSheet(anchor) },
                            onSnooze = { onSnooze(anchor) },
                            onUndo = { onUndoToday(anchor) },
                            onEditTime1 = { onEditAnchorTime(anchor, 1) },
                            onEditTime2 = { onEditAnchorTime(anchor, 2) }
                        )

                        if (idx < enabledPeriodic.lastIndex) {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant,
                                thickness = 0.75.dp,
                                modifier = Modifier.padding(horizontal = 14.dp)
                            )
                        }
                    }
                }
            }
        }

        // Minimalist 1-row Next Reminder Footer
        item {
            OledCard(
                contentPadding = 12.dp,
                cornerRadius = 14.dp,
                onClick = onNavigateToSettings
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                        val next = state.nextReminder
                        val nextText = if (!state.settings.remindersEnabled || next == null) {
                            "Reminders paused"
                        } else {
                            val dayWord = when (next.forDate) {
                                state.today -> "Today"
                                state.today.plusDays(1) -> "Tomorrow"
                                else -> next.forDate.format(shortDateFmt)
                            }
                            "Next · ${next.anchorType.shortTitle} · $dayWord ${next.triggerAt.format(timeFmt)}"
                        }
                        Text(
                            text = nextText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    state.nextReminder?.let { next ->
                        val isIntense = state.settings.intenseAlarmAfterWindow2 && next.kind.isIntenseTrigger
                        val tag = when (next.kind) {
                            ReminderKind.CRITICAL_1 -> "W1"
                            ReminderKind.CRITICAL_2 -> if (isIntense) "Alarm" else "W2"
                            ReminderKind.CONSTANT_NAG -> "Nag"
                            ReminderKind.INTENSE_NAG -> "Alarm"
                            ReminderKind.SNOOZE -> "Snooze"
                        }
                        StatusPill(
                            text = tag,
                            containerColor = if (isIntense) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = if (isIntense) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactDailyRow(
    anchor: AnchorType,
    record: DoseRecord?,
    streakDays: Int,
    hoursSinceLast: Double?,
    schedule: com.galib.dosepulse.model.AnchorScheduleConfig,
    extraMeta: String?,
    snoozeMinutes: Int,
    timeFmt: DateTimeFormatter,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onMarkDone: () -> Unit,
    onSkip: () -> Unit,
    onSnooze: () -> Unit,
    onUndo: () -> Unit,
    onEditTime1: () -> Unit,
    onEditTime2: () -> Unit
) {
    val accent = anchor.accentColor()
    val isDone = record?.status == DoseStatus.TAKEN
    val isSkipped = record?.status == DoseStatus.SKIPPED
    val isOver24h = !isDone && !isSkipped && hoursSinceLast != null && hoursSinceLast >= 24.0

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onToggleExpand() }
            .padding(horizontal = 12.dp, vertical = 9.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Left tactile check circle (1-tap Done or Undo)
            AnchorCheckCircle(
                isDone = isDone,
                isSkipped = isSkipped,
                accent = accent,
                onClick = { if (isDone) onUndo() else onMarkDone() }
            )

            // Middle: icon + title + concise single-line meta
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = anchor.icon(),
                        contentDescription = null,
                        tint = if (isDone) accent.copy(alpha = 0.5f) else accent,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = anchor.shortTitle,
                        style = MaterialTheme.typography.titleSmall,
                        color = if (isDone) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        textDecoration = if (isDone) TextDecoration.LineThrough else TextDecoration.None,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (streakDays >= 2 && !isSkipped) {
                        Text(
                            text = "${streakDays}d",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
                        )
                    }
                }

                val metaLine = when {
                    isDone -> {
                        val t = Instant.ofEpochMilli(record.loggedAtEpochMillis)
                            .atZone(ZoneId.systemDefault())
                            .format(timeFmt)
                        buildString {
                            append("${anchor.doneLabel} $t")
                            if (anchor == AnchorType.SUPPLEMENTS && record.ashwagandhaSkipped) {
                                append(" · No Ashwa")
                            }
                        }
                    }
                    isSkipped -> {
                        buildString {
                            append("Skipped")
                            if (record.note.isNotBlank()) append(" · ${record.note}")
                        }
                    }
                    else -> {
                        buildString {
                            append("${schedule.time1.format12Hour()} · ${schedule.time2.format12Hour()}")
                            if (extraMeta != null) append(" · $extraMeta")
                            if (isOver24h) append(" · >24h")
                        }
                    }
                }

                Text(
                    text = metaLine,
                    style = MaterialTheme.typography.bodySmall,
                    color = when {
                        isSkipped || isOver24h -> MaterialTheme.colorScheme.error
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Right compact action icons
            if (!isDone && !isSkipped) {
                IconButton(
                    onClick = onSkip,
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Skip ${anchor.shortTitle}",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(17.dp)
                    )
                }
            } else {
                IconButton(
                    onClick = onUndo,
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Undo,
                        contentDescription = "Undo ${anchor.shortTitle}",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }

            Icon(
                imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = if (expanded) "Collapse" else "Expand",
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.size(18.dp)
            )
        }

        // Expandable compact drawer for Snooze + Window 1 / Window 2 pickers
        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(),
            exit = shrinkVertically()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, start = 36.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MiniActionPill(
                    text = "W1 ${schedule.time1.format12Hour()}",
                    onClick = onEditTime1
                )
                MiniActionPill(
                    text = "W2 ${schedule.time2.format12Hour()}",
                    onClick = onEditTime2
                )
                if (!isDone && !isSkipped) {
                    MiniActionPill(
                        text = "Snooze ${snoozeMinutes}m",
                        icon = Icons.Rounded.Bedtime,
                        onClick = onSnooze
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactPeriodicRow(
    anchor: AnchorType,
    status: BedsheetStatus,
    todayRecord: DoseRecord?,
    schedule: com.galib.dosepulse.model.AnchorScheduleConfig,
    snoozeMinutes: Int,
    shortDateFmt: DateTimeFormatter,
    timeFmt: DateTimeFormatter,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onMarkDone: () -> Unit,
    onSkip: () -> Unit,
    onSnooze: () -> Unit,
    onUndo: () -> Unit,
    onEditTime1: () -> Unit,
    onEditTime2: () -> Unit
) {
    val accent = anchor.accentColor()
    val doneToday = todayRecord?.status == DoseStatus.TAKEN
    val skippedToday = status.skippedToday
    val barColor = when {
        doneToday -> accent
        status.isOverdue -> MaterialTheme.colorScheme.error
        status.isDueToday -> MaterialTheme.colorScheme.secondary
        else -> accent.copy(alpha = 0.7f)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onToggleExpand() }
            .padding(horizontal = 12.dp, vertical = 9.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AnchorCheckCircle(
                isDone = doneToday,
                isSkipped = skippedToday,
                accent = accent,
                onClick = { if (doneToday) onUndo() else onMarkDone() }
            )

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = anchor.icon(),
                        contentDescription = null,
                        tint = if (doneToday) accent.copy(alpha = 0.5f) else accent,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = anchor.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = if (doneToday) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        textDecoration = if (doneToday) TextDecoration.LineThrough else TextDecoration.None,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                val sub = when {
                    doneToday -> {
                        val t = Instant.ofEpochMilli(todayRecord.loggedAtEpochMillis)
                            .atZone(ZoneId.systemDefault())
                            .format(timeFmt)
                        "${anchor.doneLabel} $t · next ${status.nextDueDate.format(shortDateFmt)}"
                    }
                    skippedToday -> "Skipped today · resumes tomorrow"
                    status.isOverdue -> "Every ${status.intervalDays}d · overdue by ${status.daysOverdue}d"
                    status.isDueToday -> "Every ${status.intervalDays}d · due today"
                    else -> "Every ${status.intervalDays}d · next ${status.nextDueDate.format(shortDateFmt)}"
                }
                Text(
                    text = sub,
                    style = MaterialTheme.typography.bodySmall,
                    color = when {
                        skippedToday || status.isOverdue -> MaterialTheme.colorScheme.error
                        status.isDueToday -> MaterialTheme.colorScheme.secondary
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                if (status.lastChangedDate != null) {
                    Spacer(Modifier.height(5.dp))
                    LinearProgressIndicator(
                        progress = { status.freshnessFraction },
                        modifier = Modifier
                            .fillMaxWidth(0.75f)
                            .height(2.5.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = barColor,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        strokeCap = StrokeCap.Round
                    )
                }
            }

            // Right compact badge + skip/undo
            val badge = when {
                doneToday -> "Fresh"
                skippedToday -> "Skip"
                status.isOverdue -> "+${status.daysOverdue}d"
                status.isDueToday -> "Due"
                else -> "${status.daysUntilDue}d"
            }
            Text(
                text = badge,
                style = MaterialTheme.typography.labelSmall,
                color = when {
                    skippedToday || status.isOverdue -> MaterialTheme.colorScheme.error
                    status.isDueToday -> MaterialTheme.colorScheme.secondary
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
            )

            if (status.needsActionToday) {
                IconButton(
                    onClick = onSkip,
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Skip ${anchor.shortTitle}",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(17.dp)
                    )
                }
            } else if (doneToday || skippedToday) {
                IconButton(
                    onClick = onUndo,
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Undo,
                        contentDescription = "Undo ${anchor.shortTitle}",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }

            Icon(
                imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = if (expanded) "Collapse" else "Expand",
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.size(18.dp)
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(),
            exit = shrinkVertically()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, start = 36.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MiniActionPill(
                    text = "W1 ${schedule.time1.format12Hour()}",
                    onClick = onEditTime1
                )
                MiniActionPill(
                    text = "W2 ${schedule.time2.format12Hour()}",
                    onClick = onEditTime2
                )
                if (status.needsActionToday) {
                    MiniActionPill(
                        text = "Snooze ${snoozeMinutes}m",
                        icon = Icons.Rounded.Bedtime,
                        onClick = onSnooze
                    )
                }
            }
        }
    }
}

@Composable
private fun AnchorCheckCircle(
    isDone: Boolean,
    isSkipped: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    val bg = when {
        isDone -> accent.copy(alpha = 0.22f)
        isSkipped -> MaterialTheme.colorScheme.errorContainer
        else -> Color.Transparent
    }
    val border = when {
        isDone -> accent
        isSkipped -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.outline
    }
    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(CircleShape)
            .background(bg)
            .border(1.5.dp, border, CircleShape)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        when {
            isDone -> Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = "Completed",
                tint = accent,
                modifier = Modifier.size(16.dp)
            )
            isSkipped -> Icon(
                imageVector = Icons.Rounded.Block,
                contentDescription = "Skipped",
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

@Composable
private fun MiniActionPill(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(12.dp)
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun CompactBanner(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    text: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    OledCard(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        borderColor = accent.copy(alpha = 0.35f),
        contentPadding = 10.dp,
        cornerRadius = 12.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            TextButton(
                onClick = onAction,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = accent
                )
            }
        }
    }
}
