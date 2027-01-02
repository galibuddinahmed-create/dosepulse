# DosePulse — Depression & Anxiety Avoidance Anchors

Personal-use, offline-first Android app built with **Jetpack Compose**, **Material 3**, and **True OLED Dark Mode (`#000000`)** to catch early depression/anxiety drift before avoidance snowballs.

## 7 Core Anti-Avoidance Anchors

1. **Daily Supplements** (`supplements`, every 24h) — 2 configurable reminder windows + configurable **Ashwagandha cycling** (default 4 weeks ON → 1 week OFF) with off-week warnings on Home and in every notification.
2. **Allergy Nasal Spray** (`nasal_spray`, every day) — 2 configurable reminder windows + constant follow-up nagging.
3. **Daily Shower** (`shower`, every day) — 2 configurable reminder windows + constant follow-up nagging.
4. **Daily Cooking** (`cooking`, every day) — 2 configurable reminder windows + constant follow-up nagging.
5. **Healthy Home-Cooked Meal** (`home_meal`, at least 1/day) — 2 configurable reminder windows + constant follow-up nagging.
6. **Dandruff Shampoo** (`dandruff_shampoo`, every 4th day) — configurable cadence (default 4 days), freshness progress bar, and daily nagging once due/overdue.
7. **Change Bedsheet** (`bedsheet`, once every week) — configurable cadence (default 7 days) and target weekday, freshness bar, and daily nagging once due/overdue.

## Key Capabilities

- **Intense Alarm Escalation After Window 2**: Between Window 1 and Window 2 (e.g., 9:00 AM–8:59 PM), DosePulse sends standard nagging notifications every `30m`. Once **Window 2** arrives (e.g., 9:00 PM) and after it, any unfinished anchor sets off a **ringing full-screen alarm** (`USAGE_ALARM` + vibration + `AlarmActivity`) using `setAlarmClock` that opens the app so you acknowledge (**Done / Skip / Snooze**) every unfinished task, repeating at a faster intense interval (default `10m`) until resolved.
- **Depression & Anxiety Drift Radar**: Detects early warning signs across all 6 anchors (skips today, multi-day gaps, overdue bedsheet, evening 0-anchor stall) and surfaces a supportive, zero-shame 1-tap **"Quick Win"** for the lowest-friction pending anchor.
- **Full SQLite Record**: Every **Done** and **Skipped** entry (with optional reasons/notes) is persisted locally (`anchor_records`), filterable by anchor and status, with a 28-day OLED heatmap and tap-to-edit history.
- **Assistant Webhook Export (Opt-In, HTTPS + HMAC-SHA256)**: Optional offline-queued webhook export so an external server/assistant can grade operator maintenance alongside trading decisions.
- **True OLED Dark Mode (`#000000`) & Material 3**: Pure black surfaces with distinct high-contrast per-anchor accents and optional Material You dynamic accents.

## Assistant Webhook

Off by default (zero network traffic when disabled). Configure under **Settings → Assistant Webhook** with an **HTTPS-only** URL and a shared secret stored hardware-encrypted via `AndroidKeyStore` (`AES-256-GCM`, excluded from cloud backup).

### Events & Headers

Every POST is UTF-8 JSON with headers:
- `Content-Type: application/json`
- `X-DosePulse-Event: <event>` (`anchor_taken`, `anchor_skipped`, `anchor_snoozed`, `daily_summary`, or `test`)
- `X-DosePulse-Signature: sha256=<hex>` where `<hex>` is lowercase `HMAC-SHA256(shared_secret, raw_json_body_bytes)`

### Anchor Event Payload

```json
{
  "app": "dosepulse",
  "version": "2.2.0",
  "event": "anchor_taken",
  "anchor_id": "supplements",
  "anchor_name": "Daily Supplements",
  "scheduled_for": "2027-01-04T08:00:00+04:00",
  "recorded_at": "2027-01-04T08:12:33+04:00",
  "timezone": "Asia/Dubai",
  "note": ""
}
```

Stable `anchor_id` values: `supplements`, `nasal_spray`, `shower`, `cooking`, `home_meal`, `dandruff_shampoo`, `bedsheet` (plus `test` for test pings).

### Daily Summary Payload (`daily_summary`)

Sent once per day at your configured local time (default `23:59`; catches up automatically on next app open if the phone was off):

```json
{
  "app": "dosepulse",
  "version": "2.2.0",
  "event": "daily_summary",
  "date": "2027-01-04",
  "recorded_at": "2027-01-04T23:59:02+04:00",
  "timezone": "Asia/Dubai",
  "summary": {
    "taken_total": 4,
    "skipped_total": 1,
    "missed_total": 0,
    "anchors": {
      "supplements": { "anchor_name": "Daily Supplements", "enabled": true, "taken": 1, "skipped": 0, "status": "taken" }
    }
  }
}
```

### Offline Queue & Retry Policy

- Events persist in SQLite (`webhook_queue`) and drain strictly in chronological order via **WorkManager** (`NetworkType.CONNECTED`).
- `2xx` = delivered & deleted; `4xx` (except `408`/`429`) = marked permanent failure & stopped (surfaced in Settings); `408`/`429`/`5xx`/network error = exponential backoff (`1m`, `5m`, `15m`, `1h`, then every `6h`, up to `50` attempts).

### Receiver Signature Verification (Python Example)

```python
import hashlib, hmac

def verify_signature(secret: str, raw_body: bytes, header: str) -> bool:
    expected = "sha256=" + hmac.new(secret.encode("utf-8"), raw_body, hashlib.sha256).hexdigest()
    return hmac.compare_digest(expected, header or "")
```

## Download

Grab the signed APK from [Releases](https://github.com/galibuddinahmed-create/dosepulse/releases).

- **Package ID:** `com.galib.dosepulse`
- **Minimum Android:** Android 8.0 (API 26)
- **Release Signing SHA-256:** `53:A7:20:D4:5C:DF:11:B2:BE:98:E9:68:00:DF:12:BC:6E:8B:88:C5:96:DE:54:3E:7E:B2:B9:AA:88:49:4F:4A`
