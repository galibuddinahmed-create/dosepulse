package com.galib.dosepulse.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.galib.dosepulse.data.DoseRepository
import com.galib.dosepulse.domain.AshwagandhaCycleCalculator
import com.galib.dosepulse.domain.DoseStatsCalculator
import com.galib.dosepulse.domain.ReminderScheduleCalculator
import com.galib.dosepulse.model.AshwagandhaCycleStatus
import com.galib.dosepulse.model.DailyTime
import com.galib.dosepulse.model.DoseRecord
import com.galib.dosepulse.model.DoseStats
import com.galib.dosepulse.model.ScheduledReminder
import com.galib.dosepulse.model.UserSettings
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZonedDateTime

enum class HistoryFilter(val label: String) {
    ALL("All"),
    TAKEN("Taken"),
    SKIPPED("Skipped"),
    ASHWA_OFF("Ashwa Off")
}

data class DosePulseUiState(
    val today: LocalDate = LocalDate.now(),
    val now: ZonedDateTime = ZonedDateTime.now(),
    val settings: UserSettings = UserSettings(),
    val records: List<DoseRecord> = emptyList(),
    val todayRecord: DoseRecord? = null,
    val cycleStatus: AshwagandhaCycleStatus = AshwagandhaCycleCalculator.calculate(UserSettings()),
    val stats: DoseStats = DoseStatsCalculator.calculate(emptyList()),
    val nextReminder: ScheduledReminder? = null,
    val snoozeUntilMillis: Long? = null,
    val historyFilter: HistoryFilter = HistoryFilter.ALL
) {
    val filteredRecords: List<DoseRecord>
        get() = when (historyFilter) {
            HistoryFilter.ALL -> records
            HistoryFilter.TAKEN -> records.filter { it.status == com.galib.dosepulse.model.DoseStatus.TAKEN }
            HistoryFilter.SKIPPED -> records.filter { it.status == com.galib.dosepulse.model.DoseStatus.SKIPPED }
            HistoryFilter.ASHWA_OFF -> records.filter { it.ashwagandhaOffWeek || it.ashwagandhaSkipped }
        }
}

class DosePulseViewModel(
    private val repository: DoseRepository
) : ViewModel() {

    private val historyFilter = MutableStateFlow(HistoryFilter.ALL)

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    // Live 30-second ticker so countdowns, 24h elapsed hours, and midnight rollovers stay fresh.
    private val clockTickFlow = flow {
        while (true) {
            emit(ZonedDateTime.now())
            delay(30_000L)
        }
    }

    val uiState: StateFlow<DosePulseUiState> = combine(
        repository.settingsFlow,
        repository.recordsFlow,
        repository.snoozeUntilMillisFlow,
        historyFilter,
        clockTickFlow
    ) { settings, records, snoozeUntil, filter, now ->
        val today = now.toLocalDate()
        val todayRecord = records.firstOrNull { it.dateIso == today.toString() }
        val cycle = AshwagandhaCycleCalculator.calculate(settings, today)
        val stats = DoseStatsCalculator.calculate(records, today, now.toInstant().toEpochMilli())
        val nextReminder = ReminderScheduleCalculator.computeNextReminder(
            now = now,
            settings = settings,
            todayRecord = todayRecord,
            snoozeUntilEpochMillis = snoozeUntil
        )

        DosePulseUiState(
            today = today,
            now = now,
            settings = settings,
            records = records,
            todayRecord = todayRecord,
            cycleStatus = cycle,
            stats = stats,
            nextReminder = nextReminder,
            snoozeUntilMillis = snoozeUntil,
            historyFilter = filter
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = DosePulseUiState()
    )

    init {
        viewModelScope.launch {
            repository.initializeAndSync()
        }
    }

    fun onForegroundResume() {
        viewModelScope.launch {
            repository.refreshRecords()
            repository.resyncAlarms()
        }
    }

    fun markTaken(date: LocalDate = LocalDate.now(), note: String = "") {
        viewModelScope.launch {
            repository.markTaken(date = date, note = note)
            val cycle = AshwagandhaCycleCalculator.calculate(uiState.value.settings, date)
            val msg = if (cycle.isOffWeek) {
                "Logged Taken (Ashwagandha skipped — Off-week)"
            } else {
                "Supplements marked Taken"
            }
            _messages.tryEmit(msg)
        }
    }

    fun markSkipped(date: LocalDate = LocalDate.now(), reason: String = "") {
        viewModelScope.launch {
            repository.markSkipped(date = date, note = reason)
            _messages.tryEmit("Recorded as Skipped in your Record")
        }
    }

    fun undoRecord(date: LocalDate) {
        viewModelScope.launch {
            repository.deleteRecord(date)
            _messages.tryEmit("Record removed")
        }
    }

    fun updateRecord(record: DoseRecord) {
        viewModelScope.launch {
            repository.updateRecord(record)
            _messages.tryEmit("Record updated")
        }
    }

    fun snoozeNow() {
        viewModelScope.launch {
            repository.snoozeNow()
            _messages.tryEmit("Snoozed for ${uiState.value.settings.snoozeMinutes} min")
        }
    }

    fun setHistoryFilter(filter: HistoryFilter) {
        historyFilter.value = filter
    }

    fun updateCriticalTime1(time: DailyTime) {
        viewModelScope.launch {
            repository.updateSettings { it.copy(criticalTime1 = time) }
            _messages.tryEmit("Critical Time 1 set to ${time.format12Hour()}")
        }
    }

    fun updateCriticalTime2(time: DailyTime) {
        viewModelScope.launch {
            repository.updateSettings { it.copy(criticalTime2 = time) }
            _messages.tryEmit("Critical Time 2 set to ${time.format12Hour()}")
        }
    }

    fun setRemindersEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateSettings { it.copy(remindersEnabled = enabled) }
        }
    }

    fun setConstantNagEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateSettings { it.copy(constantNagEnabled = enabled) }
        }
    }

    fun setNagIntervalMinutes(minutes: Int) {
        viewModelScope.launch {
            repository.updateSettings { it.copy(nagIntervalMinutes = minutes) }
        }
    }

    fun setSnoozeMinutes(minutes: Int) {
        viewModelScope.launch {
            repository.updateSettings { it.copy(snoozeMinutes = minutes) }
        }
    }

    fun setAshwagandhaEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateSettings { it.copy(ashwagandhaEnabled = enabled) }
        }
    }

    fun setAshwagandhaOnWeeks(weeks: Int) {
        viewModelScope.launch {
            repository.updateSettings { it.copy(ashwagandhaOnWeeks = weeks.coerceIn(1, 12)) }
        }
    }

    fun setAshwagandhaOffWeeks(weeks: Int) {
        viewModelScope.launch {
            repository.updateSettings { it.copy(ashwagandhaOffWeeks = weeks.coerceIn(1, 4)) }
        }
    }

    fun setAshwagandhaStartDate(date: LocalDate) {
        viewModelScope.launch {
            repository.updateSettings { it.copy(ashwagandhaCycleStartIso = date.toString()) }
            _messages.tryEmit("Ashwagandha cycle start updated")
        }
    }

    fun setSupplementStackLabel(label: String) {
        viewModelScope.launch {
            repository.updateSettings { it.copy(supplementStackLabel = label) }
        }
    }

    fun setDynamicOledAccent(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateSettings { it.copy(dynamicOledAccent = enabled) }
        }
    }

    fun sendTestNotification() {
        viewModelScope.launch {
            repository.sendTestNotification()
            _messages.tryEmit("Test reminder sent")
        }
    }

    class Factory(private val repository: DoseRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return DosePulseViewModel(repository) as T
        }
    }
}
