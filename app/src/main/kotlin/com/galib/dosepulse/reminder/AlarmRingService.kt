package com.galib.dosepulse.reminder

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.content.ContextCompat
import com.galib.dosepulse.DosePulseApp
import com.galib.dosepulse.model.AnchorType

/**
 * Foreground service that rings the system alarm audio stream (USAGE_ALARM), vibrates persistently,
 * posts a full-screen high-priority Alarm notification, and launches [AlarmActivity] so the user
 * must open the app and acknowledge unfinished tasks after Window 2.
 */
class AlarmRingService : Service() {

    private var mediaPlayer: MediaPlayer? = null
    private var vibrator: Vibrator? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private val autoStopRunnable = Runnable { stopAlarmAndSelf() }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP_ALARM) {
            stopAlarmAndSelf()
            return START_NOT_STICKY
        }

        val anchorNames = intent?.getStringArrayListExtra(EXTRA_ANCHOR_NAMES).orEmpty()
        val anchors = anchorNames.map { AnchorType.fromDbValue(it) }
        val isTest = intent?.getBooleanExtra(EXTRA_IS_TEST, false) ?: false

        val notificationHelper = (application as DosePulseApp).container.notificationHelper
        val notification = notificationHelper.buildIntenseAlarmNotification(anchors, isTest)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NotificationHelper.NOTIFICATION_ID_INTENSE_ALARM,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            )
        } else {
            startForeground(
                NotificationHelper.NOTIFICATION_ID_INTENSE_ALARM,
                notification
            )
        }

        startAlarmSoundAndVibration()

        // Also attempt direct Activity launch (supplementing setFullScreenIntent on the notification).
        runCatching {
            val activityIntent = Intent(this, AlarmActivity::class.java).apply {
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP
                )
                putStringArrayListExtra(AlarmActivity.EXTRA_ANCHOR_NAMES, ArrayList(anchorNames))
                putExtra(AlarmActivity.EXTRA_IS_TEST, isTest)
            }
            startActivity(activityIntent)
        }

        // Auto-silence after 90s so an unattended phone doesn't ring endlessly; next intense nag will re-ring.
        mainHandler.removeCallbacks(autoStopRunnable)
        mainHandler.postDelayed(autoStopRunnable, AUTO_TIMEOUT_MILLIS)

        return START_NOT_STICKY
    }

    private fun startAlarmSoundAndVibration() {
        stopAudioAndVibration()

        val alarmUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)

        if (alarmUri != null) {
            runCatching {
                val player = MediaPlayer().apply {
                    setDataSource(this@AlarmRingService, alarmUri)
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ALARM)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    isLooping = true
                    prepare()
                    start()
                }
                mediaPlayer = player
            }
        }

        runCatching {
            val vib = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                vm.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            }
            vibrator = vib
            val pattern = longArrayOf(0L, 600L, 300L, 600L, 500L)
            vib.vibrate(VibrationEffect.createWaveform(pattern, 0))
        }
    }

    private fun stopAudioAndVibration() {
        runCatching {
            mediaPlayer?.let { mp ->
                if (mp.isPlaying) mp.stop()
                mp.release()
            }
        }
        mediaPlayer = null

        runCatching { vibrator?.cancel() }
        vibrator = null
    }

    private fun stopAlarmAndSelf() {
        mainHandler.removeCallbacks(autoStopRunnable)
        stopAudioAndVibration()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        mainHandler.removeCallbacks(autoStopRunnable)
        stopAudioAndVibration()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START_ALARM = "com.galib.dosepulse.action.START_INTENSE_ALARM"
        const val ACTION_STOP_ALARM = "com.galib.dosepulse.action.STOP_INTENSE_ALARM"
        const val EXTRA_ANCHOR_NAMES = "extra_anchor_names"
        const val EXTRA_IS_TEST = "extra_is_test"
        private const val AUTO_TIMEOUT_MILLIS = 90_000L

        fun start(context: Context, anchors: List<AnchorType>, isTest: Boolean = false) {
            val intent = Intent(context, AlarmRingService::class.java).apply {
                action = ACTION_START_ALARM
                putStringArrayListExtra(
                    EXTRA_ANCHOR_NAMES,
                    ArrayList(anchors.map { it.dbValue })
                )
                putExtra(EXTRA_IS_TEST, isTest)
            }
            runCatching {
                ContextCompat.startForegroundService(context, intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, AlarmRingService::class.java).apply {
                action = ACTION_STOP_ALARM
            }
            runCatching {
                context.stopService(intent)
            }
            (context.applicationContext as? DosePulseApp)
                ?.container
                ?.notificationHelper
                ?.dismissIntenseAlarmNotification()
        }
    }
}
