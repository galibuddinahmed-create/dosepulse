package com.galib.dosepulse.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.galib.dosepulse.domain.ReminderScheduleCalculator
import com.galib.dosepulse.model.AnchorType
import com.galib.dosepulse.model.DoseRecord
import com.galib.dosepulse.model.ScheduledReminder
import com.galib.dosepulse.model.UserSettings
import java.time.ZonedDateTime

class ReminderScheduler(private val context: Context) {

    private val alarmManager: AlarmManager
        get() = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    fun canScheduleExactAlarms(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }
    }

    fun scheduleNext(
        settings: UserSettings,
        records: List<DoseRecord>,
        snoozeByAnchor: Map<AnchorType, Long> = emptyMap(),
        lastNotifiedByAnchor: Map<AnchorType, Long> = emptyMap(),
        now: ZonedDateTime = ZonedDateTime.now()
    ): ScheduledReminder? {
        cancelAll()

        val next = ReminderScheduleCalculator.computeNextAlarmAcrossAnchors(
            now = now,
            settings = settings,
            records = records,
            snoozeByAnchor = snoozeByAnchor,
            lastNotifiedByAnchor = lastNotifiedByAnchor
        ) ?: return null

        val pendingIntent = buildAlarmPendingIntent(next)
        val triggerAtMillis = next.triggerAtMillis

        try {
            if (canScheduleExactAlarms()) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
            } else {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
            }
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtMillis,
                pendingIntent
            )
        }

        return next
    }

    fun cancelAll() {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_REMINDER_TRIGGER
        }
        val existing = PendingIntent.getBroadcast(
            context,
            REQ_MAIN_ALARM,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (existing != null) {
            alarmManager.cancel(existing)
            existing.cancel()
        }
    }

    private fun buildAlarmPendingIntent(reminder: ScheduledReminder): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_REMINDER_TRIGGER
            putExtra(ReminderReceiver.EXTRA_ANCHOR_TYPE, reminder.anchorType.dbValue)
            putExtra(ReminderReceiver.EXTRA_REMINDER_KIND, reminder.kind.wireValue)
            putExtra(ReminderReceiver.EXTRA_FOR_DATE, reminder.forDate.toString())
        }
        return PendingIntent.getBroadcast(
            context,
            REQ_MAIN_ALARM,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    companion object {
        private const val REQ_MAIN_ALARM = 1001
    }
}
