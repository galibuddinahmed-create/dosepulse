package com.galib.dosepulse.reminder

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.galib.dosepulse.MainActivity
import com.galib.dosepulse.R
import com.galib.dosepulse.model.AshwagandhaCycleStatus
import com.galib.dosepulse.model.ReminderKind
import com.galib.dosepulse.model.UserSettings
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

class NotificationHelper(private val context: Context) {

    fun ensureChannels() {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val reminderChannel = NotificationChannel(
            CHANNEL_REMINDERS,
            context.getString(R.string.channel_reminders_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.channel_reminders_desc)
            enableVibration(true)
            vibrationPattern = longArrayOf(0L, 250L, 120L, 250L)
            lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
        }

        val cycleChannel = NotificationChannel(
            CHANNEL_CYCLE,
            context.getString(R.string.channel_cycle_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.channel_cycle_desc)
            enableVibration(true)
            lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
        }

        manager.createNotificationChannel(reminderChannel)
        manager.createNotificationChannel(cycleChannel)
    }

    fun hasNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    }

    @SuppressLint("MissingPermission")
    fun showDoseReminder(
        kind: ReminderKind,
        settings: UserSettings,
        cycleStatus: AshwagandhaCycleStatus,
        hoursSinceLastTaken: Double?,
        isTest: Boolean = false
    ) {
        if (!hasNotificationPermission()) return
        ensureChannels()

        val dateFmt = DateTimeFormatter.ofPattern("MMM d", Locale.getDefault())
        val isOver24h = hoursSinceLastTaken != null && hoursSinceLastTaken >= 24.0

        val baseTitle = when {
            isTest -> "DosePulse Reminder Preview"
            cycleStatus.isFirstDayOfOffWeek -> "Supplements Due • Skip Ashwagandha Week Starts!"
            cycleStatus.isOffWeek -> "Supplements Due • Skip Ashwagandha Today"
            kind == ReminderKind.CRITICAL_1 -> "Time for Your Daily Supplements"
            kind == ReminderKind.CRITICAL_2 -> "2nd Critical Window — Take Supplements"
            kind == ReminderKind.SNOOZE -> "Snooze Ended — Take Supplements"
            kind == ReminderKind.CONSTANT_NAG && isOver24h -> "Over 24h Since Last Dose!"
            else -> "Reminder: Daily Supplements Still Pending"
        }

        val todayLabel = LocalDate.now().format(dateFmt)
        val stackLine = "$todayLabel • ${settings.supplementStackLabel.ifBlank { "Your daily supplements" }}"
        val ashwaLine = when {
            !cycleStatus.enabled -> null
            cycleStatus.isOffWeek ->
                "Skip Ashwagandha today (Off-week Day ${cycleStatus.dayInPhase}/${cycleStatus.totalDaysInPhase}, through ${cycleStatus.currentPhaseEndDate.format(dateFmt)})."
            cycleStatus.isFirstDayBackOn ->
                "Ashwagandha is back ON today (new ${cycleStatus.onWeeks}-week cycle)."
            else ->
                "Ashwagandha ON (Day ${cycleStatus.dayInPhase}/${cycleStatus.totalDaysInPhase} • next off-week ${cycleStatus.nextOffWeekStart.format(dateFmt)})."
        }

        val elapsedLine = hoursSinceLastTaken?.let { hrs ->
            if (hrs >= 24.0) {
                String.format(Locale.US, "%.1f hours since your last dose.", hrs)
            } else {
                null
            }
        }

        val nagLine = if (settings.constantNagEnabled && !isTest) {
            "Will keep reminding every ${settings.nagIntervalMinutes}m until marked Taken or Skipped."
        } else {
            null
        }

        val shortText = when {
            cycleStatus.isOffWeek -> "Skip Ashwagandha (Day ${cycleStatus.dayInPhase}/${cycleStatus.totalDaysInPhase}) • Tap Taken or Skip"
            isOver24h -> "${elapsedLine ?: "Over 24h elapsed."} Tap Taken or Skip."
            else -> "$stackLine • Tap Taken or Skip"
        }

        val expandedBody = listOfNotNull(
            stackLine,
            ashwaLine,
            elapsedLine,
            nagLine
        ).joinToString("\n")

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openAppPending = PendingIntent.getActivity(
            context,
            REQ_OPEN_APP,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val takenPending = buildActionPendingIntent(ReminderReceiver.ACTION_MARK_TAKEN, REQ_ACTION_TAKEN)
        val skipPending = buildActionPendingIntent(ReminderReceiver.ACTION_MARK_SKIPPED, REQ_ACTION_SKIPPED)
        val snoozePending = buildActionPendingIntent(ReminderReceiver.ACTION_SNOOZE, REQ_ACTION_SNOOZE)

        val notification = NotificationCompat.Builder(context, CHANNEL_REMINDERS)
            .setSmallIcon(R.drawable.ic_notification_pill)
            .setContentTitle(baseTitle)
            .setContentText(shortText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(expandedBody))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(false)
            .setOnlyAlertOnce(false)
            .setContentIntent(openAppPending)
            .addAction(0, "Taken", takenPending)
            .addAction(0, "Skip", skipPending)
            .addAction(0, "Snooze ${settings.snoozeMinutes}m", snoozePending)
            .build()

        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_REMINDER, notification)
    }

    fun dismissDoseReminder() {
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID_REMINDER)
    }

    private fun buildActionPendingIntent(action: String, requestCode: Int): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            this.action = action
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    companion object {
        const val CHANNEL_REMINDERS = "dose_reminders"
        const val CHANNEL_CYCLE = "ashwagandha_cycle"
        const val NOTIFICATION_ID_REMINDER = 4101

        private const val REQ_OPEN_APP = 3001
        private const val REQ_ACTION_TAKEN = 2001
        private const val REQ_ACTION_SKIPPED = 2002
        private const val REQ_ACTION_SNOOZE = 2003
    }
}
