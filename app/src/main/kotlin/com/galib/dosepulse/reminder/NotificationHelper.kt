package com.galib.dosepulse.reminder

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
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
import com.galib.dosepulse.model.AnchorType
import com.galib.dosepulse.model.AshwagandhaCycleStatus
import com.galib.dosepulse.model.BedsheetStatus
import com.galib.dosepulse.model.DriftLevel
import com.galib.dosepulse.model.DriftWarningStatus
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

        // Silent channel sound because AlarmRingService plays the looping USAGE_ALARM audio directly
        val intenseAlarmChannel = NotificationChannel(
            CHANNEL_INTENSE_ALARM,
            context.getString(R.string.channel_intense_alarm_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.channel_intense_alarm_desc)
            setSound(null, null)
            enableVibration(false)
            setBypassDnd(true)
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
        manager.createNotificationChannel(intenseAlarmChannel)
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

    fun canUseFullScreenIntent(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.canUseFullScreenIntent()
        } else {
            true
        }
    }

    fun buildIntenseAlarmNotification(
        anchors: List<AnchorType>,
        isTest: Boolean = false
    ): Notification {
        ensureChannels()

        val alarmIntent = Intent(context, AlarmActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
            putStringArrayListExtra(
                AlarmActivity.EXTRA_ANCHOR_NAMES,
                ArrayList(anchors.map { it.dbValue })
            )
            putExtra(AlarmActivity.EXTRA_IS_TEST, isTest)
        }
        val fullScreenPending = PendingIntent.getActivity(
            context,
            REQ_FULL_SCREEN_ALARM,
            alarmIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Route Silence through BroadcastReceiver so Android 12+ never throws BackgroundServiceStartNotAllowedException.
        val stopIntent = Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_STOP_INTENSE_ALARM
        }
        val stopPending = PendingIntent.getBroadcast(
            context,
            REQ_STOP_ALARM,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val taskNames = if (anchors.isEmpty()) {
            "Unfinished daily anchors"
        } else {
            anchors.joinToString(", ") { it.shortTitle }
        }

        val title = if (isTest) {
            "DosePulse Intense Alarm Test"
        } else {
            "Unfinished Tasks Alarm (${anchors.size.coerceAtLeast(1)})"
        }
        val body = "Tap to open DosePulse and acknowledge: $taskNames"

        return NotificationCompat.Builder(context, CHANNEL_INTENSE_ALARM)
            .setSmallIcon(R.drawable.ic_notification_pill)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setContentIntent(fullScreenPending)
            .setFullScreenIntent(fullScreenPending, true)
            .addAction(0, "Open & Acknowledge", fullScreenPending)
            .addAction(0, "Silence", stopPending)
            .build()
    }

    @SuppressLint("MissingPermission")
    fun showAnchorReminder(
        anchor: AnchorType,
        kind: ReminderKind,
        settings: UserSettings,
        cycleStatus: AshwagandhaCycleStatus,
        bedsheetStatus: BedsheetStatus,
        driftStatus: DriftWarningStatus,
        hoursSinceLastTaken: Double?,
        isTest: Boolean = false
    ) {
        if (!hasNotificationPermission()) return
        ensureChannels()

        val dateFmt = DateTimeFormatter.ofPattern("MMM d", Locale.getDefault())
        val todayLabel = LocalDate.now().format(dateFmt)
        val isOver24h = hoursSinceLastTaken != null && hoursSinceLastTaken >= 24.0

        val title = buildTitle(
            anchor = anchor,
            kind = kind,
            cycleStatus = cycleStatus,
            bedsheetStatus = bedsheetStatus,
            isOver24h = isOver24h,
            isTest = isTest
        )

        val (shortText, expandedLines) = buildBody(
            anchor = anchor,
            todayLabel = todayLabel,
            dateFmt = dateFmt,
            settings = settings,
            cycleStatus = cycleStatus,
            bedsheetStatus = bedsheetStatus,
            driftStatus = driftStatus,
            hoursSinceLastTaken = hoursSinceLastTaken,
            isTest = isTest
        )

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openAppPending = PendingIntent.getActivity(
            context,
            REQ_OPEN_APP + anchor.ordinal,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val donePending = buildActionPendingIntent(
            action = ReminderReceiver.ACTION_MARK_TAKEN,
            anchor = anchor,
            requestCode = anchor.requestCodeBase + 1
        )
        val skipPending = buildActionPendingIntent(
            action = ReminderReceiver.ACTION_MARK_SKIPPED,
            anchor = anchor,
            requestCode = anchor.requestCodeBase + 2
        )
        val snoozePending = buildActionPendingIntent(
            action = ReminderReceiver.ACTION_SNOOZE,
            anchor = anchor,
            requestCode = anchor.requestCodeBase + 3
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_REMINDERS)
            .setSmallIcon(R.drawable.ic_notification_pill)
            .setContentTitle(title)
            .setContentText(shortText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(expandedLines.joinToString("\n")))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setGroup(GROUP_KEY_ANCHORS)
            .setAutoCancel(false)
            .setOnlyAlertOnce(false)
            .setContentIntent(openAppPending)
            .addAction(0, anchor.doneLabel, donePending)
            .addAction(0, "Skip", skipPending)
            .addAction(0, "Snooze ${settings.snoozeMinutes}m", snoozePending)
            .build()

        NotificationManagerCompat.from(context).notify(anchor.notificationId, notification)
    }

    fun dismissAnchorReminder(anchor: AnchorType) {
        NotificationManagerCompat.from(context).cancel(anchor.notificationId)
    }

    fun dismissIntenseAlarmNotification() {
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID_INTENSE_ALARM)
    }

    private fun buildTitle(
        anchor: AnchorType,
        kind: ReminderKind,
        cycleStatus: AshwagandhaCycleStatus,
        bedsheetStatus: BedsheetStatus,
        isOver24h: Boolean,
        isTest: Boolean
    ): String {
        if (isTest) return "DosePulse Reminder Preview • ${anchor.shortTitle}"

        return when (anchor) {
            AnchorType.SUPPLEMENTS -> when {
                cycleStatus.isFirstDayOfOffWeek -> "Supplements Due • Skip Ashwagandha Week Starts!"
                cycleStatus.isOffWeek -> "Supplements Due • Skip Ashwagandha Today"
                kind == ReminderKind.CRITICAL_1 -> "Take Your Daily Supplements"
                kind.isIntenseTrigger -> "2nd Window Passed: Take Your Supplements!"
                kind == ReminderKind.SNOOZE -> "Snooze Over — Take Supplements"
                isOver24h -> "Over 24h Since Last Supplements!"
                else -> "Still Pending: Daily Supplements"
            }

            AnchorType.NASAL_SPRAY -> when {
                kind == ReminderKind.CRITICAL_1 -> "Take Your Allergy Nasal Spray"
                kind.isIntenseTrigger -> "2nd Window Passed: Allergy Nasal Spray!"
                kind == ReminderKind.SNOOZE -> "Snooze Over — Allergy Nasal Spray"
                else -> "Still Pending: Allergy Nasal Spray"
            }

            AnchorType.SHOWER -> when {
                kind == ReminderKind.CRITICAL_1 -> "Time for Your Daily Shower"
                kind.isIntenseTrigger -> "2nd Window Passed: Take a Shower!"
                kind == ReminderKind.SNOOZE -> "Snooze Over — Step Into the Shower"
                else -> "Still Pending: Daily Shower"
            }

            AnchorType.COOKING -> when {
                kind == ReminderKind.CRITICAL_1 -> "Daily Cooking Anchor"
                kind.isIntenseTrigger -> "2nd Window Passed: Daily Cooking!"
                kind == ReminderKind.SNOOZE -> "Snooze Over — Cook Something Simple"
                else -> "Still Pending: Daily Cooking"
            }

            AnchorType.HOME_MEAL -> when {
                kind == ReminderKind.CRITICAL_1 -> "Eat a Healthy Home-Cooked Meal"
                kind.isIntenseTrigger -> "2nd Window Passed: Home-Cooked Meal!"
                kind == ReminderKind.SNOOZE -> "Snooze Over — Eat a Home-Cooked Meal"
                else -> "Still Pending: Home-Cooked Meal"
            }

            AnchorType.DANDRUFF_SHAMPOO -> when {
                bedsheetStatus.daysOverdue >= 1 -> "Dandruff Shampoo Overdue (${bedsheetStatus.daysOverdue}d)"
                kind == ReminderKind.SNOOZE -> "Snooze Over — Use Dandruff Shampoo"
                kind.isIntenseTrigger -> "2nd Window Passed: Dandruff Shampoo!"
                kind == ReminderKind.CONSTANT_NAG -> "Still Pending: Dandruff Shampoo"
                else -> "Every-4th-Day Reset: Use Dandruff Shampoo"
            }

            AnchorType.BEDSHEET -> when {
                bedsheetStatus.daysOverdue >= 2 -> "Bedsheet Overdue (${bedsheetStatus.daysOverdue}d) — Fresh Sheets Time"
                bedsheetStatus.daysOverdue == 1 -> "Bedsheet Change Overdue by 1 Day"
                kind == ReminderKind.SNOOZE -> "Snooze Over — Change Your Bedsheet"
                kind.isIntenseTrigger -> "2nd Window Passed: Change Bedsheet!"
                kind == ReminderKind.CONSTANT_NAG -> "Still Pending: Weekly Bedsheet Change"
                else -> "Weekly Reset: Change Your Bedsheet"
            }
        }
    }

    private fun buildBody(
        anchor: AnchorType,
        todayLabel: String,
        dateFmt: DateTimeFormatter,
        settings: UserSettings,
        cycleStatus: AshwagandhaCycleStatus,
        bedsheetStatus: BedsheetStatus,
        driftStatus: DriftWarningStatus,
        hoursSinceLastTaken: Double?,
        isTest: Boolean
    ): Pair<String, List<String>> {
        val lines = mutableListOf<String>()
        val shortText: String

        when (anchor) {
            AnchorType.SUPPLEMENTS -> {
                val stack = settings.supplementStackLabel.ifBlank { "Your daily supplements" }
                lines += "$todayLabel • $stack"
                if (cycleStatus.enabled) {
                    if (cycleStatus.isOffWeek) {
                        lines += "Skip Ashwagandha today (Off-week Day ${cycleStatus.dayInPhase}/${cycleStatus.totalDaysInPhase}, through ${cycleStatus.currentPhaseEndDate.format(dateFmt)})."
                    } else if (cycleStatus.isFirstDayBackOn) {
                        lines += "Ashwagandha is back ON today (new ${cycleStatus.onWeeks}-week cycle)."
                    }
                }
                if (hoursSinceLastTaken != null && hoursSinceLastTaken >= 24.0) {
                    lines += String.format(Locale.US, "%.1f hours since last taken.", hoursSinceLastTaken)
                }
                shortText = if (cycleStatus.isOffWeek) {
                    "Skip Ashwagandha (Day ${cycleStatus.dayInPhase}/${cycleStatus.totalDaysInPhase}) • Tap ${anchor.doneLabel} or Skip"
                } else {
                    "Protect your baseline • Tap ${anchor.doneLabel} or Skip"
                }
            }

            AnchorType.NASAL_SPRAY -> {
                lines += "$todayLabel • Daily Allergy Nasal Spray"
                lines += "Takes 10 seconds — keep allergies and congestion from draining your sleep and mood."
                shortText = "Quick 10-second dose • Tap ${anchor.doneLabel} or Skip"
            }

            AnchorType.SHOWER -> {
                lines += "$todayLabel • Daily Shower Anchor"
                lines += "Even a quick 3-minute warm shower breaks inertia and lowers anxiety."
                shortText = "Even a 3-minute shower counts • Tap ${anchor.doneLabel} or Skip"
            }

            AnchorType.COOKING -> {
                lines += "$todayLabel • Daily Cooking Anchor"
                lines += "Cook something simple at home today — eggs, stir-fry, pasta, anything real."
                shortText = "Keep it simple and cook at home • Tap ${anchor.doneLabel} or Skip"
            }

            AnchorType.HOME_MEAL -> {
                lines += "$todayLabel • Healthy Home-Cooked Meal Anchor"
                lines += "Feed yourself one nourishing home-cooked meal today — low blood sugar fuels anxiety."
                shortText = "One healthy home-cooked meal today • Tap ${anchor.doneLabel} or Skip"
            }

            AnchorType.DANDRUFF_SHAMPOO -> {
                lines += "$todayLabel • Dandruff Shampoo (Every ${settings.dandruffShampooIntervalDays}d)"
                lines += if (bedsheetStatus.daysOverdue > 0) {
                    "Overdue by ${bedsheetStatus.daysOverdue} day${if (bedsheetStatus.daysOverdue == 1) "" else "s"} — use it in your next shower."
                } else {
                    "Scheduled every ${settings.dandruffShampooIntervalDays} days — pair it with today's shower."
                }
                shortText = if (bedsheetStatus.daysOverdue > 0) {
                    "Overdue by ${bedsheetStatus.daysOverdue}d • Tap ${anchor.doneLabel} or Skip"
                } else {
                    "Due today (every ${settings.dandruffShampooIntervalDays}d) • Tap ${anchor.doneLabel} or Skip"
                }
            }

            AnchorType.BEDSHEET -> {
                lines += "$todayLabel • Weekly Bedsheet Reset"
                lines += if (bedsheetStatus.daysOverdue > 0) {
                    "Overdue by ${bedsheetStatus.daysOverdue} day${if (bedsheetStatus.daysOverdue == 1) "" else "s"}. Fresh sheets reset your space and sleep."
                } else {
                    "Weekly sheet change is due today. Fresh sheets make mornings noticeably lighter."
                }
                shortText = if (bedsheetStatus.daysOverdue > 0) {
                    "Overdue by ${bedsheetStatus.daysOverdue}d • Tap ${anchor.doneLabel} or Skip"
                } else {
                    "Weekly sheet reset due • Tap ${anchor.doneLabel} or Skip"
                }
            }
        }

        if (driftStatus.level == DriftLevel.SLIP_ALERT && !isTest) {
            lines += "Slip warning active (${driftStatus.signals.size} signals) — start with this one small win."
        }

        if (settings.constantNagEnabled && !isTest) {
            lines += "Will keep nudging until marked Done or Skipped."
        }

        return shortText to lines
    }

    private fun buildActionPendingIntent(
        action: String,
        anchor: AnchorType,
        requestCode: Int
    ): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            this.action = action
            putExtra(ReminderReceiver.EXTRA_ANCHOR_TYPE, anchor.dbValue)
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
        const val CHANNEL_INTENSE_ALARM = "dose_intense_alarm"
        const val CHANNEL_CYCLE = "ashwagandha_cycle"
        const val NOTIFICATION_ID_INTENSE_ALARM = 4200

        private const val GROUP_KEY_ANCHORS = "com.galib.dosepulse.ANCHOR_REMINDERS"
        private const val REQ_OPEN_APP = 3001
        private const val REQ_FULL_SCREEN_ALARM = 3201
        private const val REQ_STOP_ALARM = 3202
    }
}
