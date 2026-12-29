package com.galib.dosepulse.data

import com.galib.dosepulse.domain.AshwagandhaCycleCalculator
import com.galib.dosepulse.domain.DoseStatsCalculator
import com.galib.dosepulse.domain.ReminderScheduleCalculator
import com.galib.dosepulse.model.DoseRecord
import com.galib.dosepulse.model.DoseStatus
import com.galib.dosepulse.model.ReminderKind
import com.galib.dosepulse.model.ScheduledReminder
import com.galib.dosepulse.model.UserSettings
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
    val snoozeUntilMillisFlow: Flow<Long?> = settingsStore.snoozeUntilMillisFlow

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

    suspend fun markTaken(
        date: LocalDate = LocalDate.now(),
        ashwagandhaSkippedOverride: Boolean? = null,
        note: String = ""
    ) {
        withContext(Dispatchers.IO) {
            syncMutex.withLock {
                val settings = settingsStore.getSettingsSnapshot()
                val cycle = AshwagandhaCycleCalculator.calculate(settings, date)
                val ashwaSkipped = ashwagandhaSkippedOverride ?: cycle.isOffWeek
                val record = DoseRecord(
                    dateIso = date.toString(),
                    status = DoseStatus.TAKEN,
                    loggedAtEpochMillis = System.currentTimeMillis(),
                    ashwagandhaSkipped = ashwaSkipped,
                    ashwagandhaOffWeek = cycle.isOffWeek,
                    note = note.trim()
                )
                db.upsert(record)
                _records.value = db.getAllDesc()
                if (date == LocalDate.now()) {
                    settingsStore.setSnoozeUntilMillis(null)
                    notificationHelper.dismissDoseReminder()
                }
                resyncAlarmsLocked()
            }
        }
    }

    suspend fun markSkipped(
        date: LocalDate = LocalDate.now(),
        note: String = ""
    ) {
        withContext(Dispatchers.IO) {
            syncMutex.withLock {
                val settings = settingsStore.getSettingsSnapshot()
                val cycle = AshwagandhaCycleCalculator.calculate(settings, date)
                val record = DoseRecord(
                    dateIso = date.toString(),
                    status = DoseStatus.SKIPPED,
                    loggedAtEpochMillis = System.currentTimeMillis(),
                    ashwagandhaSkipped = true,
                    ashwagandhaOffWeek = cycle.isOffWeek,
                    note = note.trim()
                )
                db.upsert(record)
                _records.value = db.getAllDesc()
                if (date == LocalDate.now()) {
                    settingsStore.setSnoozeUntilMillis(null)
                    notificationHelper.dismissDoseReminder()
                }
                resyncAlarmsLocked()
            }
        }
    }

    suspend fun updateRecord(record: DoseRecord) {
        withContext(Dispatchers.IO) {
            syncMutex.withLock {
                db.upsert(record)
                _records.value = db.getAllDesc()
                if (record.dateIso == LocalDate.now().toString()) {
                    settingsStore.setSnoozeUntilMillis(null)
                    notificationHelper.dismissDoseReminder()
                }
                resyncAlarmsLocked()
            }
        }
    }

    suspend fun deleteRecord(date: LocalDate) {
        withContext(Dispatchers.IO) {
            syncMutex.withLock {
                db.deleteByDate(date.toString())
                _records.value = db.getAllDesc()
                resyncAlarmsLocked()
            }
        }
    }

    suspend fun snoozeNow() {
        withContext(Dispatchers.IO) {
            syncMutex.withLock {
                val settings = settingsStore.getSettingsSnapshot()
                val targetMillis = ReminderScheduleCalculator.computeSnoozeTargetMillis(
                    nowEpochMillis = System.currentTimeMillis(),
                    snoozeMinutes = settings.snoozeMinutes
                )
                settingsStore.setSnoozeUntilMillis(targetMillis)
                notificationHelper.dismissDoseReminder()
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

    suspend fun handleAlarmFired(kind: ReminderKind) {
        withContext(Dispatchers.IO) {
            syncMutex.withLock {
                settingsStore.ensureInitialized()
                val settings = settingsStore.getSettingsSnapshot()
                val today = LocalDate.now()
                val allRecords = db.getAllDesc()
                _records.value = allRecords
                val todayRecord = allRecords.firstOrNull { it.dateIso == today.toString() }

                // Clear expired snooze before scheduling next reminder.
                settingsStore.setSnoozeUntilMillis(null)

                if (settings.remindersEnabled && todayRecord == null) {
                    val cycle = AshwagandhaCycleCalculator.calculate(settings, today)
                    val stats = DoseStatsCalculator.calculate(allRecords, today)
                    notificationHelper.showDoseReminder(
                        kind = kind,
                        settings = settings,
                        cycleStatus = cycle,
                        hoursSinceLastTaken = stats.hoursSinceLastTaken,
                        isTest = false
                    )
                }

                // Always schedule the next alarm (next nag, Critical Time 2, or tomorrow's Critical Time 1).
                resyncAlarmsLocked()
            }
        }
    }

    suspend fun sendTestNotification() {
        withContext(Dispatchers.IO) {
            syncMutex.withLock {
                val settings = settingsStore.getSettingsSnapshot()
                val today = LocalDate.now()
                val cycle = AshwagandhaCycleCalculator.calculate(settings, today)
                val allRecords = db.getAllDesc()
                val stats = DoseStatsCalculator.calculate(allRecords, today)
                notificationHelper.showDoseReminder(
                    kind = ReminderKind.CRITICAL_1,
                    settings = settings,
                    cycleStatus = cycle,
                    hoursSinceLastTaken = stats.hoursSinceLastTaken,
                    isTest = true
                )
            }
        }
    }

    suspend fun resyncAlarms(): ScheduledReminder? = withContext(Dispatchers.IO) {
        syncMutex.withLock {
            resyncAlarmsLocked()
        }
    }

    private suspend fun resyncAlarmsLocked(): ScheduledReminder? {
        val settings = settingsStore.getSettingsSnapshot()
        val now = ZonedDateTime.now()
        val todayIso = now.toLocalDate().toString()
        val todayRecord = db.getByDate(todayIso)
        val snoozeUntil = settingsStore.getSnoozeUntilMillis()
        val scheduled = scheduler.scheduleNext(
            settings = settings,
            todayRecord = todayRecord,
            snoozeUntilEpochMillis = snoozeUntil,
            now = now
        )
        _nextReminder.value = scheduled
        return scheduled
    }
}
