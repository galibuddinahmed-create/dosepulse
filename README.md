# DosePulse

Personal-use, offline-first Android supplement reminder & tracker built with **Jetpack Compose**, **Material 3**, and **True OLED Dark Mode (`#000000`)**.

## Features

- **Once-Every-24h Supplement Reminders with 2 Critical Daily Times**
  - Configure the **2 critical times** in the day when you usually take your supplements (Material 3 `TimePicker`).
  - **Constant Follow-Up (Nag) Mode**: Keeps reminding you at a configurable interval (`15m`, `30m`, `45m`, or `60m`) after Critical Time 1 until you mark today **Taken** or **Skipped** — then automatically pauses until tomorrow's Critical Time 1.
  - **24-Hour Overdue Escalation**: Tracks exact elapsed hours since your last taken dose and escalates notifications once 24 hours have passed.
  - **Actionable Notifications**: Tap **Taken**, **Skip**, or **Snooze** directly from the notification shade without opening the app.
  - Survives reboots, time/timezone changes, and exact-alarm permission changes (`BOOT_COMPLETED`, `TIME_SET`, `TIMEZONE_CHANGED`).
- **Full Taken & Skipped Record (SQLite)**
  - Selecting **Skip** (in-app with an optional reason or directly from a notification) saves an explicit `SKIPPED` entry in your permanent Record.
  - Includes 28-day visual OLED heatmap, streak & 30-day adherence stats, filter chips (`All`, `Taken`, `Skipped`, `Ashwa Off`), past-day backfilling, and tap-to-edit entries.
- **Configurable Ashwagandha Cycling**
  - Automatically reminds you to **skip Ashwagandha for 1 week every 4 weeks** (default: 4 weeks ON → 1 week OFF, 35-day cycle).
  - Fully configurable in Settings: adjust **Weeks ON** (`1–12`), **Weeks OFF** (`1–4`), and **Cycle Start Date** (Material 3 `DatePicker`), with live preview of upcoming off-weeks.
  - During an off-week, both the **Today** screen and every **reminder notification** prominently warn you to skip Ashwagandha, and logged doses automatically tag Ashwagandha as skipped.
- **True OLED Dark Mode & Material 3**
  - Pure `#000000` background, navigation bar, and window launch theme (zero white flash).
  - High-contrast OLED semantic accents (Emerald, Amber, Rose, Sky) with an optional **Material You Dynamic Accent** toggle that preserves pure `#000000` OLED surfaces.

## Download

Grab the latest signed APK from [Releases](https://github.com/galibuddinahmed-create/dosepulse/releases).

- **Package ID:** `com.galib.dosepulse`
- **Minimum Android:** Android 8.0 (API 26)
- **Release Signing SHA-256:** `53:A7:20:D4:5C:DF:11:B2:BE:98:E9:68:00:DF:12:BC:6E:8B:88:C5:96:DE:54:3E:7E:B2:B9:AA:88:49:4F:4A`

## Building Locally

```powershell
# Run unit tests & Android Lint
.\gradlew.bat testDebugUnitTest lintDebug

# Build debug APK
.\gradlew.bat assembleDebug

# Build signed release APK (requires local gitignored keystore.properties)
.\gradlew.bat assembleRelease
```
