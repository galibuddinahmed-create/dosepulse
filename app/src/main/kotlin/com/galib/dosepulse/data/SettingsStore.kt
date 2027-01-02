package com.galib.dosepulse.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.galib.dosepulse.model.AnchorType
import com.galib.dosepulse.model.DailyTime
import com.galib.dosepulse.model.UserSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException
import java.time.DayOfWeek
import java.time.LocalDate

private val Context.dosePulseDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "dosepulse_settings"
)

class SettingsStore(context: Context) {
    private val dataStore = context.applicationContext.dosePulseDataStore

    private object Keys {
        // Supplements (keeps exact v1 keys for seamless upgrade)
        val SUPPLEMENTS_ENABLED = booleanPreferencesKey("supplements_enabled")
        val TIME1_HOUR = intPreferencesKey("time1_hour")
        val TIME1_MINUTE = intPreferencesKey("time1_minute")
        val TIME2_HOUR = intPreferencesKey("time2_hour")
        val TIME2_MINUTE = intPreferencesKey("time2_minute")

        // Allergy Nasal Spray
        val NASAL_ENABLED = booleanPreferencesKey("nasal_enabled")
        val NASAL_T1_HOUR = intPreferencesKey("nasal_t1_hour")
        val NASAL_T1_MIN = intPreferencesKey("nasal_t1_min")
        val NASAL_T2_HOUR = intPreferencesKey("nasal_t2_hour")
        val NASAL_T2_MIN = intPreferencesKey("nasal_t2_min")

        // Daily Shower
        val SHOWER_ENABLED = booleanPreferencesKey("shower_enabled")
        val SHOWER_T1_HOUR = intPreferencesKey("shower_t1_hour")
        val SHOWER_T1_MIN = intPreferencesKey("shower_t1_min")
        val SHOWER_T2_HOUR = intPreferencesKey("shower_t2_hour")
        val SHOWER_T2_MIN = intPreferencesKey("shower_t2_min")

        // Daily Cooking
        val COOKING_ENABLED = booleanPreferencesKey("cooking_enabled")
        val COOKING_T1_HOUR = intPreferencesKey("cooking_t1_hour")
        val COOKING_T1_MIN = intPreferencesKey("cooking_t1_min")
        val COOKING_T2_HOUR = intPreferencesKey("cooking_t2_hour")
        val COOKING_T2_MIN = intPreferencesKey("cooking_t2_min")

        // Healthy Home-Cooked Meal
        val MEAL_ENABLED = booleanPreferencesKey("meal_enabled")
        val MEAL_T1_HOUR = intPreferencesKey("meal_t1_hour")
        val MEAL_T1_MIN = intPreferencesKey("meal_t1_min")
        val MEAL_T2_HOUR = intPreferencesKey("meal_t2_hour")
        val MEAL_T2_MIN = intPreferencesKey("meal_t2_min")

        // Dandruff Shampoo (every 4th day)
        val SHAMPOO_ENABLED = booleanPreferencesKey("shampoo_enabled")
        val SHAMPOO_INTERVAL_DAYS = intPreferencesKey("shampoo_interval_days")
        val SHAMPOO_T1_HOUR = intPreferencesKey("shampoo_t1_hour")
        val SHAMPOO_T1_MIN = intPreferencesKey("shampoo_t1_min")
        val SHAMPOO_T2_HOUR = intPreferencesKey("shampoo_t2_hour")
        val SHAMPOO_T2_MIN = intPreferencesKey("shampoo_t2_min")

        // Weekly Bedsheet Change
        val BEDSHEET_ENABLED = booleanPreferencesKey("bedsheet_enabled")
        val BEDSHEET_INTERVAL_DAYS = intPreferencesKey("bedsheet_interval_days")
        val BEDSHEET_TARGET_DOW = intPreferencesKey("bedsheet_target_dow")
        val BEDSHEET_T1_HOUR = intPreferencesKey("bedsheet_t1_hour")
        val BEDSHEET_T1_MIN = intPreferencesKey("bedsheet_t1_min")
        val BEDSHEET_T2_HOUR = intPreferencesKey("bedsheet_t2_hour")
        val BEDSHEET_T2_MIN = intPreferencesKey("bedsheet_t2_min")

