package com.galib.dosepulse.webhook

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.galib.dosepulse.BuildConfig
import com.galib.dosepulse.data.DoseDatabaseHelper
import com.galib.dosepulse.data.SettingsStore
import com.galib.dosepulse.model.AnchorType
import com.galib.dosepulse.model.UserSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.Duration
import java.time.LocalDate
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

/**
 * Coordinates offline webhook queueing, encrypted secret storage, WorkManager draining,
 * and end-of-day `daily_summary` catch-up without ever blocking anchor UI or alarms.
 */
class WebhookManager(
    private val appContext: Context,
    private val db: DoseDatabaseHelper,
    private val settingsStore: SettingsStore,
    private val secretVault: SecretVault,
    transport: WebhookTransport = HttpsWebhookTransport()
) {
    private val dispatcher = WebhookDispatcher(queueStore = db, transport = transport)
    private val summaryMutex = Mutex()

    private val _runtimeStatus = MutableStateFlow(WebhookRuntimeStatus())
    val runtimeStatusFlow: StateFlow<WebhookRuntimeStatus> = _runtimeStatus.asStateFlow()

    suspend fun refreshStatus() {
        withContext(Dispatchers.IO) {
            emitStatusLocked()
        }
    }

    suspend fun onAnchorEvent(
        eventType: WebhookEventType,
        anchor: AnchorType,
        forDate: LocalDate,
        settings: UserSettings,
        recordedAtMillis: Long,
        note: String = ""
    ) {
        if (!settings.webhookEnabled) return
        withContext(Dispatchers.IO) {
            val payload = WebhookPayloadBuilder.buildAnchorEventJson(
                appVersion = BuildConfig.VERSION_NAME,
                event = eventType,
                anchor = anchor,
                forDate = forDate,
                settings = settings,
                recordedAtMillis = recordedAtMillis,
                note = note
            )
            val enqueued = dispatcher.enqueueIfEnabled(
                enabled = settings.webhookEnabled,
                url = settings.webhookUrl,
                eventType = eventType,
                payloadJson = payload,
                nowMillis = recordedAtMillis
            )
            if (enqueued) {
                scheduleDrainWork(delayMillis = 0L)
                emitStatusLocked()
            }
        }
    }

    /**
     * Checks whether any past day(s) or today (if past summaryTime) need a `daily_summary` event,
     * enqueues them with their exact dates, and schedules the next WorkManager summary trigger.
     */
    suspend fun checkAndEnqueueDueDailySummaries() {
        withContext(Dispatchers.IO) {
            summaryMutex.withLock {
                val settings = settingsStore.getSettingsSnapshot()
                if (!settings.webhookEnabled || !settings.webhookDailySummaryEnabled) {
                    cancelDailySummaryWork()
                    emitStatusLocked()
                    return@withLock
                }

                // Wait until a valid HTTPS URL is configured before advancing summary watermarks.
                if (!WebhookUrlValidator.isValid(settings.webhookUrl)) {
                    emitStatusLocked()
                    return@withLock
                }

                val now = ZonedDateTime.now()
                val today = now.toLocalDate()
                val summaryToday = ZonedDateTime.of(today, settings.webhookDailySummaryTime.toLocalTime(), now.zone)

                val lastSentIso = settingsStore.getLastDailySummaryDateIso()
                val lastSentDate = lastSentIso?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

                // On first enable, anchor watermark to yesterday so we don't backfill old pre-webhook history.
                if (lastSentDate == null) {
                    settingsStore.setLastDailySummaryDateIso(today.minusDays(1).toString())
                    scheduleNextDailySummaryWork(now, settings)
                    emitStatusLocked()
                    return@withLock
                }

                // Determine latest date eligible to summarize right now:
                // today if current time >= summary time, otherwise yesterday.
                val latestEligible = if (!now.isBefore(summaryToday)) today else today.minusDays(1)

                if (latestEligible.isAfter(lastSentDate)) {
                    val allRecords = db.getAllDesc()
                    // Cap catch-up to at most 7 missed days in case device was off for a while.
                    val startDay = maxOf(lastSentDate.plusDays(1), latestEligible.minusDays(6))
                    var cursor = startDay
                    var enqueuedAny = false
                    while (!cursor.isAfter(latestEligible)) {
                        val nowMillis = System.currentTimeMillis()
                        val payload = WebhookPayloadBuilder.buildDailySummaryJson(
                            appVersion = BuildConfig.VERSION_NAME,
                            summaryDate = cursor,
                            settings = settings,
                            allRecords = allRecords,
                            recordedAtMillis = nowMillis,
                            zone = now.zone
                        )
                        if (dispatcher.enqueueIfEnabled(
                                enabled = settings.webhookEnabled,
                                url = settings.webhookUrl,
                                eventType = WebhookEventType.DAILY_SUMMARY,
                                payloadJson = payload,
                                nowMillis = nowMillis
                            )
                        ) {
                            enqueuedAny = true
                        }
                        cursor = cursor.plusDays(1)
                    }
                    if (enqueuedAny) {
                        settingsStore.setLastDailySummaryDateIso(latestEligible.toString())
                        scheduleDrainWork(delayMillis = 0L)
                    }
                }

                scheduleNextDailySummaryWork(now, settings)
                emitStatusLocked()
            }
        }
    }

    suspend fun drainNow() {
        withContext(Dispatchers.IO) {
            val settings = settingsStore.getSettingsSnapshot()
            if (!settings.webhookEnabled) {
                cancelDrainWork()
                emitStatusLocked()
                return@withContext
            }

            val outcome = dispatcher.drainQueue(
                enabled = settings.webhookEnabled,
                url = settings.webhookUrl,
                secret = secretVault.getSecret(),
                appVersion = BuildConfig.VERSION_NAME,
                nowMillis = System.currentTimeMillis()
            )

            outcome.lastSuccessAtMillis?.let { settingsStore.setWebhookLastSuccess(it) }
            if (outcome.lastError != null) {
                settingsStore.setWebhookLastError(outcome.lastError)
            } else if (outcome.deliveredCount > 0) {
                settingsStore.setWebhookLastError(null)
            }

            outcome.nextRetryDelayMillis?.let { delayMs ->
                scheduleDrainWork(delayMillis = delayMs)
            }

            emitStatusLocked()
        }
    }

    suspend fun sendTestEvent(urlOverride: String? = null, secretOverride: String? = null): WebhookTestResult {
        return withContext(Dispatchers.IO) {
            val settings = settingsStore.getSettingsSnapshot()
            val url = (urlOverride ?: settings.webhookUrl).trim()
            val secret = secretOverride?.takeIf { it.isNotBlank() } ?: secretVault.getSecret()
            val nowMillis = System.currentTimeMillis()

            val result = dispatcher.sendTestEvent(
                url = url,
                secret = secret,
                appVersion = BuildConfig.VERSION_NAME,
                nowMillis = nowMillis
            )

            if (result.success) {
                settingsStore.setWebhookLastSuccess(nowMillis)
            } else {
                settingsStore.setWebhookLastError(result.message)
            }
            emitStatusLocked()
            result
        }
    }

    suspend fun saveSecret(secret: String) {
        withContext(Dispatchers.IO) {
            secretVault.saveSecret(secret)
            emitStatusLocked()
            val settings = settingsStore.getSettingsSnapshot()
            if (settings.webhookEnabled && db.getStats().pendingCount > 0) {
                scheduleDrainWork(delayMillis = 0L)
            }
        }
    }

    suspend fun clearSecret() {
        withContext(Dispatchers.IO) {
            secretVault.clearSecret()
            emitStatusLocked()
        }
    }

    suspend fun clearQueue() {
        withContext(Dispatchers.IO) {
            db.clearAll()
            cancelDrainWork()
            settingsStore.setWebhookLastError(null)
            emitStatusLocked()
        }
    }

    suspend fun retryFailedAndDrain() {
        withContext(Dispatchers.IO) {
            db.resetFailedToPending()
            settingsStore.setWebhookLastError(null)
            emitStatusLocked()
            val settings = settingsStore.getSettingsSnapshot()
            if (settings.webhookEnabled) {
                scheduleDrainWork(delayMillis = 0L)
            }
        }
    }

    suspend fun onSettingsUpdated(settings: UserSettings) {
        withContext(Dispatchers.IO) {
            if (!settings.webhookEnabled) {
                cancelDrainWork()
                cancelDailySummaryWork()
            } else {
                if (db.getStats().pendingCount > 0) {
                    scheduleDrainWork(delayMillis = 0L)
                }
                if (settings.webhookDailySummaryEnabled) {
                    checkAndEnqueueDueDailySummaries()
                } else {
                    cancelDailySummaryWork()
                }
            }
            emitStatusLocked()
        }
    }

    private fun scheduleDrainWork(delayMillis: Long) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val req = OneTimeWorkRequestBuilder<WebhookDrainWorker>()
            .setConstraints(constraints)
            .apply {
                if (delayMillis > 0L) {
                    setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
                }
            }
            .build()

        WorkManager.getInstance(appContext).enqueueUniqueWork(
            WORK_NAME_DRAIN,
            ExistingWorkPolicy.REPLACE,
            req
        )
    }

    private fun scheduleNextDailySummaryWork(now: ZonedDateTime, settings: UserSettings) {
        val todayTarget = ZonedDateTime.of(
            now.toLocalDate(),
            settings.webhookDailySummaryTime.toLocalTime(),
            now.zone
        )
        val nextTarget = if (todayTarget.isAfter(now.plusSeconds(30))) {
            todayTarget
        } else {
            todayTarget.plusDays(1)
        }
        val delayMs = Duration.between(now, nextTarget).toMillis().coerceAtLeast(60_000L)

        val req = OneTimeWorkRequestBuilder<DailySummaryWorker>()
            .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
            .build()

        WorkManager.getInstance(appContext).enqueueUniqueWork(
            WORK_NAME_DAILY_SUMMARY,
            ExistingWorkPolicy.REPLACE,
            req
        )
    }

    private fun cancelDrainWork() {
        runCatching { WorkManager.getInstance(appContext).cancelUniqueWork(WORK_NAME_DRAIN) }
    }

    private fun cancelDailySummaryWork() {
        runCatching { WorkManager.getInstance(appContext).cancelUniqueWork(WORK_NAME_DAILY_SUMMARY) }
    }

    private suspend fun emitStatusLocked() {
        _runtimeStatus.value = WebhookRuntimeStatus(
            lastSuccessAtMillis = settingsStore.getWebhookLastSuccessMillis(),
            lastError = settingsStore.getWebhookLastError(),
            queueStats = db.getStats(),
            hasSecretSaved = secretVault.hasSecret()
        )
    }

    companion object {
        private const val WORK_NAME_DRAIN = "dosepulse_webhook_drain"
        private const val WORK_NAME_DAILY_SUMMARY = "dosepulse_webhook_daily_summary"
    }
}
