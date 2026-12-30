# DosePulse — Depression & Anxiety Avoidance Anchors

Personal-use, offline-first Android app built with **Jetpack Compose**, **Material 3**, and **True OLED Dark Mode (`#000000`)** to catch early depression/anxiety drift before avoidance snowballs.

## 4 Core Anti-Avoidance Anchors

1. **Daily Supplements** (every 24h) — 2 configurable critical daily times + configurable **Ashwagandha cycling** (default 4 weeks ON → 1 week OFF) with off-week warnings on Home and in every notification.
2. **Daily Shower** (every day) — 2 configurable reminder windows + persistent follow-up nagging until done or skipped.
3. **Healthy Home-Cooked Meal** (at least 1/day) — 2 configurable reminder windows + persistent follow-up nagging until done or skipped.
4. **Change Bedsheet** (once every week) — configurable cadence (default 7 days) and target day of week, with a 7-day freshness bar and daily nagging once due/overdue.

## Key Capabilities

- **Depression & Anxiety Drift Radar**: Detects early warning signals across all 4 anchors (skips today, multi-day gaps, overdue bedsheet, evening 0-anchor stall) and surfaces a supportive, zero-shame 1-tap **"Quick Win"** for the lowest-friction pending anchor.
- **Independent Constant Nagging**: Each pending anchor tracks its own follow-up cadence (`15m / 30m / 45m / 60m` or off) with individual actionable notifications (**Done / Skip / Snooze**) so completing one anchor never silences another.
- **Full SQLite Record**: Every **Done** and **Skipped** entry (with optional reasons/notes) is persisted locally (`anchor_records`, safely migrated from v1 `dose_records`), filterable by anchor and status, with a 28-day OLED heatmap and tap-to-edit history.
- **True OLED Dark Mode (`#000000`) & Material 3**: Pure black surfaces with distinct high-contrast per-anchor accents (Emerald, Sky, Coral, Violet) and optional Material You dynamic accents.

## Download

Grab the signed APK from [Releases](https://github.com/galibuddinahmed-create/dosepulse/releases).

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
