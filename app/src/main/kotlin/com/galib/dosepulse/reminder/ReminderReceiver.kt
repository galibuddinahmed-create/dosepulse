package com.galib.dosepulse.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.galib.dosepulse.DosePulseApp
import com.galib.dosepulse.model.AnchorType
import com.galib.dosepulse.model.ReminderKind
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action == ACTION_STOP_INTENSE_ALARM) {
            AlarmRingService.stop(context.applicationContext)
            return
        }
        val app = context.applicationContext as? DosePulseApp ?: return
        val repository = app.container.repository
        val anchor = AnchorType.fromDbValue(intent.getStringExtra(EXTRA_ANCHOR_TYPE))
        val pendingResult = goAsync()

        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                when (action) {
                    ACTION_REMINDER_TRIGGER -> {
                        val kind = ReminderKind.fromWireValue(
                            intent.getStringExtra(EXTRA_REMINDER_KIND)
                        )
                        repository.handleAlarmFired(hintAnchor = anchor, hintKind = kind)
                    }
                    ACTION_MARK_TAKEN -> {
                        repository.markDone(anchor = anchor)
                    }
                    ACTION_MARK_SKIPPED -> {
                        repository.markSkipped(anchor = anchor, note = "Skipped from notification")
                    }
                    ACTION_SNOOZE -> {
                        repository.snoozeAnchor(anchor = anchor)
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
        const val ACTION_STOP_INTENSE_ALARM = "com.galib.dosepulse.action.STOP_INTENSE_ALARM_BROADCAST"

        const val EXTRA_ANCHOR_TYPE = "extra_anchor_type"
        const val EXTRA_REMINDER_KIND = "extra_reminder_kind"
        const val EXTRA_FOR_DATE = "extra_for_date"
    }
}