        // Global reminders & intense Window-2 escalation
        val REMINDERS_ENABLED = booleanPreferencesKey("reminders_enabled")
        val CONSTANT_NAG_ENABLED = booleanPreferencesKey("constant_nag_enabled")
        val NAG_INTERVAL_MINUTES = intPreferencesKey("nag_interval_minutes")
        val INTENSE_ALARM_AFTER_W2 = booleanPreferencesKey("intense_alarm_after_w2")
        val INTENSE_NAG_INTERVAL_MINUTES = intPreferencesKey("intense_nag_interval_minutes")
        val SNOOZE_MINUTES = intPreferencesKey("snooze_minutes")

        // Ashwagandha cycling
        val ASHWAGANDHA_ENABLED = booleanPreferencesKey("ashwagandha_enabled")
        val ASHWAGANDHA_ON_WEEKS = intPreferencesKey("ashwagandha_on_weeks")
        val ASHWAGANDHA_OFF_WEEKS = intPreferencesKey("ashwagandha_off_weeks")
        val ASHWAGANDHA_START_ISO = stringPreferencesKey("ashwagandha_start_iso")

        // Stack & theme
        val STACK_LABEL = stringPreferencesKey("supplement_stack_label")
        val DYNAMIC_OLED_ACCENT = booleanPreferencesKey("dynamic_oled_accent")

        // Assistant Webhook Export
        val WEBHOOK_ENABLED = booleanPreferencesKey("webhook_enabled")
        val WEBHOOK_URL = stringPreferencesKey("webhook_url")
        val WEBHOOK_DAILY_SUMMARY_ENABLED = booleanPreferencesKey("webhook_daily_summary_enabled")
        val WEBHOOK_SUMMARY_HOUR = intPreferencesKey("webhook_summary_hour")
        val WEBHOOK_SUMMARY_MINUTE = intPreferencesKey("webhook_summary_minute")
        val WEBHOOK_LAST_SUCCESS_MILLIS = longPreferencesKey("webhook_last_success_millis")
        val WEBHOOK_LAST_ERROR = stringPreferencesKey("webhook_last_error")
        val WEBHOOK_LAST_SUMMARY_DATE_ISO = stringPreferencesKey("webhook_last_summary_date_iso")

        fun snoozeKey(anchor: AnchorType) = longPreferencesKey("snooze_until_${anchor.dbValue.lowercase()}")
        fun lastNotifiedKey(anchor: AnchorType) = longPreferencesKey("last_notified_${anchor.dbValue.lowercase()}")
    }

    val settingsFlow: Flow<UserSettings> = dataStore.data
        .catch { e ->
            if (e is IOException) emit(emptyPreferences()) else throw e
        }
        .map { prefs -> prefs.toUserSettings() }

    val snoozeByAnchorFlow: Flow<Map<AnchorType, Long>> = dataStore.data
        .catch { e ->
            if (e is IOException) emit(emptyPreferences()) else throw e
        }
        .map { prefs ->
            buildMap {
                for (anchor in AnchorType.entries) {
                    val v = prefs[Keys.snoozeKey(anchor)]
                    if (v != null && v > 0L) put(anchor, v)
                }
            }
        }

    val lastNotifiedByAnchorFlow: Flow<Map<AnchorType, Long>> = dataStore.data
        .catch { e ->
            if (e is IOException) emit(emptyPreferences()) else throw e
        }
        .map { prefs ->
            buildMap {
                for (anchor in AnchorType.entries) {
                    val v = prefs[Keys.lastNotifiedKey(anchor)]
                    if (v != null && v > 0L) put(anchor, v)
                }
            }
        }

    suspend fun ensureInitialized() {
        dataStore.edit { prefs ->
            if (prefs[Keys.ASHWAGANDHA_START_ISO].isNullOrBlank()) {
                prefs[Keys.ASHWAGANDHA_START_ISO] = LocalDate.now().toString()
            }
        }
    }

    suspend fun getSettingsSnapshot(): UserSettings = settingsFlow.first()

    suspend fun getSnoozeByAnchor(): Map<AnchorType, Long> = snoozeByAnchorFlow.first()

    suspend fun getLastNotifiedByAnchor(): Map<AnchorType, Long> = lastNotifiedByAnchorFlow.first()

    suspend fun setSnoozeUntilMillis(anchor: AnchorType, epochMillis: Long?) {
        dataStore.edit { prefs ->
            val key = Keys.snoozeKey(anchor)
            if (epochMillis == null || epochMillis <= 0L) {
                prefs.remove(key)
            } else {
                prefs[key] = epochMillis
            }
        }
    }

