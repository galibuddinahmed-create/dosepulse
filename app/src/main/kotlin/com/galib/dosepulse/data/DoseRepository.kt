package com.galib.dosepulse.data

import android.content.Context
import com.galib.dosepulse.domain.AshwagandhaCycleCalculator
import com.galib.dosepulse.domain.BedsheetCycleCalculator
import com.galib.dosepulse.domain.DoseStatsCalculator
import com.galib.dosepulse.domain.DriftWarningCalculator
import com.galib.dosepulse.domain.ReminderScheduleCalculator
import com.galib.dosepulse.model.AnchorType
import com.galib.dosepulse.model.DoseRecord
import com.galib.dosepulse.model.DoseStatus
import com.galib.dosepulse.model.ReminderKind
import com.galib.dosepulse.model.ScheduledReminder
import com.galib.dosepulse.model.UserSettings
import com.galib.dosepulse.reminder.AlarmRingService
import com.galib.dosepulse.reminder.NotificationHelper
import com.galib.dosepulse.reminder.ReminderScheduler
import com.galib.dosepulse.webhook.WebhookEventType
import com.galib.dosepulse.webhook.WebhookManager
import com.galib.dosepulse.webhook.WebhookRuntimeStatus
import com.galib.dosepulse.webhook.WebhookTestResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZonedDateTime

