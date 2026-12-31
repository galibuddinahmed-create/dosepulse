package com.galib.dosepulse.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.galib.dosepulse.domain.AshwagandhaCycleCalculator
import com.galib.dosepulse.model.AnchorType
import com.galib.dosepulse.model.DoseRecord
import com.galib.dosepulse.model.DoseStatus
import com.galib.dosepulse.ui.DosePulseUiState
import com.galib.dosepulse.ui.HistoryStatusFilter
import com.galib.dosepulse.ui.components.OledCard
import com.galib.dosepulse.ui.components.StatusPill
import com.galib.dosepulse.ui.components.accentColor
import com.galib.dosepulse.ui.components.accentContainerColor
import com.galib.dosepulse.ui.components.icon
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun HistoryScreen(
    state: DosePulseUiState,
    onAnchorFilterSelected: (AnchorType?) -> Unit,
    onStatusFilterSelected: (HistoryStatusFilter) -> Unit,
    onEditRecord: (DoseRecord) -> Unit,
    onQuickLogDate: (LocalDate) -> Unit,
    contentPadding: PaddingValues
) {
    val dateFmt = remember { DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault()) }
    val timeFmt = remember { DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault()) }
    val recordsByDate = remember(state.records) { state.records.groupBy { it.date } }
    val last28Days = remember(state.today) {
        (27 downTo 0).map { offset -> state.today.minusDays(offset.toLong()) }
    }
    val selectedAnchor = state.historyAnchorFilter
    val stats = state.activeStats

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
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Record",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Track Done & Skipped patterns across all ${AnchorType.entries.size} anchors",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(
                    onClick = { onQuickLogDate(state.today.minusDays(1)) }
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(" Log Day")
                }
            }
        }

        // Anchor Filter Row
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = selectedAnchor == null,
                        onClick = { onAnchorFilterSelected(null) },
                        label = { Text("All Anchors") }
                    )
                }
                items(AnchorType.entries) { anchor ->
                    FilterChip(
                        selected = selectedAnchor == anchor,
                        onClick = { onAnchorFilterSelected(anchor) },
                        leadingIcon = {
                            Icon(
                                imageVector = anchor.icon(),
                                contentDescription = null,
                                tint = anchor.accentColor(),
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text(anchor.shortTitle) }
                    )
                }
            }
        }

        // KPI Stats Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatTile(
                    label = if (selectedAnchor == null) "Active Streak" else "Streak",
                    value = "${stats.currentStreakDays}d",
                    accent = selectedAnchor?.accentColor() ?: MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                StatTile(
                    label = "30d Rate",
                    value = "${stats.last30DaysAdherencePercent}%",
                    accent = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.weight(1f)
                )
                StatTile(
                    label = "Done",
                    value = "${stats.totalTaken}",
                    accent = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                StatTile(
                    label = "Skipped",
                    value = "${stats.totalSkipped}",
                    accent = MaterialTheme.colorScheme.error,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // 28-Day OLED Heatmap
        item {
            OledCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (selectedAnchor == null) "Last 28 Days (All)" else "Last 28 Days (${selectedAnchor.shortTitle})",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LegendDot(color = selectedAnchor?.accentColor() ?: MaterialTheme.colorScheme.primary, label = "Done")
                        LegendDot(color = MaterialTheme.colorScheme.error, label = "Skip")
                        LegendDot(color = MaterialTheme.colorScheme.secondary, label = "Ashwa")
                    }
                }

                Spacer(Modifier.height(12.dp))

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    last28Days.chunked(7).forEach { week ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            week.forEach { day ->
                                val dayRecs = recordsByDate[day].orEmpty()
                                val cycle = AshwagandhaCycleCalculator.calculate(state.settings, day)
                                val bedsheetDone = dayRecs.any { it.anchorType == AnchorType.BEDSHEET && it.status == DoseStatus.TAKEN }

                                val (bg, border, textColor) = if (selectedAnchor != null) {
                                    val rec = dayRecs.firstOrNull { it.anchorType == selectedAnchor }
                                    val acc = selectedAnchor.accentColor()
                                    val accBg = selectedAnchor.accentContainerColor()
                                    when (rec?.status) {
                                        DoseStatus.TAKEN -> Triple(accBg, acc.copy(alpha = 0.65f), acc)
                                        DoseStatus.SKIPPED -> Triple(
                                            MaterialTheme.colorScheme.errorContainer,
                                            MaterialTheme.colorScheme.error.copy(alpha = 0.7f),
                                            MaterialTheme.colorScheme.error
                                        )
                                        null -> Triple(
                                            MaterialTheme.colorScheme.surfaceContainerLow,
                                            MaterialTheme.colorScheme.outlineVariant,
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                } else {
                                    val dailyTarget = AnchorType.dailyAnchors.count { state.settings.scheduleFor(it).enabled }.coerceAtLeast(1)
                                    val halfTarget = (dailyTarget + 1) / 2
                                    val dailyDone = dayRecs.count { it.anchorType.isDaily && it.status == DoseStatus.TAKEN }
                                    val anySkip = dayRecs.any { it.status == DoseStatus.SKIPPED }
                                    when {
                                        dailyDone >= dailyTarget -> Triple(
                                            MaterialTheme.colorScheme.primaryContainer,
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.75f),
                                            MaterialTheme.colorScheme.primary
                                        )
                                        dailyDone >= halfTarget -> Triple(
                                            MaterialTheme.colorScheme.tertiaryContainer,
                                            MaterialTheme.colorScheme.tertiary.copy(alpha = 0.65f),
                                            MaterialTheme.colorScheme.tertiary
                                        )
                                        dailyDone >= 1 -> Triple(
                                            MaterialTheme.colorScheme.secondaryContainer,
                                            MaterialTheme.colorScheme.secondary.copy(alpha = 0.65f),
                                            MaterialTheme.colorScheme.secondary
                                        )
                                        anySkip -> Triple(
                                            MaterialTheme.colorScheme.errorContainer,
                                            MaterialTheme.colorScheme.error.copy(alpha = 0.7f),
                                            MaterialTheme.colorScheme.error
                                        )
                                        else -> Triple(
                                            MaterialTheme.colorScheme.surfaceContainerLow,
                                            MaterialTheme.colorScheme.outlineVariant,
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                val finalBorder = if (day == state.today) MaterialTheme.colorScheme.onSurface else border

                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            if (selectedAnchor != null) {
                                                val rec = dayRecs.firstOrNull { it.anchorType == selectedAnchor }
                                                if (rec != null) onEditRecord(rec) else onQuickLogDate(day)
                                            } else {
                                                onQuickLogDate(day)
                                            }
                                        },
                                    shape = RoundedCornerShape(10.dp),
                                    color = bg,
                                    border = BorderStroke(if (day == state.today) 1.5.dp else 1.dp, finalBorder)
                                ) {
                                    Box(modifier = Modifier.fillMaxSize()) {
                                        Text(
                                            text = "${day.dayOfMonth}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = textColor,
                                            modifier = Modifier.align(Alignment.Center)
                                        )
                                        if (cycle.isOffWeek) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .padding(4.dp)
                                                    .size(5.dp)
                                                    .clip(CircleShape)
                                                    .background(MaterialTheme.colorScheme.secondary)
                                            )
                                        }
                                        if (bedsheetDone && selectedAnchor == null) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.BottomEnd)
                                                    .padding(4.dp)
                                                    .size(5.dp)
                                                    .clip(CircleShape)
                                                    .background(AnchorType.BEDSHEET.accentColor())
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Status Filter Chips
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(HistoryStatusFilter.entries) { filter ->
                    FilterChip(
                        selected = state.historyStatusFilter == filter,
                        onClick = { onStatusFilterSelected(filter) },
                        label = { Text(filter.label) }
                    )
                }
            }
        }

        // Records list
        val displayed = state.filteredRecords
        if (displayed.isEmpty()) {
            item {
                OledCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(32.dp)
                        )
                        Text(
                            text = if (state.records.isEmpty()) "No records yet" else "No matching records",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Every Done or Skipped anchor entry is logged here so you can spot patterns early.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(items = displayed, key = { it.stableKey }) { record ->
                val isDone = record.status == DoseStatus.TAKEN
                val anchor = record.anchorType
                val accent = if (isDone) anchor.accentColor() else MaterialTheme.colorScheme.error
                val badgeBg = if (isDone) anchor.accentContainerColor() else MaterialTheme.colorScheme.errorContainer
                val loggedTime = Instant.ofEpochMilli(record.loggedAtEpochMillis)
                    .atZone(ZoneId.systemDefault())
                    .format(timeFmt)

                OledCard(
                    borderColor = if (isDone) MaterialTheme.colorScheme.outlineVariant else MaterialTheme.colorScheme.error.copy(alpha = 0.45f),
                    onClick = { onEditRecord(record) }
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
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(anchor.accentContainerColor()),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = anchor.icon(),
                                    contentDescription = null,
                                    tint = anchor.accentColor(),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "${anchor.shortTitle} • ${record.date.format(dateFmt)}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Logged $loggedTime",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        StatusPill(
                            text = if (isDone) anchor.doneLabel.uppercase(Locale.getDefault()) else "SKIPPED",
                            containerColor = badgeBg,
                            contentColor = accent,
                            icon = if (isDone) Icons.Rounded.CheckCircle else Icons.Rounded.Block
                        )
                    }

                    if (anchor == AnchorType.SUPPLEMENTS && (record.ashwagandhaOffWeek || (isDone && record.ashwagandhaSkipped))) {
                        Spacer(Modifier.height(8.dp))
                        StatusPill(
                            text = if (record.ashwagandhaOffWeek) {
                                "Ashwagandha Off-Week • Skipped"
                            } else {
                                "Ashwagandha Skipped"
                            },
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.secondary,
                            icon = Icons.Rounded.Spa
                        )
                    }

                    if (record.note.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = record.note,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = accent
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
