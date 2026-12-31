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
    private val notificationHelper: NotificationHelper
) {
    private val syncMutex = Mutex()

    private val _records = MutableStateFlow<List<DoseRecord>>(emptyList())
    val recordsFlow: StateFlow<List<DoseRecord>> = _records.asStateFlow()

    private val _nextReminder = MutableStateFlow<ScheduledReminder?>(null)
    val nextReminderFlow: StateFlow<ScheduledReminder?> = _nextReminder.asStateFlow()

    val settingsFlow: Flow<UserSettings> = settingsStore.settingsFlow
    val snoozeByAnchorFlow: Flow<Map<AnchorType, Long>> = settingsStore.snoozeByAnchorFlow
    val lastNotifiedByAnchorFlow: Flow<Map<AnchorType, Long>> = settingsStore.lastNotifiedByAnchorFlow

    suspend fun initializeAndSync() {
        withContext(Dispatchers.IO) {
            syncMutex.withLock {
                settingsStore.ensureInitialized()
                _records.value = db.getAllDesc()
                resyncAlarmsLocked()
            }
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
            syncMutex.withLock {
                val settings = settingsStore.getSettingsSnapshot()
                val isSupp = anchor == AnchorType.SUPPLEMENTS
                val cycle = if (isSupp) AshwagandhaCycleCalculator.calculate(settings, date) else null
                val ashwaOffWeek = cycle?.isOffWeek == true
                val ashwaSkipped = if (isSupp) (ashwagandhaSkippedOverride ?: ashwaOffWeek) else false

                val record = DoseRecord(
                    dateIso = date.toString(),
                    anchorType = anchor,
                    status = DoseStatus.TAKEN,
                    loggedAtEpochMillis = System.currentTimeMillis(),
                    ashwagandhaSkipped = ashwaSkipped,
                    ashwagandhaOffWeek = ashwaOffWeek,
                    note = note.trim()
                )
                db.upsert(record)
                _records.value = db.getAllDesc()

                if (date == LocalDate.now() || anchor.isWeekly) {
                    settingsStore.setSnoozeUntilMillis(anchor, null)
                    notificationHelper.dismissAnchorReminder(anchor)
                }
                stopIntenseAlarmIfNoPendingLeftLocked(settings)
                resyncAlarmsLocked()
            }
        }
    }

    suspend fun markSkipped(
        anchor: AnchorType,
        date: LocalDate = LocalDate.now(),
        note: String = ""
    ) {
        withContext(Dispatchers.IO) {
            syncMutex.withLock {
                val settings = settingsStore.getSettingsSnapshot()
                val isSupp = anchor == AnchorType.SUPPLEMENTS
                val cycle = if (isSupp) AshwagandhaCycleCalculator.calculate(settings, date) else null

                val record = DoseRecord(
                    dateIso = date.toString(),
                    anchorType = anchor,
                    status = DoseStatus.SKIPPED,
                    loggedAtEpochMillis = System.currentTimeMillis(),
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
                stopIntenseAlarmIfNoPendingLeftLocked(settings)
                resyncAlarmsLocked()
            }
        }
    }

    suspend fun updateRecord(record: DoseRecord) {
        withContext(Dispatchers.IO) {
            syncMutex.withLock {
                val settings = settingsStore.getSettingsSnapshot()
                db.upsert(record)
                _records.value = db.getAllDesc()
                if (record.dateIso == LocalDate.now().toString() || record.anchorType.isWeekly) {
                    settingsStore.setSnoozeUntilMillis(record.anchorType, null)
                    notificationHelper.dismissAnchorReminder(record.anchorType)
                }
                stopIntenseAlarmIfNoPendingLeftLocked(settings)
                resyncAlarmsLocked()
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
            syncMutex.withLock {
                val settings = settingsStore.getSettingsSnapshot()
                val minutes = minutesOverride ?: settings.snoozeMinutes
                val targetMillis = ReminderScheduleCalculator.computeSnoozeTargetMillis(
                    nowEpochMillis = System.currentTimeMillis(),
                    snoozeMinutes = minutes
                )
                for (anchor in anchors) {
                    settingsStore.setSnoozeUntilMillis(anchor, targetMillis)
                    notificationHelper.dismissAnchorReminder(anchor)
                }
                AlarmRingService.stop(appContext)
                resyncAlarmsLocked()
            }
        }
    }

    suspend fun updateSettings(transform: (UserSettings) -> UserSettings) {
        withContext(Dispatchers.IO) {
            syncMutex.withLock {
                settingsStore.updateSettings(transform)
                resyncAlarmsLocked()
            }
        }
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
                    notificationHelper.showAnchorReminder(
                        anchor = anchor,
                        kind = kind,
                        settings = settings,
                        cycleStatus = cycle,
                        bedsheetStatus = bedsheet,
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
                val drift = DriftWarningCalculator.calculate(settings, allRecords, bedsheet, now)
                val stats = DoseStatsCalculator.calculateForAnchor(anchor, allRecords, today)

                notificationHelper.showAnchorReminder(
                    anchor = anchor,
                    kind = ReminderKind.CRITICAL_1,
                    settings = settings,
                    cycleStatus = cycle,
                    bedsheetStatus = bedsheet,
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
        val bedsheet = BedsheetCycleCalculator.calculate(settings, all, today)
        val anyStillPending = AnchorType.entries.any { anchor ->
            val enabled = settings.scheduleFor(anchor).enabled
            if (!enabled) false
            else if (anchor.isWeekly) bedsheet.needsActionToday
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
