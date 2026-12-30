package com.galib.dosepulse.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.galib.dosepulse.model.AnchorType
import com.galib.dosepulse.model.DailyTime
import com.galib.dosepulse.model.DoseRecord
import com.galib.dosepulse.model.DoseStatus
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CriticalTimePickerDialog(
    title: String,
    initialTime: DailyTime,
    onDismiss: () -> Unit,
    onConfirm: (DailyTime) -> Unit
) {
    val state = rememberTimePickerState(
        initialHour = initialTime.hour,
        initialMinute = initialTime.minute,
        is24Hour = false
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                TimePicker(state = state)
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(DailyTime(state.hour, state.minute)) }
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CycleStartDatePickerDialog(
    initialDate: LocalDate,
    onDismiss: () -> Unit,
    onConfirm: (LocalDate) -> Unit
) {
    val initialUtcMillis = remember(initialDate) {
        initialDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    }
    val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialUtcMillis)

    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            Button(
                onClick = {
                    val millis = datePickerState.selectedDateMillis
                    if (millis != null) {
                        val picked = Instant.ofEpochMilli(millis)
                            .atZone(ZoneOffset.UTC)
                            .toLocalDate()
                        onConfirm(picked)
                    } else {
                        onDismiss()
                    }
                }
            ) {
                Text("Apply")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    ) {
        DatePicker(state = datePickerState)
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SkipReasonBottomSheet(
    anchor: AnchorType,
    onDismiss: () -> Unit,
    onConfirmSkip: (String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var note by remember(anchor) { mutableStateOf("") }
    val quickReasons = remember(anchor) { anchor.skipPresets() }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Skip ${anchor.title} Today?",
                style = MaterialTheme.typography.titleLarge
            )
            Text(
                text = if (anchor.isWeekly) {
                    "Logs SKIPPED in your Record and pauses bedsheet reminders until tomorrow's window."
                } else {
                    "Logs SKIPPED in your Record so you can spot drift patterns honestly, and pauses ${anchor.shortTitle} reminders until tomorrow."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                quickReasons.forEach { preset ->
                    FilterChip(
                        selected = note == preset,
                        onClick = { note = if (note == preset) "" else preset },
                        label = { Text(preset) }
                    )
                }
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it.take(120) },
                label = { Text("Optional reason / note") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Cancel")
                }
                Button(
                    onClick = { onConfirmSkip(note.trim()) },
                    modifier = Modifier.weight(1.4f),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text("Confirm Skip")
                }
            }
        }
    }
}

@Composable
fun EditRecordDialog(
    record: DoseRecord,
    isExisting: Boolean,
    onDismiss: () -> Unit,
    onSave: (DoseRecord) -> Unit,
    onDelete: (LocalDate, AnchorType) -> Unit
) {
    var status by remember(record) { mutableStateOf(record.status) }
    var ashwaSkipped by remember(record) { mutableStateOf(record.ashwagandhaSkipped) }
    var note by remember(record) { mutableStateOf(record.note) }
    val dateLabel = remember(record.dateIso) {
        record.date.format(DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", Locale.getDefault()))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = {
            Column {
                Text(text = record.anchorType.title, style = MaterialTheme.typography.labelLarge, color = record.anchorType.accentColor())
                Text(text = dateLabel, style = MaterialTheme.typography.titleLarge)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = status == DoseStatus.TAKEN,
                        onClick = { status = DoseStatus.TAKEN },
                        label = { Text(record.anchorType.doneLabel) },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = status == DoseStatus.SKIPPED,
                        onClick = {
                            status = DoseStatus.SKIPPED
                            if (record.anchorType == AnchorType.SUPPLEMENTS) {
                                ashwaSkipped = true
                            }
                        },
                        label = { Text("Skipped") },
                        modifier = Modifier.weight(1f)
                    )
                }

                if (record.anchorType == AnchorType.SUPPLEMENTS) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Ashwagandha skipped",
                                style = MaterialTheme.typography.bodyLarge
                            )
                            Text(
                                text = if (record.ashwagandhaOffWeek) "Scheduled Off-Week" else "Scheduled On-Phase",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = ashwaSkipped,
                            onCheckedChange = { ashwaSkipped = it }
                        )
                    }
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(120) },
                    label = { Text("Note") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                )

                if (isExisting) {
                    Spacer(Modifier.height(2.dp))
                    TextButton(
                        onClick = { onDelete(record.date, record.anchorType) },
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        )
                    ) {
                        Text("Delete this entry")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val isSupp = record.anchorType == AnchorType.SUPPLEMENTS
                    onSave(
                        record.copy(
                            status = status,
                            ashwagandhaSkipped = if (!isSupp) false else if (status == DoseStatus.SKIPPED) true else ashwaSkipped,
                            note = note.trim()
                        )
                    )
                }
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun PickAnchorForDateDialog(
    date: LocalDate,
    onDismiss: () -> Unit,
    onSelectAnchor: (AnchorType) -> Unit
) {
    val dateLabel = remember(date) {
        date.format(DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault()))
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = {
            Text(text = "Log anchor for $dateLabel", style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AnchorType.entries.forEach { anchor ->
                    Button(
                        onClick = { onSelectAnchor(anchor) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = anchor.accentContainerColor(),
                            contentColor = anchor.accentColor()
                        )
                    ) {
                        Text(anchor.title)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
