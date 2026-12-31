# DosePulse ProGuard / R8 Rules
-keepattributes *Annotation*
-keepattributes Signature

# Keep Application, Receivers, Services, Activities, and Workers referenced by Android/WorkManager
-keep public class com.galib.dosepulse.DosePulseApp
-keep public class com.galib.dosepulse.reminder.** extends android.content.BroadcastReceiver
-keep public class com.galib.dosepulse.reminder.** extends android.app.Service
-keep public class com.galib.dosepulse.reminder.** extends android.app.Activity
-keep public class com.galib.dosepulse.webhook.** extends androidx.work.ListenableWorker
