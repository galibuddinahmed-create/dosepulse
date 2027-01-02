package com.galib.dosepulse.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.galib.dosepulse.data.DoseRepository
import com.galib.dosepulse.domain.AshwagandhaCycleCalculator
import com.galib.dosepulse.domain.BedsheetCycleCalculator
import com.galib.dosepulse.domain.DoseStatsCalculator
import com.galib.dosepulse.domain.DriftWarningCalculator
import com.galib.dosepulse.domain.ReminderScheduleCalculator
import com.galib.dosepulse.model.AnchorType
import com.galib.dosepulse.model.AshwagandhaCycleStatus
import com.galib.dosepulse.model.BedsheetStatus
import com.galib.dosepulse.model.DailyTime
import com.galib.dosepulse.model.DoseRecord
import com.galib.dosepulse.model.DoseStats
import com.galib.dosepulse.model.DoseStatus
import com.galib.dosepulse.model.DriftWarningStatus
import com.galib.dosepulse.model.ScheduledReminder
import com.galib.dosepulse.model.UserSettings
import com.galib.dosepulse.webhook.WebhookRuntimeStatus
import com.galib.dosepulse.webhook.WebhookTestResult
import com.galib.dosepulse.webhook.WebhookUrlValidator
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
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZonedDateTime

enum class HistoryStatusFilter(val label: String) {
    ALL("All"),
    DONE("Done"),
    SKIPPED("Skipped"),
    ASHWA_OFF("Ashwa Off")
}

data class DosePulseUiState(
    val today: LocalDate = LocalDate.now(),
    val now: ZonedDateTime = ZonedDateTime.now(),
    val settings: UserSettings = UserSettings(),
    val records: List<DoseRecord> = emptyList(),
    val todayRecordsByAnchor: Map<AnchorType, DoseRecord> = emptyMap(),
    val statsByAnchor: Map<AnchorType, DoseStats> = emptyMap(),
    val overallStats: DoseStats = DoseStatsCalculator.calculate(emptyList()),
    val cycleStatus: AshwagandhaCycleStatus = AshwagandhaCycleCalculator.calculate(UserSettings()),
    val shampooStatus: BedsheetStatus = BedsheetCycleCalculator.calculateDandruffShampoo(UserSettings(), emptyList()),
    val bedsheetStatus: BedsheetStatus = BedsheetCycleCalculator.calculate(UserSettings(), emptyList()),
    val driftStatus: DriftWarningStatus = DriftWarningCalculator.calculate(
        UserSettings(),
        emptyList(),
        BedsheetCycleCalculator.calculate(UserSettings(), emptyList())
    ),
    val nextReminder: ScheduledReminder? = null,
    val nextReminderByAnchor: Map<AnchorType, ScheduledReminder?> = emptyMap(),
    val historyAnchorFilter: AnchorType? = null,
    val historyStatusFilter: HistoryStatusFilter = HistoryStatusFilter.ALL,
    val webhookStatus: WebhookRuntimeStatus = WebhookRuntimeStatus(),
    val webhookTestInProgress: Boolean = false,
    val lastWebhookTestResult: WebhookTestResult? = null
) {
    val activeStats: DoseStats
        get() = historyAnchorFilter?.let { statsByAnchor[it] } ?: overallStats

    val filteredRecords: List<DoseRecord>
        get() = records.filter { rec ->
            val anchorMatches = historyAnchorFilter == null || rec.anchorType == historyAnchorFilter
            val statusMatches = when (historyStatusFilter) {
                HistoryStatusFilter.ALL -> true
                HistoryStatusFilter.DONE -> rec.status == DoseStatus.TAKEN
                HistoryStatusFilter.SKIPPED -> rec.status == DoseStatus.SKIPPED
                HistoryStatusFilter.ASHWA_OFF -> rec.ashwagandhaOffWeek || rec.ashwagandhaSkipped
            }
            anchorMatches && statusMatches
        }
}

