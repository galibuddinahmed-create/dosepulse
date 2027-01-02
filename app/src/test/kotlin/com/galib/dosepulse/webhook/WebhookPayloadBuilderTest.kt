package com.galib.dosepulse.webhook

import com.galib.dosepulse.model.AnchorType
import com.galib.dosepulse.model.DailyTime
import com.galib.dosepulse.model.DoseRecord
import com.galib.dosepulse.model.DoseStatus
import com.galib.dosepulse.model.UserSettings
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class WebhookPayloadBuilderTest {

    private val dubai = ZoneId.of("Asia/Dubai")

    @Test
    fun anchorEventJson_includesExactSpecFieldsAndEscapesNotes() {
        val date = LocalDate.of(2027, 1, 4)
        val recordedAt = ZonedDateTime.of(2027, 1, 4, 7, 12, 33, 0, dubai).toInstant().toEpochMilli()
        val settings = UserSettings(criticalTime1 = DailyTime(7, 0))

        val json = WebhookPayloadBuilder.buildAnchorEventJson(
            appVersion = "2.2.0",
            event = WebhookEventType.ANCHOR_TAKEN,
            anchor = AnchorType.SUPPLEMENTS,
            forDate = date,
            settings = settings,
            recordedAtMillis = recordedAt,
            zone = dubai,
            note = "with \"water\"\nfast"
        )

        assertTrue(json.contains("\"app\":\"dosepulse\""))
        assertTrue(json.contains("\"version\":\"2.2.0\""))
        assertTrue(json.contains("\"event\":\"anchor_taken\""))
        assertTrue(json.contains("\"anchor_id\":\"supplements\""))
        assertTrue(json.contains("\"anchor_name\":\"Daily Supplements\""))
        assertTrue(json.contains("\"scheduled_for\":\"2027-01-04T07:00:00+04:00\""))
        assertTrue(json.contains("\"recorded_at\":\"2027-01-04T07:12:33+04:00\""))
        assertTrue(json.contains("\"timezone\":\"Asia/Dubai\""))
        assertTrue(json.contains("\"note\":\"with \\\"water\\\"\\nfast\""))
    }

    @Test
    fun dailySummaryJson_reportsPerAnchorCountsAndStatuses() {
        val date = LocalDate.of(2027, 1, 4)
        val recordedAt = ZonedDateTime.of(2027, 1, 4, 23, 59, 0, 0, dubai).toInstant().toEpochMilli()
        val records = listOf(
            DoseRecord(date.toString(), AnchorType.SUPPLEMENTS, DoseStatus.TAKEN, recordedAt - 10_000L),
            DoseRecord(date.toString(), AnchorType.SHOWER, DoseStatus.SKIPPED, recordedAt - 5_000L),
            DoseRecord(date.minusDays(2).toString(), AnchorType.DANDRUFF_SHAMPOO, DoseStatus.TAKEN, recordedAt - 172_800_000L),
            DoseRecord(date.minusDays(2).toString(), AnchorType.BEDSHEET, DoseStatus.TAKEN, recordedAt - 172_800_000L)
        )

        val json = WebhookPayloadBuilder.buildDailySummaryJson(
            appVersion = "2.3.0",
            summaryDate = date,
            settings = UserSettings(),
            allRecords = records,
            recordedAtMillis = recordedAt,
            zone = dubai
        )

        assertTrue(json.contains("\"event\":\"daily_summary\""))
        assertTrue(json.contains("\"date\":\"2027-01-04\""))
        assertTrue(json.contains("\"taken_total\":1"))
        assertTrue(json.contains("\"skipped_total\":1"))
        assertTrue(json.contains("\"missed_total\":3"))
        assertTrue(json.contains("\"dandruff_shampoo\":{\"anchor_name\":\"Dandruff Shampoo\",\"enabled\":true,\"taken\":0,\"skipped\":0,\"status\":\"fresh\"}"))
        assertTrue(json.contains("\"bedsheet\":{\"anchor_name\":\"Change Bedsheet\",\"enabled\":true,\"taken\":0,\"skipped\":0,\"status\":\"fresh\"}"))
    }
}
