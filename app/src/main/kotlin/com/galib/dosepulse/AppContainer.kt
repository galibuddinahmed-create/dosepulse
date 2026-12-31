package com.galib.dosepulse

import android.content.Context
import com.galib.dosepulse.data.DoseDatabaseHelper
import com.galib.dosepulse.data.DoseRepository
import com.galib.dosepulse.data.SettingsStore
import com.galib.dosepulse.reminder.NotificationHelper
import com.galib.dosepulse.reminder.ReminderScheduler
import com.galib.dosepulse.webhook.SecretVault
import com.galib.dosepulse.webhook.WebhookManager

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val database = DoseDatabaseHelper(appContext)
    val settingsStore = SettingsStore(appContext)
    val notificationHelper = NotificationHelper(appContext)
    val reminderScheduler = ReminderScheduler(appContext)
    val secretVault = SecretVault(appContext)
    val webhookManager = WebhookManager(
        appContext = appContext,
        db = database,
        settingsStore = settingsStore,
        secretVault = secretVault
    )

    val repository = DoseRepository(
        appContext = appContext,
        db = database,
        settingsStore = settingsStore,
        scheduler = reminderScheduler,
        notificationHelper = notificationHelper,
        webhookManager = webhookManager
    )
}
