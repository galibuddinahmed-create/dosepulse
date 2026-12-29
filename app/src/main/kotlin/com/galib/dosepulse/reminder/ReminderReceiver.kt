package com.galib.dosepulse.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.galib.dosepulse.DosePulseApp
import com.galib.dosepulse.model.ReminderKind
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val app = context.applicationContext as? DosePulseApp ?: return
        val repository = app.container.repository
        val pendingResult = goAsync()

        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                when (action) {
                    ACTION_REMINDER_TRIGGER -> {
                        val kind = ReminderKind.fromWireValue(
                            intent.getStringExtra(EXTRA_REMINDER_KIND)
                        )
                        repository.handleAlarmFired(kind)
                    }
                    ACTION_MARK_TAKEN -> {
                        repository.markTaken()
                    }
                    ACTION_MARK_SKIPPED -> {
                        repository.markSkipped(note = "Skipped from notification")
                    }
                    ACTION_SNOOZE -> {
                        repository.snoozeNow()
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_REMINDER_TRIGGER = "com.galib.dosepulse.action.REMINDER_TRIGGER"
        const val ACTION_MARK_TAKEN = "com.galib.dosepulse.action.MARK_TAKEN"
        const val ACTION_MARK_SKIPPED = "com.galib.dosepulse.action.MARK_SKIPPED"
        const val ACTION_SNOOZE = "com.galib.dosepulse.action.SNOOZE"

        const val EXTRA_REMINDER_KIND = "extra_reminder_kind"
        const val EXTRA_FOR_DATE = "extra_for_date"
    }
}
