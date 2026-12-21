package com.pulse.data.preferences

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.pulse.BuildConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "pulse_prefs")

data class PulseSettings(
    val workerBaseUrl: String = BuildConfig.DEFAULT_WORKER_URL,
    val sessionCookie: String = "",
    val lastSyncRev: Int = 0,
    val lastSyncAt: Long = 0L,
    val darkMode: String = "system", // system | light | dark
    val oledBlack: Boolean = false,
    val dynamicColor: Boolean = false, // Pastel M3 default
    val calmMotion: Boolean = false,
    val accentPreset: String = "lavender",
    val soundEffectsEnabled: Boolean = true,
    val ambientNoiseMode: String = "off", // off | brown | white | rain | wind
    val finishBellStyle: String = "chime", // chime | bell | ping
    val floorShieldDefault: Boolean = false,
    val reminderEnabled: Boolean = false,
    val reminderHour: Int = 21,
    val reminderMinute: Int = 0,
    val isDemoMode: Boolean = false,
    val hasCompletedOnboarding: Boolean = false,
    val distractorPackages: Set<String> = DEFAULT_DISTRACTORS,
    val calendarSyncEnabled: Boolean = false,
    val selectedCalendarIds: Set<Long> = emptySet(),
    val exportCalendarId: Long? = null,
    val enabledOccasionCategories: Set<String> = DEFAULT_OCCASION_CATEGORIES,
    val reviewBoxEnabled: Boolean = false,
    val fabOnRight: Boolean = true,
) {
    companion object {
        val DEFAULT_OCCASION_CATEGORIES = setOf(
            "IRAN_NATIONAL_ANCIENT",
            "RELIGIOUS",
            "WORLD_FAMOUS",
            "ON_THIS_DAY_BIO",
        )
        val DEFAULT_DISTRACTORS = setOf(
            "com.instagram.android",
            "org.telegram.messenger",
            "com.google.android.youtube",
            "com.zhiliaoapp.musically",
            "com.twitter.android",
        )
    }
}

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
        val ACCENT_PRESET = stringPreferencesKey("accent_preset")
        val SOUND_EFFECTS = booleanPreferencesKey("sound_effects_enabled")
        val AMBIENT_NOISE = stringPreferencesKey("ambient_noise_mode")
        val FINISH_BELL_STYLE = stringPreferencesKey("finish_bell_style")
        val FLOOR_SHIELD = booleanPreferencesKey("floor_shield")
        val REMINDER_ENABLED = booleanPreferencesKey("reminder_enabled")
        val REMINDER_HOUR = intPreferencesKey("reminder_hour")
        val REMINDER_MINUTE = intPreferencesKey("reminder_minute")
        val DEMO_MODE = booleanPreferencesKey("demo_mode")
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val DISTRACTOR_PACKAGES = stringSetPreferencesKey("distractor_packages")
        val CALENDAR_SYNC_ENABLED = booleanPreferencesKey("calendar_sync_enabled")
        val SELECTED_CALENDAR_IDS = stringSetPreferencesKey("selected_calendar_ids")
        val EXPORT_CALENDAR_ID = longPreferencesKey("export_calendar_id")
        val ENABLED_OCCASION_CATEGORIES = stringSetPreferencesKey("enabled_occasion_categories")
        val REVIEW_BOX_ENABLED = booleanPreferencesKey("review_box_enabled")
        val FAB_ON_RIGHT = booleanPreferencesKey("fab_on_right")
    }

    val settings: Flow<PulseSettings> = context.dataStore.data.map { prefs ->
        PulseSettings(
            workerBaseUrl = prefs[Keys.WORKER_BASE_URL] ?: BuildConfig.DEFAULT_WORKER_URL,
            sessionCookie = prefs[Keys.SESSION_COOKIE] ?: "",
            lastSyncRev = prefs[Keys.LAST_SYNC_REV] ?: 0,
            lastSyncAt = prefs[Keys.LAST_SYNC_AT] ?: 0L,
            darkMode = prefs[Keys.DARK_MODE] ?: "system",
            oledBlack = prefs[Keys.OLED_BLACK] ?: false,
            dynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: false,
            calmMotion = prefs[Keys.CALM_MOTION] ?: false,
            accentPreset = prefs[Keys.ACCENT_PRESET] ?: "lavender",
            soundEffectsEnabled = prefs[Keys.SOUND_EFFECTS] ?: true,
            ambientNoiseMode = prefs[Keys.AMBIENT_NOISE] ?: "off",
            finishBellStyle = prefs[Keys.FINISH_BELL_STYLE] ?: "chime",
            floorShieldDefault = prefs[Keys.FLOOR_SHIELD] ?: false,
            reminderEnabled = prefs[Keys.REMINDER_ENABLED] ?: false,
            reminderHour = prefs[Keys.REMINDER_HOUR] ?: 21,
            reminderMinute = prefs[Keys.REMINDER_MINUTE] ?: 0,
            isDemoMode = prefs[Keys.DEMO_MODE] ?: false,
            hasCompletedOnboarding = prefs[Keys.ONBOARDING_DONE] ?: false,
            distractorPackages = prefs[Keys.DISTRACTOR_PACKAGES] ?: PulseSettings.DEFAULT_DISTRACTORS,
            calendarSyncEnabled = prefs[Keys.CALENDAR_SYNC_ENABLED] ?: false,
            selectedCalendarIds = prefs[Keys.SELECTED_CALENDAR_IDS]
                ?.mapNotNull { it.toLongOrNull() }
                ?.toSet()
                ?: emptySet(),
            exportCalendarId = prefs[Keys.EXPORT_CALENDAR_ID]?.takeIf { it >= 0L },
            enabledOccasionCategories = prefs[Keys.ENABLED_OCCASION_CATEGORIES] ?: PulseSettings.DEFAULT_OCCASION_CATEGORIES,
            reviewBoxEnabled = prefs[Keys.REVIEW_BOX_ENABLED] ?: false,
            fabOnRight = prefs[Keys.FAB_ON_RIGHT] ?: true,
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

    suspend fun setAccentPreset(preset: String) {
        context.dataStore.edit { it[Keys.ACCENT_PRESET] = preset }
    }

    suspend fun setSoundEffectsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SOUND_EFFECTS] = enabled }
    }

    suspend fun setAmbientNoiseMode(mode: String) {
        context.dataStore.edit { it[Keys.AMBIENT_NOISE] = mode }
    }

    suspend fun setFinishBellStyle(style: String) {
        context.dataStore.edit { it[Keys.FINISH_BELL_STYLE] = style }
    }

    suspend fun setReminderEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.REMINDER_ENABLED] = enabled }
    }

    suspend fun setReminderTime(hour: Int, minute: Int) {
        context.dataStore.edit {
            it[Keys.REMINDER_HOUR] = hour.coerceIn(0, 23)
            it[Keys.REMINDER_MINUTE] = minute.coerceIn(0, 59)
        }
    }

    suspend fun setDemoMode(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DEMO_MODE] = enabled }
    }

    suspend fun setOnboardingDone(done: Boolean = true) {
        context.dataStore.edit { it[Keys.ONBOARDING_DONE] = done }
    }

    suspend fun setDistractorPackages(packages: Set<String>) {
        context.dataStore.edit { it[Keys.DISTRACTOR_PACKAGES] = packages }
    }

    suspend fun setCalendarSyncEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.CALENDAR_SYNC_ENABLED] = enabled }
    }

    suspend fun setSelectedCalendarIds(ids: Set<Long>) {
        context.dataStore.edit { it[Keys.SELECTED_CALENDAR_IDS] = ids.map(Long::toString).toSet() }
    }

    suspend fun setExportCalendarId(id: Long?) {
        context.dataStore.edit {
            if (id == null) it.remove(Keys.EXPORT_CALENDAR_ID) else it[Keys.EXPORT_CALENDAR_ID] = id
        }
    }

    suspend fun setEnabledOccasionCategories(categories: Set<String>) {
        context.dataStore.edit { it[Keys.ENABLED_OCCASION_CATEGORIES] = categories }
    }

    suspend fun setReviewBoxEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.REVIEW_BOX_ENABLED] = enabled }
    }

    suspend fun setFabOnRight(onRight: Boolean) {
        context.dataStore.edit { it[Keys.FAB_ON_RIGHT] = onRight }
    }

    /** Restores safe, non-secret user preferences from a backup snapshot in a single edit. */
    suspend fun applyBackupPreferences(p: com.pulse.domain.engine.BackupPreferences) {
        context.dataStore.edit {
            it[Keys.DARK_MODE] = p.darkMode
            it[Keys.OLED_BLACK] = p.oledBlack
            it[Keys.DYNAMIC_COLOR] = p.dynamicColor
            it[Keys.CALM_MOTION] = p.calmMotion
            it[Keys.ACCENT_PRESET] = p.accentPreset
            it[Keys.SOUND_EFFECTS] = p.soundEffectsEnabled
            it[Keys.AMBIENT_NOISE] = p.ambientNoiseMode
            it[Keys.FINISH_BELL_STYLE] = p.finishBellStyle
            it[Keys.FLOOR_SHIELD] = p.floorShieldDefault
            it[Keys.REMINDER_ENABLED] = p.reminderEnabled
            it[Keys.REMINDER_HOUR] = p.reminderHour.coerceIn(0, 23)
            it[Keys.REMINDER_MINUTE] = p.reminderMinute.coerceIn(0, 59)
            if (p.enabledOccasionCategories.isNotEmpty()) {
                it[Keys.ENABLED_OCCASION_CATEGORIES] = p.enabledOccasionCategories
            }
            it[Keys.REVIEW_BOX_ENABLED] = p.reviewBoxEnabled
            it[Keys.FAB_ON_RIGHT] = p.fabOnRight
        }
    }
}
