package com.pulse.data.preferences

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "pulse_prefs")

data class PulseSettings(
    val workerBaseUrl: String = "https://pulse-study-private.pages.dev",
    val sessionCookie: String = "",
    val lastSyncRev: Int = 0,
    val lastSyncAt: Long = 0L,
    val darkMode: String = "system", // system | light | dark
    val oledBlack: Boolean = false,
    val dynamicColor: Boolean = false, // Pastel M3 default
    val calmMotion: Boolean = false,
    val floorShieldDefault: Boolean = false,
    val reminderHour: Int = 21,
)

class PulsePreferences(private val context: Context) {
    private object Keys {
        val WORKER_BASE_URL = stringPreferencesKey("worker_base_url")
        val SESSION_COOKIE = stringPreferencesKey("session_cookie")
        val LAST_SYNC_REV = intPreferencesKey("last_sync_rev")
        val LAST_SYNC_AT = longPreferencesKey("last_sync_at")
        val DARK_MODE = stringPreferencesKey("dark_mode")
        val OLED_BLACK = booleanPreferencesKey("oled_black")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val CALM_MOTION = booleanPreferencesKey("calm_motion")
        val FLOOR_SHIELD = booleanPreferencesKey("floor_shield")
        val REMINDER_HOUR = intPreferencesKey("reminder_hour")
    }

    val settings: Flow<PulseSettings> = context.dataStore.data.map { prefs ->
        PulseSettings(
            workerBaseUrl = prefs[Keys.WORKER_BASE_URL] ?: "https://pulse-study-private.pages.dev",
            sessionCookie = prefs[Keys.SESSION_COOKIE] ?: "",
            lastSyncRev = prefs[Keys.LAST_SYNC_REV] ?: 0,
            lastSyncAt = prefs[Keys.LAST_SYNC_AT] ?: 0L,
            darkMode = prefs[Keys.DARK_MODE] ?: "system",
            oledBlack = prefs[Keys.OLED_BLACK] ?: false,
            dynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: false,
            calmMotion = prefs[Keys.CALM_MOTION] ?: false,
            floorShieldDefault = prefs[Keys.FLOOR_SHIELD] ?: false,
            reminderHour = prefs[Keys.REMINDER_HOUR] ?: 21,
        )
    }

    suspend fun updateSession(baseUrl: String, cookie: String) {
        context.dataStore.edit {
            it[Keys.WORKER_BASE_URL] = baseUrl.trimEnd('/')
            it[Keys.SESSION_COOKIE] = cookie
        }
    }

    suspend fun updateSyncMeta(rev: Int, atMs: Long) {
        context.dataStore.edit {
            it[Keys.LAST_SYNC_REV] = rev
            it[Keys.LAST_SYNC_AT] = atMs
        }
    }

    suspend fun setCalmMotion(enabled: Boolean) {
        context.dataStore.edit { it[Keys.CALM_MOTION] = enabled }
    }

    suspend fun setOledBlack(enabled: Boolean) {
        context.dataStore.edit { it[Keys.OLED_BLACK] = enabled }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DYNAMIC_COLOR] = enabled }
    }

    suspend fun setDarkMode(mode: String) {
        context.dataStore.edit { it[Keys.DARK_MODE] = mode }
    }
}
