package com.galib.dosepulse.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
import com.galib.dosepulse.ui.theme.AmberContainer
import com.galib.dosepulse.ui.theme.AmberSecondary
import com.galib.dosepulse.ui.theme.EmeraldContainer
import com.galib.dosepulse.ui.theme.EmeraldPrimary
import com.galib.dosepulse.ui.theme.RoseContainer
import com.galib.dosepulse.ui.theme.RoseError
import com.galib.dosepulse.ui.theme.SkyContainer
import com.galib.dosepulse.ui.theme.SkyTertiary
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val INITIAL_VISIBLE_DAYS = 7
private const val LOAD_MORE_STEP_DAYS = 14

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
    val shortDateFmt = remember { DateTimeFormatter.ofPattern("MMM d", Locale.getDefault()) }
    val timeFmt = remember { DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault()) }

    val recordsByDate = remember(state.records) { state.records.groupBy { it.date } }
    val selectedAnchor = state.historyAnchorFilter
    val stats = state.activeStats

    // Calendar 28-day window pagination (0 = ending today, 1 = previous 28 days, etc.)
    var calendarWindowOffset by remember { mutableIntStateOf(0) }
    var selectedDate by remember { mutableStateOf<LocalDate?>(null) }
    var expandedDates by remember(state.today) { mutableStateOf(setOf(state.today)) }
    var visibleDayLimit by remember(selectedAnchor, state.historyStatusFilter) {
        mutableIntStateOf(INITIAL_VISIBLE_DAYS)
    }

    val windowEnd = remember(state.today, calendarWindowOffset) {
        state.today.minusDays(calendarWindowOffset.toLong() * 28L)
    }
    val windowDays = remember(windowEnd) {
        (27 downTo 0).map { offset -> windowEnd.minusDays(offset.toLong()) }
    }
    val windowRangeLabel = remember(windowDays) {
        "${windowDays.first().format(shortDateFmt)} – ${windowDays.last().format(shortDateFmt)}"
    }

    // Group filtered records by date (newest first), optionally scoped to selected calendar day
    val groupedDays = remember(state.filteredRecords, selectedDate) {
        val base = if (selectedDate != null) {
            state.filteredRecords.filter { it.date == selectedDate }
        } else {
            state.filteredRecords
        }
        base.groupBy { it.date }
            .entries
            .sortedByDescending { it.key }
            .map { (date, list) ->
                date to list.sortedBy { it.anchorType.ordinal }
            }
    }

    val displayedDays = remember(groupedDays, visibleDayLimit, selectedDate) {
        if (selectedDate != null) groupedDays else groupedDays.take(visibleDayLimit)
    }
    val hiddenDayCount = (groupedDays.size - displayedDays.size).coerceAtLeast(0)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(
            start = 14.dp,
            end = 14.dp,
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 20.dp
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Compact header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Record",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                TextButton(
                    onClick = { onQuickLogDate(selectedDate ?: state.today.minusDays(1)) },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (selectedDate != null) "Log ${selectedDate!!.format(shortDateFmt)}" else "Log Day",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }

        // Anchor Filter Row
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    FilterChip(
                        selected = selectedAnchor == null,
                        onClick = { onAnchorFilterSelected(null) },
                        label = { Text("All", style = MaterialTheme.typography.labelMedium) }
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
                                modifier = Modifier.size(14.dp)
                            )
                        },
                        label = { Text(anchor.shortTitle, style = MaterialTheme.typography.labelMedium) }
                    )
                }
            }
        }

        // Compact KPI Stats Strip (always distinct semantic muted colors)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatTile(
                    label = "Streak",
                    value = "${stats.currentStreakDays}d",
                    accent = selectedAnchor?.accentColor() ?: EmeraldPrimary,
                    modifier = Modifier.weight(1f)
                )
                StatTile(
                    label = "30d Rate",
                    value = "${stats.last30DaysAdherencePercent}%",
                    accent = SkyTertiary,
                    modifier = Modifier.weight(1f)
                )
                StatTile(
                    label = "Done",
                    value = "${stats.totalTaken}",
                    accent = EmeraldPrimary,
                    modifier = Modifier.weight(1f)
                )
                StatTile(
                    label = "Skipped",
                    value = "${stats.totalSkipped}",
                    accent = RoseError,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Navigable 28-Day OLED Calendar Heatmap (tap a day to inspect only that day)
        item {
            OledCard(contentPadding = 12.dp, cornerRadius = 16.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { calendarWindowOffset++ },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                contentDescription = "Previous 28 days",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Text(
                            text = windowRangeLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        IconButton(
                            onClick = { if (calendarWindowOffset > 0) calendarWindowOffset-- },
                            enabled = calendarWindowOffset > 0,
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = "Next 28 days",
                                tint = if (calendarWindowOffset > 0) {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f)
                                },
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LegendDot(color = selectedAnchor?.accentColor() ?: EmeraldPrimary, label = "Done")
                        LegendDot(color = RoseError, label = "Skip")
                        LegendDot(color = AmberSecondary, label = "Ashwa")
                    }
                }

                Spacer(Modifier.height(8.dp))

                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    windowDays.chunked(7).forEach { week ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            week.forEach { day ->
                                val dayRecs = recordsByDate[day].orEmpty()
                                val cycle = AshwagandhaCycleCalculator.calculate(state.settings, day)
                                val periodicDone = dayRecs.any { it.anchorType.isPeriodic && it.status == DoseStatus.TAKEN }
                                val isSelectedDay = selectedDate == day

                                // Always use distinct semantic colors (immune to reddish Material You dynamic themes)
                                val (bg, border, textColor) = if (selectedAnchor != null) {
                                    val rec = dayRecs.firstOrNull { it.anchorType == selectedAnchor }
                                    val acc = selectedAnchor.accentColor()
                                    val accBg = selectedAnchor.accentContainerColor()
                                    when (rec?.status) {
                                        DoseStatus.TAKEN -> Triple(accBg, acc.copy(alpha = 0.65f), acc)
                                        DoseStatus.SKIPPED -> Triple(RoseContainer, RoseError.copy(alpha = 0.7f), RoseError)
                                        null -> Triple(
                                            MaterialTheme.colorScheme.surfaceContainerLow,
                                            MaterialTheme.colorScheme.outlineVariant,
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                } else {
                                    val dailyTarget = AnchorType.dailyAnchors
                                        .count { state.settings.scheduleFor(it).enabled }
                                        .coerceAtLeast(1)
                                    val halfTarget = (dailyTarget + 1) / 2
                                    val dailyDone = dayRecs.count { it.anchorType.isDaily && it.status == DoseStatus.TAKEN }
                                    val anySkip = dayRecs.any { it.status == DoseStatus.SKIPPED }
                                    when {
                                        dailyDone >= dailyTarget -> Triple(
                                            EmeraldContainer,
                                            EmeraldPrimary.copy(alpha = 0.7f),
                                            EmeraldPrimary
                                        )
                                        dailyDone >= halfTarget -> Triple(
                                            SkyContainer,
                                            SkyTertiary.copy(alpha = 0.6f),
                                            SkyTertiary
                                        )
                                        dailyDone >= 1 -> Triple(
                                            AmberContainer,
                                            AmberSecondary.copy(alpha = 0.6f),
                                            AmberSecondary
                                        )
                                        anySkip -> Triple(
                                            RoseContainer,
                                            RoseError.copy(alpha = 0.7f),
                                            RoseError
                                        )
                                        else -> Triple(
                                            MaterialTheme.colorScheme.surfaceContainerLow,
                                            MaterialTheme.colorScheme.outlineVariant,
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                val finalBorder = when {
                                    isSelectedDay -> MaterialTheme.colorScheme.onSurface
                                    day == state.today -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
                                    else -> border
                                }

                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(1f)
                                        .clip(RoundedCornerShape(9.dp))
                                        .clickable {
                                            selectedDate = if (selectedDate == day) null else day
                                        },
                                    shape = RoundedCornerShape(9.dp),
                                    color = bg,
                                    border = BorderStroke(
                                        width = if (isSelectedDay) 1.75.dp else 1.dp,
                                        color = finalBorder
                                    )
                                ) {
                                    Box(modifier = Modifier.fillMaxSize()) {
                                        Text(
                                            text = "${day.dayOfMonth}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = textColor,
                                            modifier = Modifier.align(Alignment.Center)
                                        )
                                        if (cycle.isOffWeek) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .padding(3.dp)
                                                    .size(4.5.dp)
                                                    .clip(CircleShape)
                                                    .background(AmberSecondary)
                                            )
                                        }
                                        if (periodicDone && selectedAnchor == null) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.BottomEnd)
                                                    .padding(3.dp)
                                                    .size(4.5.dp)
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

        // Status Filter Row + Selected Day indicator chip
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                LazyRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (selectedDate != null) {
                        item {
                            FilterChip(
                                selected = true,
                                onClick = { selectedDate = null },
                                trailingIcon = {
                                    Icon(Icons.Rounded.Close, contentDescription = "Clear day filter", modifier = Modifier.size(14.dp))
                                },
                                label = { Text(selectedDate!!.format(shortDateFmt), style = MaterialTheme.typography.labelMedium) }
                            )
                        }
                    }
                    items(HistoryStatusFilter.entries) { filter ->
                        FilterChip(
                            selected = state.historyStatusFilter == filter,
                            onClick = { onStatusFilterSelected(filter) },
                            label = { Text(filter.label, style = MaterialTheme.typography.labelMedium) }
                        )
                    }
                }
            }
        }

        // Compact Grouped-By-Day Log Card (scales cleanly for months/years!)
        if (displayedDays.isEmpty()) {
            item {
                OledCard(contentPadding = 16.dp, cornerRadius = 16.dp) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(26.dp)
                        )
                        Text(
                            text = when {
                                selectedDate != null -> "No entries on ${selectedDate!!.format(dateFmt)}"
                                state.records.isEmpty() -> "No records yet"
                                else -> "No matching entries"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (selectedDate != null) {
                            TextButton(onClick = { onQuickLogDate(selectedDate!!) }) {
                                Text("Log an anchor for ${selectedDate!!.format(shortDateFmt)}")
                            }
                        }
                    }
                }
            }
        } else {
            item {
                OledCard(contentPadding = 0.dp, cornerRadius = 16.dp) {
                    displayedDays.forEachIndexed { idx, (date, dayRecords) ->
                        val isExpanded = selectedDate != null || date in expandedDates
                        CompactDayGroupRow(
                            date = date,
                            isToday = date == state.today,
                            records = dayRecords,
                            expanded = isExpanded,
                            collapsible = selectedDate == null,
                            dateFmt = dateFmt,
                            timeFmt = timeFmt,
                            onToggleExpand = {
                                if (selectedDate == null) {
                                    expandedDates = if (date in expandedDates) {
                                        expandedDates - date
                                    } else {
                                        expandedDates + date
                                    }
                                }
                            },
                            onEditRecord = onEditRecord,
                            onAddForDate = { onQuickLogDate(date) }
                        )
                        if (idx < displayedDays.lastIndex) {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant,
                                thickness = 0.75.dp,
                                modifier = Modifier.padding(horizontal = 12.dp)
                            )
                        }
                    }
                }
            }

            // Pagination footer ("Load more") so months/years of logs never create an infinite list
            if (hiddenDayCount > 0) {
                item {
                    Surface(
                        onClick = { visibleDayLimit += LOAD_MORE_STEP_DAYS },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 11.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Show more days ($hiddenDayCount older)",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactDayGroupRow(
    date: LocalDate,
    isToday: Boolean,
    records: List<DoseRecord>,
    expanded: Boolean,
    collapsible: Boolean,
    dateFmt: DateTimeFormatter,
    timeFmt: DateTimeFormatter,
    onToggleExpand: () -> Unit,
    onEditRecord: (DoseRecord) -> Unit,
    onAddForDate: () -> Unit
) {
    val doneCount = records.count { it.status == DoseStatus.TAKEN }
    val skipCount = records.count { it.status == DoseStatus.SKIPPED }

    Column(modifier = Modifier.fillMaxWidth()) {
        // 1-line compact day header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onToggleExpand() }
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isToday) "Today · ${date.format(dateFmt)}" else date.format(dateFmt),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(4.dp))
                // Compact row of anchor icons showing Done vs Skipped at a glance
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    records.forEach { rec ->
                        val isDone = rec.status == DoseStatus.TAKEN
                        val tint = if (isDone) rec.anchorType.accentColor() else RoseError
                        val bg = if (isDone) rec.anchorType.accentContainerColor() else RoseContainer
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(bg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = rec.anchorType.icon(),
                                contentDescription = rec.anchorType.shortTitle,
                                tint = tint,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (doneCount > 0) {
                    Text(
                        text = "$doneCount done",
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldPrimary
                    )
                }
                if (skipCount > 0) {
                    Text(
                        text = "$skipCount skip",
                        style = MaterialTheme.typography.labelSmall,
                        color = RoseError
                    )
                }
                if (collapsible) {
                    Icon(
                        imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = if (expanded) "Collapse" else "Expand",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        // Expanded tight sub-rows for each anchor on this day
        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(),
            exit = shrinkVertically()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                records.forEach { rec ->
                    val isDone = rec.status == DoseStatus.TAKEN
                    val anchor = rec.anchorType
                    val loggedTime = Instant.ofEpochMilli(rec.loggedAtEpochMillis)
                        .atZone(ZoneId.systemDefault())
                        .format(timeFmt)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onEditRecord(rec) }
                            .padding(horizontal = 6.dp, vertical = 7.dp),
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
                                imageVector = anchor.icon(),
                                contentDescription = null,
                                tint = if (isDone) anchor.accentColor() else RoseError,
                                modifier = Modifier.size(15.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = anchor.shortTitle,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = loggedTime,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (anchor == AnchorType.SUPPLEMENTS && (rec.ashwagandhaOffWeek || (isDone && rec.ashwagandhaSkipped))) {
                                        Icon(
                                            imageVector = Icons.Rounded.Spa,
                                            contentDescription = "Ashwagandha skipped",
                                            tint = AmberSecondary,
                                            modifier = Modifier.size(12.dp)
                                        )
                                    }
                                }
                                if (rec.note.isNotBlank()) {
                                    Text(
                                        text = rec.note,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        StatusPill(
                            text = if (isDone) anchor.doneLabel else "Skipped",
                            containerColor = if (isDone) anchor.accentContainerColor() else RoseContainer,
                            contentColor = if (isDone) anchor.accentColor() else RoseError
                        )
                    }
                }

                // Compact "+ Add anchor" action at bottom of expanded day
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = onAddForDate,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(3.dp))
                        Text("Log another", style = MaterialTheme.typography.labelSmall)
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
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = accent
            )
            Spacer(Modifier.height(1.dp))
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
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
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
