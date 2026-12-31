# DosePulse ProGuard / R8 Rules
-keepattributes *Annotation*
-keepattributes Signature

# Keep Application, Receivers, Services, and Activities referenced in AndroidManifest.xml
-keep public class com.galib.dosepulse.DosePulseApp
-keep public class com.galib.dosepulse.reminder.** extends android.content.BroadcastReceiver
-keep public class com.galib.dosepulse.reminder.** extends android.app.Service
-keep public class com.galib.dosepulse.reminder.** extends android.app.Activity