class DosePulseViewModel(
    private val repository: DoseRepository
) : ViewModel() {

    private val historyAnchorFilter = MutableStateFlow<AnchorType?>(null)
    private val historyStatusFilter = MutableStateFlow(HistoryStatusFilter.ALL)
    private val webhookTestState = MutableStateFlow<Pair<Boolean, WebhookTestResult?>>(false to null)

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 6)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private val clockTickFlow = flow {
        while (true) {
            emit(ZonedDateTime.now())
            delay(30_000L)
        }
    }

    private val filtersFlow = combine(historyAnchorFilter, historyStatusFilter) { a, s -> a to s }
    private val runtimeMapsFlow = combine(
        repository.snoozeByAnchorFlow,
        repository.lastNotifiedByAnchorFlow,
        repository.webhookStatusFlow,
        webhookTestState
    ) { snooze, lastNotified, whStatus, (testing, testResult) ->
        RuntimeBundle(snooze, lastNotified, whStatus, testing, testResult)
    }

    private data class RuntimeBundle(
        val snooze: Map<AnchorType, Long>,
        val lastNotified: Map<AnchorType, Long>,
        val webhookStatus: WebhookRuntimeStatus,
        val webhookTesting: Boolean,
        val lastWebhookTest: WebhookTestResult?
    )

    val uiState: StateFlow<DosePulseUiState> = combine(
        repository.settingsFlow,
        repository.recordsFlow,
        runtimeMapsFlow,
        filtersFlow,
        clockTickFlow
    ) { settings, records, runtime, (anchorFilter, statusFilter), now ->
        val snoozeMap = runtime.snooze
        val lastNotifiedMap = runtime.lastNotified
        val today = now.toLocalDate()
        val nowMillis = now.toInstant().toEpochMilli()

        val todayByAnchor = records
            .filter { it.dateIso == today.toString() }
            .associateBy { it.anchorType }

        val statsByAnchor = AnchorType.entries.associateWith { anchor ->
            DoseStatsCalculator.calculateForAnchor(anchor, records, today, nowMillis)
        }

        val overallStats = DoseStatsCalculator.calculate(records, today, nowMillis)
        val cycle = AshwagandhaCycleCalculator.calculate(settings, today)
        val shampoo = BedsheetCycleCalculator.calculateDandruffShampoo(settings, records, today)
        val bedsheet = BedsheetCycleCalculator.calculate(settings, records, today)
        val drift = DriftWarningCalculator.calculate(settings, records, bedsheet, now)

        val nextByAnchor = AnchorType.entries.associateWith { anchor ->
            ReminderScheduleCalculator.computeNextReminderForAnchor(
                anchor = anchor,
                now = now,
                settings = settings,
                records = records,
                snoozeUntilEpochMillis = snoozeMap[anchor],
                lastNotifiedEpochMillis = lastNotifiedMap[anchor]
            )
        }
        val nextGlobal = ReminderScheduleCalculator.computeNextAlarmAcrossAnchors(
            now = now,
            settings = settings,
            records = records,
            snoozeByAnchor = snoozeMap,
            lastNotifiedByAnchor = lastNotifiedMap
        )

        DosePulseUiState(
            today = today,
            now = now,
            settings = settings,
            records = records,
            todayRecordsByAnchor = todayByAnchor,
            statsByAnchor = statsByAnchor,
            overallStats = overallStats,
            cycleStatus = cycle,
            shampooStatus = shampoo,
            bedsheetStatus = bedsheet,
            driftStatus = drift,
            nextReminder = nextGlobal,
            nextReminderByAnchor = nextByAnchor,
            historyAnchorFilter = anchorFilter,
            historyStatusFilter = statusFilter,
            webhookStatus = runtime.webhookStatus,
            webhookTestInProgress = runtime.webhookTesting,
            lastWebhookTestResult = runtime.lastWebhookTest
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
            repository.refreshWebhookAndSummaries()
        }
    }

    fun markDone(anchor: AnchorType, date: LocalDate = LocalDate.now(), note: String = "") {
        viewModelScope.launch {
            repository.markDone(anchor = anchor, date = date, note = note)
            val msg = when (anchor) {
                AnchorType.SUPPLEMENTS -> {
                    val cycle = AshwagandhaCycleCalculator.calculate(uiState.value.settings, date)
                    if (cycle.isOffWeek) "Supplements logged (Ashwagandha skipped — Off-week)"
                    else "Supplements marked Taken"
                }
                AnchorType.NASAL_SPRAY -> "Allergy nasal spray logged"
                AnchorType.SHOWER -> "Daily shower logged — nice reset"
                AnchorType.COOKING -> "Daily cooking logged — great momentum"
                AnchorType.HOME_MEAL -> "Home-cooked meal logged"
                AnchorType.DANDRUFF_SHAMPOO -> "Dandruff shampoo logged — ${uiState.value.settings.dandruffShampooIntervalDays}-day cycle reset"
                AnchorType.BEDSHEET -> "Bedsheet changed — freshness reset"
            }
            _messages.tryEmit(msg)
        }
    }

    fun markSkipped(anchor: AnchorType, date: LocalDate = LocalDate.now(), reason: String = "") {
        viewModelScope.launch {
            repository.markSkipped(anchor = anchor, date = date, note = reason)
            _messages.tryEmit("${anchor.shortTitle} recorded as Skipped")
        }
    }

    fun undoRecord(date: LocalDate, anchor: AnchorType) {
        viewModelScope.launch {
            repository.deleteRecord(date, anchor)
            _messages.tryEmit("${anchor.shortTitle} entry removed")
        }
    }

    fun updateRecord(record: DoseRecord) {
        viewModelScope.launch {
            repository.updateRecord(record)
            _messages.tryEmit("${record.anchorType.shortTitle} record saved")
        }
    }

    fun snoozeAnchor(anchor: AnchorType) {
        viewModelScope.launch {
            repository.snoozeAnchor(anchor)
            _messages.tryEmit("${anchor.shortTitle} snoozed for ${uiState.value.settings.snoozeMinutes}m")
        }
    }

    fun setHistoryAnchorFilter(anchor: AnchorType?) {
        historyAnchorFilter.value = anchor
    }

    fun setHistoryStatusFilter(filter: HistoryStatusFilter) {
        historyStatusFilter.value = filter
    }

    fun setAnchorEnabled(anchor: AnchorType, enabled: Boolean) {
        viewModelScope.launch {
            repository.updateSettings { s ->
                when (anchor) {
                    AnchorType.SUPPLEMENTS -> s.copy(supplementsEnabled = enabled)
                    AnchorType.NASAL_SPRAY -> s.copy(nasalSprayEnabled = enabled)
                    AnchorType.SHOWER -> s.copy(showerEnabled = enabled)
                    AnchorType.COOKING -> s.copy(cookingEnabled = enabled)
                    AnchorType.HOME_MEAL -> s.copy(mealEnabled = enabled)
                    AnchorType.DANDRUFF_SHAMPOO -> s.copy(dandruffShampooEnabled = enabled)
                    AnchorType.BEDSHEET -> s.copy(bedsheetEnabled = enabled)
                }
            }
        }
    }

    fun updateAnchorTime(anchor: AnchorType, slot: Int, time: DailyTime) {
        viewModelScope.launch {
            repository.updateSettings { s ->
                when (anchor) {
                    AnchorType.SUPPLEMENTS -> if (slot == 1) s.copy(criticalTime1 = time) else s.copy(criticalTime2 = time)
                    AnchorType.NASAL_SPRAY -> if (slot == 1) s.copy(nasalSprayTime1 = time) else s.copy(nasalSprayTime2 = time)
                    AnchorType.SHOWER -> if (slot == 1) s.copy(showerTime1 = time) else s.copy(showerTime2 = time)
                    AnchorType.COOKING -> if (slot == 1) s.copy(cookingTime1 = time) else s.copy(cookingTime2 = time)
                    AnchorType.HOME_MEAL -> if (slot == 1) s.copy(mealTime1 = time) else s.copy(mealTime2 = time)
                    AnchorType.DANDRUFF_SHAMPOO -> if (slot == 1) s.copy(dandruffShampooTime1 = time) else s.copy(dandruffShampooTime2 = time)
                    AnchorType.BEDSHEET -> if (slot == 1) s.copy(bedsheetTime1 = time) else s.copy(bedsheetTime2 = time)
                }
            }
            _messages.tryEmit("${anchor.shortTitle} Window $slot set to ${time.format12Hour()}")
        }
    }

    fun setDandruffShampooIntervalDays(days: Int) {
        viewModelScope.launch {
            repository.updateSettings { it.copy(dandruffShampooIntervalDays = days.coerceIn(2, 14)) }
        }
    }

    fun setBedsheetIntervalDays(days: Int) {
        viewModelScope.launch {
            repository.updateSettings { it.copy(bedsheetIntervalDays = days.coerceIn(3, 21)) }
        }
    }

    fun setBedsheetTargetDay(dayOfWeek: DayOfWeek) {
        viewModelScope.launch {
            repository.updateSettings { it.copy(bedsheetTargetDayOfWeek = dayOfWeek.value) }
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

    fun setIntenseAlarmAfterWindow2(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateSettings { it.copy(intenseAlarmAfterWindow2 = enabled) }
        }
    }

    fun setIntenseNagIntervalMinutes(minutes: Int) {
        viewModelScope.launch {
            repository.updateSettings { it.copy(intenseNagIntervalMinutes = minutes) }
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

    fun sendTestNotification(anchor: AnchorType) {
        viewModelScope.launch {
            repository.sendTestNotification(anchor)
            _messages.tryEmit("Test reminder sent for ${anchor.shortTitle}")
        }
    }

    fun triggerTestIntenseAlarm() {
        viewModelScope.launch {
            repository.triggerTestIntenseAlarm()
        }
    }

    // ---- Assistant Webhook Export ----

    fun setWebhookEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateSettings { it.copy(webhookEnabled = enabled) }
            _messages.tryEmit(if (enabled) "Webhook export enabled" else "Webhook export disabled")
        }
    }

    fun saveWebhookUrl(url: String) {
        val trimmed = url.trim()
        val error = WebhookUrlValidator.validate(trimmed)
        if (error != null) {
            _messages.tryEmit(error)
            return
        }
        viewModelScope.launch {
            repository.updateSettings { it.copy(webhookUrl = trimmed) }
            _messages.tryEmit("Webhook URL saved")
        }
    }

    fun saveWebhookSecret(secret: String) {
        val trimmed = secret.trim()
        if (trimmed.isEmpty()) {
            _messages.tryEmit("Shared secret cannot be empty")
            return
        }
        viewModelScope.launch {
            repository.saveWebhookSecret(trimmed)
            _messages.tryEmit("Shared secret encrypted & saved")
        }
    }

    fun clearWebhookSecret() {
        viewModelScope.launch {
            repository.clearWebhookSecret()
            _messages.tryEmit("Shared secret cleared")
        }
    }

    fun setWebhookDailySummaryEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateSettings { it.copy(webhookDailySummaryEnabled = enabled) }
        }
    }

    fun setWebhookDailySummaryTime(time: DailyTime) {
        viewModelScope.launch {
            repository.updateSettings { it.copy(webhookDailySummaryTime = time) }
            _messages.tryEmit("Daily summary time set to ${time.format12Hour()}")
        }
    }

    fun sendWebhookTest(urlDraft: String? = null, secretDraft: String? = null) {
        if (webhookTestState.value.first) return
        viewModelScope.launch {
            webhookTestState.value = true to null
            val res = repository.sendWebhookTest(
                urlOverride = urlDraft?.takeIf { it.isNotBlank() },
                secretOverride = secretDraft?.takeIf { it.isNotBlank() }
            )
            webhookTestState.value = false to res
            _messages.tryEmit(res.message)
        }
    }

    fun clearWebhookQueue() {
        viewModelScope.launch {
            repository.clearWebhookQueue()
            _messages.tryEmit("Webhook queue cleared")
        }
    }

    fun retryWebhookQueue() {
        viewModelScope.launch {
            repository.retryWebhookQueue()
            _messages.tryEmit("Retrying queued webhook events")
        }
    }

    class Factory(private val repository: DoseRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return DosePulseViewModel(repository) as T
        }
    }
}
