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
import com.galib.dosepulse.model.DailyTime
import com.galib.dosepulse.model.UserSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException
import java.time.LocalDate

private val Context.dosePulseDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "dosepulse_settings"
)

class SettingsStore(context: Context) {
    private val dataStore = context.applicationContext.dosePulseDataStore

    private object Keys {
        val TIME1_HOUR = intPreferencesKey("time1_hour")
        val TIME1_MINUTE = intPreferencesKey("time1_minute")
        val TIME2_HOUR = intPreferencesKey("time2_hour")
        val TIME2_MINUTE = intPreferencesKey("time2_minute")
        val REMINDERS_ENABLED = booleanPreferencesKey("reminders_enabled")
        val CONSTANT_NAG_ENABLED = booleanPreferencesKey("constant_nag_enabled")
        val NAG_INTERVAL_MINUTES = intPreferencesKey("nag_interval_minutes")
        val SNOOZE_MINUTES = intPreferencesKey("snooze_minutes")
        val ASHWAGANDHA_ENABLED = booleanPreferencesKey("ashwagandha_enabled")
        val ASHWAGANDHA_ON_WEEKS = intPreferencesKey("ashwagandha_on_weeks")
        val ASHWAGANDHA_OFF_WEEKS = intPreferencesKey("ashwagandha_off_weeks")
        val ASHWAGANDHA_START_ISO = stringPreferencesKey("ashwagandha_start_iso")
        val STACK_LABEL = stringPreferencesKey("supplement_stack_label")
        val DYNAMIC_OLED_ACCENT = booleanPreferencesKey("dynamic_oled_accent")
        val SNOOZE_UNTIL_MILLIS = longPreferencesKey("snooze_until_millis")
    }

    val settingsFlow: Flow<UserSettings> = dataStore.data
        .catch { e ->
            if (e is IOException) emit(emptyPreferences()) else throw e
        }
        .map { prefs -> prefs.toUserSettings() }

    val snoozeUntilMillisFlow: Flow<Long?> = dataStore.data
        .catch { e ->
            if (e is IOException) emit(emptyPreferences()) else throw e
        }
        .map { prefs -> prefs[Keys.SNOOZE_UNTIL_MILLIS]?.takeIf { it > 0L } }

    /**
     * Anchors the Ashwagandha cycle start date on first launch so it stays fixed across days
     * instead of sliding forward every midnight.
     */
    suspend fun ensureInitialized() {
        dataStore.edit { prefs ->
            if (prefs[Keys.ASHWAGANDHA_START_ISO].isNullOrBlank()) {
                prefs[Keys.ASHWAGANDHA_START_ISO] = LocalDate.now().toString()
            }
        }
    }

    suspend fun getSettingsSnapshot(): UserSettings = settingsFlow.first()

    suspend fun getSnoozeUntilMillis(): Long? = snoozeUntilMillisFlow.first()

    suspend fun setSnoozeUntilMillis(epochMillis: Long?) {
        dataStore.edit { prefs ->
            if (epochMillis == null || epochMillis <= 0L) {
                prefs.remove(Keys.SNOOZE_UNTIL_MILLIS)
            } else {
                prefs[Keys.SNOOZE_UNTIL_MILLIS] = epochMillis
            }
        }
    }

    suspend fun updateSettings(transform: (UserSettings) -> UserSettings) {
        dataStore.edit { prefs ->
            val current = prefs.toUserSettings()
            val updated = transform(current)
            prefs[Keys.TIME1_HOUR] = updated.criticalTime1.hour
            prefs[Keys.TIME1_MINUTE] = updated.criticalTime1.minute
            prefs[Keys.TIME2_HOUR] = updated.criticalTime2.hour
            prefs[Keys.TIME2_MINUTE] = updated.criticalTime2.minute
            prefs[Keys.REMINDERS_ENABLED] = updated.remindersEnabled
            prefs[Keys.CONSTANT_NAG_ENABLED] = updated.constantNagEnabled
            prefs[Keys.NAG_INTERVAL_MINUTES] = updated.nagIntervalMinutes.coerceIn(5, 240)
            prefs[Keys.SNOOZE_MINUTES] = updated.snoozeMinutes.coerceIn(5, 180)
            prefs[Keys.ASHWAGANDHA_ENABLED] = updated.ashwagandhaEnabled
            prefs[Keys.ASHWAGANDHA_ON_WEEKS] = updated.ashwagandhaOnWeeks.coerceIn(1, 12)
            prefs[Keys.ASHWAGANDHA_OFF_WEEKS] = updated.ashwagandhaOffWeeks.coerceIn(1, 4)
            prefs[Keys.ASHWAGANDHA_START_ISO] = updated.ashwagandhaCycleStartIso
            prefs[Keys.STACK_LABEL] = updated.supplementStackLabel.trim()
            prefs[Keys.DYNAMIC_OLED_ACCENT] = updated.dynamicOledAccent
        }
    }

    private fun Preferences.toUserSettings(): UserSettings {
        val t1h = (this[Keys.TIME1_HOUR] ?: 8).coerceIn(0, 23)
        val t1m = (this[Keys.TIME1_MINUTE] ?: 0).coerceIn(0, 59)
        val t2h = (this[Keys.TIME2_HOUR] ?: 20).coerceIn(0, 23)
        val t2m = (this[Keys.TIME2_MINUTE] ?: 0).coerceIn(0, 59)
        return UserSettings(
            criticalTime1 = DailyTime(t1h, t1m),
            criticalTime2 = DailyTime(t2h, t2m),
            remindersEnabled = this[Keys.REMINDERS_ENABLED] ?: true,
            constantNagEnabled = this[Keys.CONSTANT_NAG_ENABLED] ?: true,
            nagIntervalMinutes = (this[Keys.NAG_INTERVAL_MINUTES] ?: 30).coerceIn(5, 240),
            snoozeMinutes = (this[Keys.SNOOZE_MINUTES] ?: 15).coerceIn(5, 180),
            ashwagandhaEnabled = this[Keys.ASHWAGANDHA_ENABLED] ?: true,
            ashwagandhaOnWeeks = (this[Keys.ASHWAGANDHA_ON_WEEKS] ?: 4).coerceIn(1, 12),
            ashwagandhaOffWeeks = (this[Keys.ASHWAGANDHA_OFF_WEEKS] ?: 1).coerceIn(1, 4),
            ashwagandhaCycleStartIso = this[Keys.ASHWAGANDHA_START_ISO] ?: LocalDate.now().toString(),
            supplementStackLabel = this[Keys.STACK_LABEL] ?: "Daily Supplements + Ashwagandha",
            dynamicOledAccent = this[Keys.DYNAMIC_OLED_ACCENT] ?: false
        )
    }
}