class DoseRepository(
    private val appContext: Context,
    private val db: DoseDatabaseHelper,
    private val settingsStore: SettingsStore,
    private val scheduler: ReminderScheduler,
    private val notificationHelper: NotificationHelper,
    private val webhookManager: WebhookManager
) {
    private val syncMutex = Mutex()

    private val _records = MutableStateFlow<List<DoseRecord>>(emptyList())
    val recordsFlow: StateFlow<List<DoseRecord>> = _records.asStateFlow()

    private val _nextReminder = MutableStateFlow<ScheduledReminder?>(null)
    val nextReminderFlow: StateFlow<ScheduledReminder?> = _nextReminder.asStateFlow()

    val settingsFlow: Flow<UserSettings> = settingsStore.settingsFlow
    val snoozeByAnchorFlow: Flow<Map<AnchorType, Long>> = settingsStore.snoozeByAnchorFlow
    val lastNotifiedByAnchorFlow: Flow<Map<AnchorType, Long>> = settingsStore.lastNotifiedByAnchorFlow
    val webhookStatusFlow: StateFlow<WebhookRuntimeStatus> = webhookManager.runtimeStatusFlow

    suspend fun initializeAndSync() {
        withContext(Dispatchers.IO) {
            syncMutex.withLock {
                settingsStore.ensureInitialized()
                _records.value = db.getAllDesc()
                resyncAlarmsLocked()
            }
            runCatching { webhookManager.checkAndEnqueueDueDailySummaries() }
        }
    }

    suspend fun refreshWebhookAndSummaries() {
        withContext(Dispatchers.IO) {
            runCatching { webhookManager.checkAndEnqueueDueDailySummaries() }
        }
    }

    suspend fun refreshRecords() {
        withContext(Dispatchers.IO) {
            syncMutex.withLock {
                _records.value = db.getAllDesc()
            }
        }
    }

    suspend fun markDone(
        anchor: AnchorType,
        date: LocalDate = LocalDate.now(),
        ashwagandhaSkippedOverride: Boolean? = null,
        note: String = ""
    ) {
        withContext(Dispatchers.IO) {
            val recordedAt = System.currentTimeMillis()
            val settings = syncMutex.withLock {
                val snap = settingsStore.getSettingsSnapshot()
                val isSupp = anchor == AnchorType.SUPPLEMENTS
                val cycle = if (isSupp) AshwagandhaCycleCalculator.calculate(snap, date) else null
                val ashwaOffWeek = cycle?.isOffWeek == true
                val ashwaSkipped = if (isSupp) (ashwagandhaSkippedOverride ?: ashwaOffWeek) else false

                val record = DoseRecord(
                    dateIso = date.toString(),
                    anchorType = anchor,
                    status = DoseStatus.TAKEN,
                    loggedAtEpochMillis = recordedAt,
                    ashwagandhaSkipped = ashwaSkipped,
                    ashwagandhaOffWeek = ashwaOffWeek,
                    note = note.trim()
                )
                db.upsert(record)
                _records.value = db.getAllDesc()

                val today = LocalDate.now()
                val resolvedToday = date == today ||
                    (anchor.isPeriodic && !BedsheetCycleCalculator.calculatePeriodic(anchor, snap, _records.value, today).needsActionToday)
                if (resolvedToday) {
                    settingsStore.setSnoozeUntilMillis(anchor, null)
                    notificationHelper.dismissAnchorReminder(anchor)
                }
                stopIntenseAlarmIfNoPendingLeftLocked(snap)
                resyncAlarmsLocked()
                snap
            }
            // Non-blocking additive webhook enqueue (offline-safe via SQLite + WorkManager).
            runCatching {
                webhookManager.onAnchorEvent(
                    eventType = WebhookEventType.ANCHOR_TAKEN,
                    anchor = anchor,
                    forDate = date,
                    settings = settings,
                    recordedAtMillis = recordedAt,
                    note = note.trim()
                )
            }
        }
    }

    suspend fun markSkipped(
        anchor: AnchorType,
        date: LocalDate = LocalDate.now(),
        note: String = ""
    ) {
        withContext(Dispatchers.IO) {
            val recordedAt = System.currentTimeMillis()
            val settings = syncMutex.withLock {
                val snap = settingsStore.getSettingsSnapshot()
                val isSupp = anchor == AnchorType.SUPPLEMENTS
                val cycle = if (isSupp) AshwagandhaCycleCalculator.calculate(snap, date) else null

                val record = DoseRecord(
                    dateIso = date.toString(),
                    anchorType = anchor,
                    status = DoseStatus.SKIPPED,
                    loggedAtEpochMillis = recordedAt,
                    ashwagandhaSkipped = isSupp,
                    ashwagandhaOffWeek = cycle?.isOffWeek == true,
                    note = note.trim()
                )
                db.upsert(record)
                _records.value = db.getAllDesc()

                if (date == LocalDate.now()) {
                    settingsStore.setSnoozeUntilMillis(anchor, null)
                    notificationHelper.dismissAnchorReminder(anchor)
                }
                stopIntenseAlarmIfNoPendingLeftLocked(snap)
                resyncAlarmsLocked()
                snap
            }
            runCatching {
                webhookManager.onAnchorEvent(
                    eventType = WebhookEventType.ANCHOR_SKIPPED,
                    anchor = anchor,
                    forDate = date,
                    settings = settings,
                    recordedAtMillis = recordedAt,
                    note = note.trim()
                )
            }
        }
    }

    suspend fun updateRecord(record: DoseRecord) {
        withContext(Dispatchers.IO) {
            val recordedAt = System.currentTimeMillis()
            val settings = syncMutex.withLock {
                val snap = settingsStore.getSettingsSnapshot()
                db.upsert(record)
                _records.value = db.getAllDesc()
                val today = LocalDate.now()
                val resolvedToday = record.dateIso == today.toString() ||
                    (record.anchorType.isPeriodic && !BedsheetCycleCalculator.calculatePeriodic(record.anchorType, snap, _records.value, today).needsActionToday)
                if (resolvedToday) {
                    settingsStore.setSnoozeUntilMillis(record.anchorType, null)
                    notificationHelper.dismissAnchorReminder(record.anchorType)
                }
                stopIntenseAlarmIfNoPendingLeftLocked(snap)
                resyncAlarmsLocked()
                snap
            }
            val eventType = if (record.status == DoseStatus.TAKEN) {
                WebhookEventType.ANCHOR_TAKEN
            } else {
                WebhookEventType.ANCHOR_SKIPPED
            }
            runCatching {
                webhookManager.onAnchorEvent(
                    eventType = eventType,
                    anchor = record.anchorType,
                    forDate = record.date,
                    settings = settings,
                    recordedAtMillis = recordedAt,
                    note = record.note
                )
            }
        }
    }

    suspend fun deleteRecord(date: LocalDate, anchor: AnchorType) {
        withContext(Dispatchers.IO) {
            syncMutex.withLock {
                db.delete(date.toString(), anchor)
                _records.value = db.getAllDesc()
                resyncAlarmsLocked()
            }
        }
    }

    suspend fun snoozeAnchor(anchor: AnchorType, minutesOverride: Int? = null) {
        snoozeAnchors(listOf(anchor), minutesOverride)
    }

    suspend fun snoozeAnchors(anchors: List<AnchorType>, minutesOverride: Int? = null) {
        withContext(Dispatchers.IO) {
            val recordedAt = System.currentTimeMillis()
            val (settings, minutes) = syncMutex.withLock {
                val snap = settingsStore.getSettingsSnapshot()
                val mins = minutesOverride ?: snap.snoozeMinutes
                val targetMillis = ReminderScheduleCalculator.computeSnoozeTargetMillis(
                    nowEpochMillis = recordedAt,
                    snoozeMinutes = mins
                )
                for (anchor in anchors) {
                    settingsStore.setSnoozeUntilMillis(anchor, targetMillis)
                    notificationHelper.dismissAnchorReminder(anchor)
                }
                AlarmRingService.stop(appContext)
                resyncAlarmsLocked()
                snap to mins
            }
            val today = LocalDate.now()
            for (anchor in anchors) {
                runCatching {
                    webhookManager.onAnchorEvent(
                        eventType = WebhookEventType.ANCHOR_SNOOZED,
                        anchor = anchor,
                        forDate = today,
                        settings = settings,
                        recordedAtMillis = recordedAt,
                        note = "Snoozed ${minutes}m"
                    )
                }
            }
        }
    }

    suspend fun updateSettings(transform: (UserSettings) -> UserSettings) {
        withContext(Dispatchers.IO) {
            val updated = syncMutex.withLock {
                settingsStore.updateSettings(transform)
                resyncAlarmsLocked()
                settingsStore.getSettingsSnapshot()
            }
            runCatching { webhookManager.onSettingsUpdated(updated) }
        }
    }

    suspend fun sendWebhookTest(urlOverride: String? = null, secretOverride: String? = null): WebhookTestResult =
        webhookManager.sendTestEvent(urlOverride, secretOverride)

    suspend fun saveWebhookSecret(secret: String) {
        webhookManager.saveSecret(secret)
    }

    suspend fun clearWebhookSecret() {
        webhookManager.clearSecret()
    }

    suspend fun clearWebhookQueue() {
        webhookManager.clearQueue()
    }

    suspend fun retryWebhookQueue() {
        webhookManager.retryFailedAndDrain()
    }

    suspend fun handleAlarmFired(
        hintAnchor: AnchorType?,
        hintKind: ReminderKind?
    ) {
        withContext(Dispatchers.IO) {
            syncMutex.withLock {
                settingsStore.ensureInitialized()
                val settings = settingsStore.getSettingsSnapshot()
                val now = ZonedDateTime.now()
                val nowMillis = now.toInstant().toEpochMilli()
                val today = now.toLocalDate()

                val allRecords = db.getAllDesc()
                _records.value = allRecords

                val snoozeMap = settingsStore.getSnoozeByAnchor()
                val lastNotifiedMap = settingsStore.getLastNotifiedByAnchor()

                val dueAnchors = ReminderScheduleCalculator.findDueAnchorsNow(
                    now = now,
                    settings = settings,
                    records = allRecords,
                    snoozeByAnchor = snoozeMap,
                    lastNotifiedByAnchor = lastNotifiedMap,
                    triggeredAnchorHint = hintAnchor,
                    triggeredKindHint = hintKind
                )

                val cycle = AshwagandhaCycleCalculator.calculate(settings, today)
                val bedsheet = BedsheetCycleCalculator.calculate(settings, allRecords, today)
                val drift = DriftWarningCalculator.calculate(settings, allRecords, bedsheet, now)

                val intenseAnchors = mutableListOf<AnchorType>()

                for ((anchor, kind) in dueAnchors) {
                    val anchorStats = DoseStatsCalculator.calculateForAnchor(anchor, allRecords, today, nowMillis)
                    val periodicStatus = if (anchor.isPeriodic) {
                        BedsheetCycleCalculator.calculatePeriodic(anchor, settings, allRecords, today)
                    } else {
                        bedsheet
                    }
                    notificationHelper.showAnchorReminder(
                        anchor = anchor,
                        kind = kind,
                        settings = settings,
                        cycleStatus = cycle,
                        bedsheetStatus = periodicStatus,
                        driftStatus = drift,
                        hoursSinceLastTaken = anchorStats.hoursSinceLastTaken,
                        isTest = false
                    )
                    settingsStore.setLastNotifiedMillis(anchor, nowMillis)

                    if (settings.intenseAlarmAfterWindow2 && kind.isIntenseTrigger) {
                        intenseAnchors += anchor
                    }

                    val s = snoozeMap[anchor]
                    if (s != null && s <= nowMillis + 60_000L) {
                        settingsStore.setSnoozeUntilMillis(anchor, null)
                    }
                }

                // Clear any stale snoozes across all anchors
                for ((anchor, s) in snoozeMap) {
                    if (s <= nowMillis + 60_000L) {
                        settingsStore.setSnoozeUntilMillis(anchor, null)
                    }
                }

                // Trigger full-screen ringing alarm when any anchor hit/passed Window 2!
                if (intenseAnchors.isNotEmpty()) {
                    AlarmRingService.start(appContext, intenseAnchors, isTest = false)
                }

                resyncAlarmsLocked()
            }
        }
    }

    suspend fun sendTestNotification(anchor: AnchorType) {
        withContext(Dispatchers.IO) {
            syncMutex.withLock {
                val settings = settingsStore.getSettingsSnapshot()
                val now = ZonedDateTime.now()
                val today = now.toLocalDate()
                val allRecords = db.getAllDesc()
                val cycle = AshwagandhaCycleCalculator.calculate(settings, today)
                val bedsheet = BedsheetCycleCalculator.calculate(settings, allRecords, today)
                val periodicStatus = if (anchor.isPeriodic) {
                    BedsheetCycleCalculator.calculatePeriodic(anchor, settings, allRecords, today)
                } else {
                    bedsheet
                }
                val drift = DriftWarningCalculator.calculate(settings, allRecords, bedsheet, now)
                val stats = DoseStatsCalculator.calculateForAnchor(anchor, allRecords, today)

                notificationHelper.showAnchorReminder(
                    anchor = anchor,
                    kind = ReminderKind.CRITICAL_1,
                    settings = settings,
                    cycleStatus = cycle,
                    bedsheetStatus = periodicStatus,
                    driftStatus = drift,
                    hoursSinceLastTaken = stats.hoursSinceLastTaken,
                    isTest = true
                )
            }
        }
    }

    suspend fun triggerTestIntenseAlarm() {
        withContext(Dispatchers.IO) {
            syncMutex.withLock {
                val settings = settingsStore.getSettingsSnapshot()
                val today = LocalDate.now()
                val allRecords = db.getAllDesc()
                val todayDone = allRecords.filter { it.dateIso == today.toString() }.map { it.anchorType }.toSet()
                val pending = AnchorType.dailyAnchors.filter {
                    settings.scheduleFor(it).enabled && it !in todayDone
                }.ifEmpty { listOf(AnchorType.SUPPLEMENTS) }

                AlarmRingService.start(appContext, pending, isTest = true)
            }
        }
    }

    suspend fun resyncAlarms(): ScheduledReminder? = withContext(Dispatchers.IO) {
        syncMutex.withLock {
            resyncAlarmsLocked()
        }
    }

    private fun stopIntenseAlarmIfNoPendingLeftLocked(settings: UserSettings) {
        val today = LocalDate.now()
        val all = _records.value
        val todayLogged = all.filter { it.dateIso == today.toString() }.map { it.anchorType }.toSet()
        val anyStillPending = AnchorType.entries.any { anchor ->
            val enabled = settings.scheduleFor(anchor).enabled
            if (!enabled) false
            else if (anchor.isPeriodic) BedsheetCycleCalculator.calculatePeriodic(anchor, settings, all, today).needsActionToday
            else anchor !in todayLogged
        }
        if (!anyStillPending) {
            AlarmRingService.stop(appContext)
        }
    }

    private suspend fun resyncAlarmsLocked(): ScheduledReminder? {
        val settings = settingsStore.getSettingsSnapshot()
        val now = ZonedDateTime.now()
        val allRecords = db.getAllDesc()
        val snoozeMap = settingsStore.getSnoozeByAnchor()
        val lastNotifiedMap = settingsStore.getLastNotifiedByAnchor()

        val scheduled = scheduler.scheduleNext(
            settings = settings,
            records = allRecords,
            snoozeByAnchor = snoozeMap,
            lastNotifiedByAnchor = lastNotifiedMap,
            now = now
        )
        _nextReminder.value = scheduled
        return scheduled
    }
}
