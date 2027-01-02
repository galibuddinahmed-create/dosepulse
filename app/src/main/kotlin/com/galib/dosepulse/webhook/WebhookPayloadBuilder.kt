package com.galib.dosepulse.webhook

import com.galib.dosepulse.domain.BedsheetCycleCalculator
import com.galib.dosepulse.model.AnchorType
import com.galib.dosepulse.model.DoseRecord
import com.galib.dosepulse.model.DoseStatus
import com.galib.dosepulse.model.UserSettings
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

/**
 * Pure RFC-8259 UTF-8 JSON serializer for DosePulse webhook events.
 * Zero Android org.json or reflection dependency so it is 100% deterministic in JVM unit tests and R8 release builds.
 */
object WebhookPayloadBuilder {

    private val ISO_OFFSET_SEC: DateTimeFormatter = DateTimeFormatter.ISO_OFFSET_DATE_TIME

    fun stableAnchorId(anchor: AnchorType): String = anchor.dbValue.lowercase()

    fun buildAnchorEventJson(
        appVersion: String,
        event: WebhookEventType,
        anchor: AnchorType,
        forDate: LocalDate,
        settings: UserSettings,
        recordedAtMillis: Long,
        zone: ZoneId = ZoneId.systemDefault(),
        note: String = ""
    ): String {
        val scheduledTime = settings.scheduleFor(anchor).sortedTimes().first().toLocalTime()
        val scheduledZdt = ZonedDateTime.of(forDate, scheduledTime, zone).truncatedTo(ChronoUnit.SECONDS)
        val recordedZdt = Instant.ofEpochMilli(recordedAtMillis).atZone(zone).truncatedTo(ChronoUnit.SECONDS)

        return buildJsonObject(
            "app" to jsonString("dosepulse"),
            "version" to jsonString(appVersion),
            "event" to jsonString(event.wireValue),
            "anchor_id" to jsonString(stableAnchorId(anchor)),
            "anchor_name" to jsonString(anchor.title),
            "scheduled_for" to jsonString(scheduledZdt.format(ISO_OFFSET_SEC)),
            "recorded_at" to jsonString(recordedZdt.format(ISO_OFFSET_SEC)),
            "timezone" to jsonString(zone.id),
            "note" to jsonString(note)
        )
    }

    fun buildTestEventJson(
        appVersion: String,
        nowMillis: Long,
        zone: ZoneId = ZoneId.systemDefault()
    ): String {
        val nowZdt = Instant.ofEpochMilli(nowMillis).atZone(zone).truncatedTo(ChronoUnit.SECONDS)
        val iso = nowZdt.format(ISO_OFFSET_SEC)

        return buildJsonObject(
            "app" to jsonString("dosepulse"),
            "version" to jsonString(appVersion),
            "event" to jsonString(WebhookEventType.TEST.wireValue),
            "anchor_id" to jsonString("test"),
            "anchor_name" to jsonString("Webhook Connection Test"),
            "scheduled_for" to jsonString(iso),
            "recorded_at" to jsonString(iso),
            "timezone" to jsonString(zone.id),
            "note" to jsonString("")
        )
    }

    fun buildDailySummaryJson(
        appVersion: String,
        summaryDate: LocalDate,
        settings: UserSettings,
        allRecords: List<DoseRecord>,
        recordedAtMillis: Long,
        zone: ZoneId = ZoneId.systemDefault()
    ): String {
        val dateIso = summaryDate.toString()
        val recordedZdt = Instant.ofEpochMilli(recordedAtMillis).atZone(zone).truncatedTo(ChronoUnit.SECONDS)
        val dayRecords = allRecords.filter { it.dateIso == dateIso }.associateBy { it.anchorType }

        var takenTotal = 0
        var skippedTotal = 0
        var missedTotal = 0

        val anchorEntries = AnchorType.entries.map { anchor ->
            val enabled = settings.scheduleFor(anchor).enabled
            val rec = dayRecords[anchor]
            val taken = if (rec?.status == DoseStatus.TAKEN) 1 else 0
            val skipped = if (rec?.status == DoseStatus.SKIPPED) 1 else 0
            val periodic = if (anchor.isPeriodic) {
                BedsheetCycleCalculator.calculatePeriodic(anchor, settings, allRecords, summaryDate)
            } else {
                null
            }

            val status = when {
                !enabled -> "disabled"
                taken == 1 -> "taken"
                skipped == 1 -> "skipped"
                periodic != null && !periodic.isDueToday && !periodic.isOverdue -> "fresh"
                else -> "missed"
            }

            if (enabled) {
                takenTotal += taken
                skippedTotal += skipped
                if (status == "missed") missedTotal += 1
            }

            val obj = buildJsonObject(
                "anchor_name" to jsonString(anchor.title),
                "enabled" to enabled.toString(),
                "taken" to taken.toString(),
                "skipped" to skipped.toString(),
                "status" to jsonString(status)
            )
            stableAnchorId(anchor) to obj
        }

        val summaryObj = buildJsonObject(
            "taken_total" to takenTotal.toString(),
            "skipped_total" to skippedTotal.toString(),
            "missed_total" to missedTotal.toString(),
            "anchors" to buildJsonObject(*anchorEntries.toTypedArray())
        )

        return buildJsonObject(
            "app" to jsonString("dosepulse"),
            "version" to jsonString(appVersion),
            "event" to jsonString(WebhookEventType.DAILY_SUMMARY.wireValue),
            "date" to jsonString(dateIso),
            "recorded_at" to jsonString(recordedZdt.format(ISO_OFFSET_SEC)),
            "timezone" to jsonString(zone.id),
            "summary" to summaryObj
        )
    }

    private fun buildJsonObject(vararg fields: Pair<String, String>): String =
        fields.joinToString(prefix = "{", postfix = "}", separator = ",") { (k, rawVal) ->
            "${jsonString(k)}:$rawVal"
        }

    internal fun jsonString(value: String): String {
        val sb = StringBuilder(value.length + 2)
        sb.append('"')
        for (ch in value) {
            when (ch) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\b' -> sb.append("\\b")
                '\u000C' -> sb.append("\\f")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> if (ch.code < 0x20) {
                    sb.append(String.format("\\u%04x", ch.code))
                } else {
                    sb.append(ch)
                }
            }
        }
        sb.append('"')
        return sb.toString()
    }
}
