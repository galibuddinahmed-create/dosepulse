# DosePulse ProGuard / R8 Full Mode Rules
-keepattributes *Annotation*
-keepattributes Signature

# Keep Application, Receivers, Services, and Activities referenced in AndroidManifest.xml
-keep public class com.galib.dosepulse.DosePulseApp {
    <init>();
    *;
}
-keep public class com.galib.dosepulse.reminder.** extends android.content.BroadcastReceiver {
    <init>();
    *;
}
-keep public class com.galib.dosepulse.reminder.** extends android.app.Service {
    <init>();
    *;
}
-keep public class com.galib.dosepulse.reminder.** extends android.app.Activity {
    <init>();
    *;
}

# WorkManager + internal Room WorkDatabase_Impl (R8 full mode strips reflective constructors without explicit members)
-keep class * extends androidx.room.RoomDatabase {
    <init>(...);
    *;
}
-keep class androidx.work.impl.WorkDatabase {
    <init>(...);
    *;
}
-keep class androidx.work.impl.WorkDatabase_Impl {
    <init>();
    *;
}
-keep class androidx.work.WorkerParameters {
    *;
}
-keep class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
    *;
}
-keep class * extends androidx.work.InputMerger {
    public <init>();
    *;
}
-keep class * implements androidx.startup.Initializer {
    public <init>();
    *;
}