    suspend fun setLastNotifiedMillis(anchor: AnchorType, epochMillis: Long?) {
        dataStore.edit { prefs ->
            val key = Keys.lastNotifiedKey(anchor)
            if (epochMillis == null || epochMillis <= 0L) {
                prefs.remove(key)
            } else {
                prefs[key] = epochMillis
            }
        }
    }

    suspend fun getWebhookLastSuccessMillis(): Long? =
        dataStore.data.catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
            .first()[Keys.WEBHOOK_LAST_SUCCESS_MILLIS]?.takeIf { it > 0L }

    suspend fun getWebhookLastError(): String? =
        dataStore.data.catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
            .first()[Keys.WEBHOOK_LAST_ERROR]?.takeIf { it.isNotBlank() }

    suspend fun setWebhookLastSuccess(epochMillis: Long) {
        dataStore.edit { prefs ->
            prefs[Keys.WEBHOOK_LAST_SUCCESS_MILLIS] = epochMillis
            prefs.remove(Keys.WEBHOOK_LAST_ERROR)
        }
    }

    suspend fun setWebhookLastError(error: String?) {
        dataStore.edit { prefs ->
            if (error.isNullOrBlank()) {
                prefs.remove(Keys.WEBHOOK_LAST_ERROR)
            } else {
                prefs[Keys.WEBHOOK_LAST_ERROR] = error.take(240)
            }
        }
    }

    suspend fun getLastDailySummaryDateIso(): String? =
        dataStore.data.catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
            .first()[Keys.WEBHOOK_LAST_SUMMARY_DATE_ISO]?.takeIf { it.isNotBlank() }

    suspend fun setLastDailySummaryDateIso(dateIso: String) {
        dataStore.edit { prefs ->
            prefs[Keys.WEBHOOK_LAST_SUMMARY_DATE_ISO] = dateIso
        }
    }

