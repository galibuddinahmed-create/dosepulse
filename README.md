# DosePulse — Depression & Anxiety Avoidance Anchors

Personal-use, offline-first Android app built with **Jetpack Compose**, **Material 3**, and **True OLED Dark Mode (`#000000`)** to catch early depression/anxiety drift before avoidance snowballs.

## 6 Core Anti-Avoidance Anchors

1. **Daily Supplements** (every 24h) — 2 configurable reminder windows + configurable **Ashwagandha cycling** (default 4 weeks ON → 1 week OFF) with off-week warnings on Home and in every notification.
2. **Allergy Nasal Spray** (every day) — 2 configurable reminder windows + constant follow-up nagging.
3. **Daily Shower** (every day) — 2 configurable reminder windows + constant follow-up nagging.
4. **Daily Cooking** (every day) — 2 configurable reminder windows + constant follow-up nagging.
5. **Healthy Home-Cooked Meal** (at least 1/day) — 2 configurable reminder windows + constant follow-up nagging.
6. **Change Bedsheet** (once every week) — configurable cadence (default 7 days) and target weekday, freshness bar, and daily nagging once due/overdue.

## Key Capabilities

- **Intense Alarm Escalation After Window 2**: Between Window 1 and Window 2 (e.g., 9:00 AM–8:59 PM), DosePulse sends standard nagging notifications every `30m`. Once **Window 2** arrives (e.g., 9:00 PM) and after it, any unfinished anchor sets off a **ringing full-screen alarm** (`USAGE_ALARM` + vibration + `AlarmActivity`) using `setAlarmClock` that opens the app so you acknowledge (**Done / Skip / Snooze**) every unfinished task, repeating at a faster intense interval (default `10m`) until resolved.
- **Depression & Anxiety Drift Radar**: Detects early warning signs across all 6 anchors (skips today, multi-day gaps, overdue bedsheet, evening 0-anchor stall) and surfaces a supportive, zero-shame 1-tap **"Quick Win"** for the lowest-friction pending anchor.
- **Full SQLite Record**: Every **Done** and **Skipped** entry (with optional reasons/notes) is persisted locally (`anchor_records`), filterable by anchor and status, with a 28-day OLED heatmap and tap-to-edit history.
- **True OLED Dark Mode (`#000000`) & Material 3**: Pure black surfaces with distinct high-contrast per-anchor accents and optional Material You dynamic accents.

## Download

Grab the signed APK from [Releases](https://github.com/galibuddinahmed-create/dosepulse/releases).

- **Package ID:** `com.galib.dosepulse`
- **Minimum Android:** Android 8.0 (API 26)
- **Release Signing SHA-256:** `53:A7:20:D4:5C:DF:11:B2:BE:98:E9:68:00:DF:12:BC:6E:8B:88:C5:96:DE:54:3E:7E:B2:B9:AA:88:49:4F:4A`
