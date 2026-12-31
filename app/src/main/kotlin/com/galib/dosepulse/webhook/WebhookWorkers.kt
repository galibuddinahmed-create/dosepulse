package com.galib.dosepulse.webhook

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.galib.dosepulse.DosePulseApp

class WebhookDrainWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? DosePulseApp ?: return Result.success()
        app.container.webhookManager.drainNow()
        return Result.success()
    }
}

class DailySummaryWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? DosePulseApp ?: return Result.success()
        app.container.webhookManager.checkAndEnqueueDueDailySummaries()
        return Result.success()
    }
}