    suspend fun updateSettings(transform: (UserSettings) -> UserSettings) {
        dataStore.edit { prefs ->
            val current = prefs.toUserSettings()
            val updated = transform(current)

            prefs[Keys.SUPPLEMENTS_ENABLED] = updated.supplementsEnabled
            prefs[Keys.TIME1_HOUR] = updated.criticalTime1.hour
            prefs[Keys.TIME1_MINUTE] = updated.criticalTime1.minute
            prefs[Keys.TIME2_HOUR] = updated.criticalTime2.hour
            prefs[Keys.TIME2_MINUTE] = updated.criticalTime2.minute

            prefs[Keys.NASAL_ENABLED] = updated.nasalSprayEnabled
            prefs[Keys.NASAL_T1_HOUR] = updated.nasalSprayTime1.hour
            prefs[Keys.NASAL_T1_MIN] = updated.nasalSprayTime1.minute
            prefs[Keys.NASAL_T2_HOUR] = updated.nasalSprayTime2.hour
            prefs[Keys.NASAL_T2_MIN] = updated.nasalSprayTime2.minute

            prefs[Keys.SHOWER_ENABLED] = updated.showerEnabled
            prefs[Keys.SHOWER_T1_HOUR] = updated.showerTime1.hour
            prefs[Keys.SHOWER_T1_MIN] = updated.showerTime1.minute
            prefs[Keys.SHOWER_T2_HOUR] = updated.showerTime2.hour
            prefs[Keys.SHOWER_T2_MIN] = updated.showerTime2.minute

            prefs[Keys.COOKING_ENABLED] = updated.cookingEnabled
            prefs[Keys.COOKING_T1_HOUR] = updated.cookingTime1.hour
            prefs[Keys.COOKING_T1_MIN] = updated.cookingTime1.minute
            prefs[Keys.COOKING_T2_HOUR] = updated.cookingTime2.hour
            prefs[Keys.COOKING_T2_MIN] = updated.cookingTime2.minute

            prefs[Keys.MEAL_ENABLED] = updated.mealEnabled
            prefs[Keys.MEAL_T1_HOUR] = updated.mealTime1.hour
            prefs[Keys.MEAL_T1_MIN] = updated.mealTime1.minute
            prefs[Keys.MEAL_T2_HOUR] = updated.mealTime2.hour
            prefs[Keys.MEAL_T2_MIN] = updated.mealTime2.minute

            prefs[Keys.SHAMPOO_ENABLED] = updated.dandruffShampooEnabled
            prefs[Keys.SHAMPOO_INTERVAL_DAYS] = updated.dandruffShampooIntervalDays.coerceIn(2, 14)
            prefs[Keys.SHAMPOO_T1_HOUR] = updated.dandruffShampooTime1.hour
            prefs[Keys.SHAMPOO_T1_MIN] = updated.dandruffShampooTime1.minute
            prefs[Keys.SHAMPOO_T2_HOUR] = updated.dandruffShampooTime2.hour
            prefs[Keys.SHAMPOO_T2_MIN] = updated.dandruffShampooTime2.minute

            prefs[Keys.BEDSHEET_ENABLED] = updated.bedsheetEnabled
            prefs[Keys.BEDSHEET_INTERVAL_DAYS] = updated.bedsheetIntervalDays.coerceIn(3, 21)
            prefs[Keys.BEDSHEET_TARGET_DOW] = updated.bedsheetTargetDayOfWeek.coerceIn(1, 7)
            prefs[Keys.BEDSHEET_T1_HOUR] = updated.bedsheetTime1.hour
            prefs[Keys.BEDSHEET_T1_MIN] = updated.bedsheetTime1.minute
            prefs[Keys.BEDSHEET_T2_HOUR] = updated.bedsheetTime2.hour
            prefs[Keys.BEDSHEET_T2_MIN] = updated.bedsheetTime2.minute

            prefs[Keys.REMINDERS_ENABLED] = updated.remindersEnabled
            prefs[Keys.CONSTANT_NAG_ENABLED] = updated.constantNagEnabled
            prefs[Keys.NAG_INTERVAL_MINUTES] = updated.nagIntervalMinutes.coerceIn(5, 240)
            prefs[Keys.INTENSE_ALARM_AFTER_W2] = updated.intenseAlarmAfterWindow2
            prefs[Keys.INTENSE_NAG_INTERVAL_MINUTES] = updated.intenseNagIntervalMinutes.coerceIn(5, 120)
            prefs[Keys.SNOOZE_MINUTES] = updated.snoozeMinutes.coerceIn(5, 180)

            prefs[Keys.ASHWAGANDHA_ENABLED] = updated.ashwagandhaEnabled
            prefs[Keys.ASHWAGANDHA_ON_WEEKS] = updated.ashwagandhaOnWeeks.coerceIn(1, 12)
            prefs[Keys.ASHWAGANDHA_OFF_WEEKS] = updated.ashwagandhaOffWeeks.coerceIn(1, 4)
            prefs[Keys.ASHWAGANDHA_START_ISO] = updated.ashwagandhaCycleStartIso

            prefs[Keys.STACK_LABEL] = updated.supplementStackLabel.trim()
            prefs[Keys.DYNAMIC_OLED_ACCENT] = updated.dynamicOledAccent

            prefs[Keys.WEBHOOK_ENABLED] = updated.webhookEnabled
            prefs[Keys.WEBHOOK_URL] = updated.webhookUrl.trim()
            prefs[Keys.WEBHOOK_DAILY_SUMMARY_ENABLED] = updated.webhookDailySummaryEnabled
            prefs[Keys.WEBHOOK_SUMMARY_HOUR] = updated.webhookDailySummaryTime.hour
            prefs[Keys.WEBHOOK_SUMMARY_MINUTE] = updated.webhookDailySummaryTime.minute
        }
    }

