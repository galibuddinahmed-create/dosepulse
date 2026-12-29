# DosePulse ProGuard / R8 Rules
-keepattributes *Annotation*
-keepattributes Signature

# Keep BroadcastReceivers and Application subclass referenced in AndroidManifest.xml
-keep public class com.galib.dosepulse.DosePulseApp
-keep public class com.galib.dosepulse.reminder.** extends android.content.BroadcastReceiver
