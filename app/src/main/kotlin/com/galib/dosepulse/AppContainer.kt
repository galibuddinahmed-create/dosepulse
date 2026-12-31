package com.galib.dosepulse

import android.content.Context
import com.galib.dosepulse.data.DoseDatabaseHelper
import com.galib.dosepulse.data.DoseRepository
import com.galib.dosepulse.data.SettingsStore
import com.galib.dosepulse.reminder.NotificationHelper
import com.galib.dosepulse.reminder.ReminderScheduler

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val database = DoseDatabaseHelper(appContext)
    val settingsStore = SettingsStore(appContext)
    val notificationHelper = NotificationHelper(appContext)
    val reminderScheduler = ReminderScheduler(appContext)

    val repository = DoseRepository(
        appContext = appContext,
        db = database,
        settingsStore = settingsStore,
        scheduler = reminderScheduler,
        notificationHelper = notificationHelper
    )
}