    private fun Preferences.toUserSettings(): UserSettings {
        fun time(hKey: Preferences.Key<Int>, mKey: Preferences.Key<Int>, defH: Int, defM: Int): DailyTime =
            DailyTime(
                hour = (this[hKey] ?: defH).coerceIn(0, 23),
                minute = (this[mKey] ?: defM).coerceIn(0, 59)
            )

        return UserSettings(
            supplementsEnabled = this[Keys.SUPPLEMENTS_ENABLED] ?: true,
            criticalTime1 = time(Keys.TIME1_HOUR, Keys.TIME1_MINUTE, 8, 0),
            criticalTime2 = time(Keys.TIME2_HOUR, Keys.TIME2_MINUTE, 20, 0),

            nasalSprayEnabled = this[Keys.NASAL_ENABLED] ?: true,
            nasalSprayTime1 = time(Keys.NASAL_T1_HOUR, Keys.NASAL_T1_MIN, 8, 30),
            nasalSprayTime2 = time(Keys.NASAL_T2_HOUR, Keys.NASAL_T2_MIN, 20, 30),

            showerEnabled = this[Keys.SHOWER_ENABLED] ?: true,
            showerTime1 = time(Keys.SHOWER_T1_HOUR, Keys.SHOWER_T1_MIN, 9, 0),
            showerTime2 = time(Keys.SHOWER_T2_HOUR, Keys.SHOWER_T2_MIN, 21, 0),

            cookingEnabled = this[Keys.COOKING_ENABLED] ?: true,
            cookingTime1 = time(Keys.COOKING_T1_HOUR, Keys.COOKING_T1_MIN, 12, 0),
            cookingTime2 = time(Keys.COOKING_T2_HOUR, Keys.COOKING_T2_MIN, 18, 30),

            mealEnabled = this[Keys.MEAL_ENABLED] ?: true,
            mealTime1 = time(Keys.MEAL_T1_HOUR, Keys.MEAL_T1_MIN, 13, 0),
            mealTime2 = time(Keys.MEAL_T2_HOUR, Keys.MEAL_T2_MIN, 19, 30),

            dandruffShampooEnabled = this[Keys.SHAMPOO_ENABLED] ?: true,
            dandruffShampooIntervalDays = (this[Keys.SHAMPOO_INTERVAL_DAYS] ?: 4).coerceIn(2, 14),
            dandruffShampooTime1 = time(Keys.SHAMPOO_T1_HOUR, Keys.SHAMPOO_T1_MIN, 9, 0),
            dandruffShampooTime2 = time(Keys.SHAMPOO_T2_HOUR, Keys.SHAMPOO_T2_MIN, 21, 0),

            bedsheetEnabled = this[Keys.BEDSHEET_ENABLED] ?: true,
            bedsheetIntervalDays = (this[Keys.BEDSHEET_INTERVAL_DAYS] ?: 7).coerceIn(3, 21),
            bedsheetTargetDayOfWeek = (this[Keys.BEDSHEET_TARGET_DOW] ?: DayOfWeek.SUNDAY.value).coerceIn(1, 7),
            bedsheetTime1 = time(Keys.BEDSHEET_T1_HOUR, Keys.BEDSHEET_T1_MIN, 11, 0),
            bedsheetTime2 = time(Keys.BEDSHEET_T2_HOUR, Keys.BEDSHEET_T2_MIN, 18, 0),

            remindersEnabled = this[Keys.REMINDERS_ENABLED] ?: true,
            constantNagEnabled = this[Keys.CONSTANT_NAG_ENABLED] ?: true,
            nagIntervalMinutes = (this[Keys.NAG_INTERVAL_MINUTES] ?: 30).coerceIn(5, 240),
            intenseAlarmAfterWindow2 = this[Keys.INTENSE_ALARM_AFTER_W2] ?: true,
            intenseNagIntervalMinutes = (this[Keys.INTENSE_NAG_INTERVAL_MINUTES] ?: 10).coerceIn(5, 120),
            snoozeMinutes = (this[Keys.SNOOZE_MINUTES] ?: 15).coerceIn(5, 180),

            ashwagandhaEnabled = this[Keys.ASHWAGANDHA_ENABLED] ?: true,
            ashwagandhaOnWeeks = (this[Keys.ASHWAGANDHA_ON_WEEKS] ?: 4).coerceIn(1, 12),
            ashwagandhaOffWeeks = (this[Keys.ASHWAGANDHA_OFF_WEEKS] ?: 1).coerceIn(1, 4),
            ashwagandhaCycleStartIso = this[Keys.ASHWAGANDHA_START_ISO] ?: LocalDate.now().toString(),

            supplementStackLabel = this[Keys.STACK_LABEL] ?: "Daily Supplements + Ashwagandha",
            dynamicOledAccent = this[Keys.DYNAMIC_OLED_ACCENT] ?: false,

            webhookEnabled = this[Keys.WEBHOOK_ENABLED] ?: false,
            webhookUrl = this[Keys.WEBHOOK_URL] ?: "",
            webhookDailySummaryEnabled = this[Keys.WEBHOOK_DAILY_SUMMARY_ENABLED] ?: true,
            webhookDailySummaryTime = time(Keys.WEBHOOK_SUMMARY_HOUR, Keys.WEBHOOK_SUMMARY_MINUTE, 23, 59)
        )
    }
}
