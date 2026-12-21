package com.pulse.data.backup

import android.content.Context
import androidx.room.withTransaction
import com.pulse.data.database.PulseDatabaseHolder
import com.pulse.data.database.toDomain
import com.pulse.data.database.toEntity
import com.pulse.data.preferences.PulsePreferences
import com.pulse.data.preferences.PulseSettings
import com.pulse.domain.engine.BackupPreferences
import com.pulse.domain.engine.StateMergeEngine
import com.pulse.domain.engine.UniversalBackupSnapshot
import com.pulse.system.StudyReminderScheduler
import com.pulse.widget.PulseWidgetUpdater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.InputStream
import java.io.OutputStream

enum class RestoreMode {
    MERGE_LWW,
    REPLACE_ALL,
}

data class BackupStats(
    val subjectsCount: Int,
    val itemsCount: Int,
    val sessionsCount: Int,
    val errorCardsCount: Int,
    val goalsCount: Int,
)

class BackupManager(
    private val dbHolder: PulseDatabaseHolder,
    private val context: Context? = null,
    private val prefs: PulsePreferences? = null,
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }

    suspend fun exportJson(outputStream: OutputStream): Result<BackupStats> = withContext(Dispatchers.IO) {
        runCatching {
            val db = dbHolder.realDb
            val snapshot = readSnapshot(db)
            val encoded = json.encodeToString(snapshot)
            outputStream.bufferedWriter().use { it.write(encoded) }
            snapshot.toStats()
        }
    }

    suspend fun previewJson(inputStream: InputStream): Result<BackupStats> = withContext(Dispatchers.IO) {
        runCatching {
            decodeValidated(inputStream).toStats()
        }
    }

    suspend fun importJson(inputStream: InputStream, mode: RestoreMode): Result<BackupStats> = withContext(Dispatchers.IO) {
        runCatching {
            val incoming = decodeValidated(inputStream)
            val db = dbHolder.realDb
            val finalSnapshot = when (mode) {
                RestoreMode.REPLACE_ALL -> incoming
                RestoreMode.MERGE_LWW -> StateMergeEngine.mergeUniversal(readSnapshot(db), incoming)
            }
            db.withTransaction {
                val uDao = db.universalDao()
                val userDao = db.userDao()
                val clear = mode == RestoreMode.REPLACE_ALL
                uDao.replaceAllForRestore(
                    subjects = finalSnapshot.subjects.values.map { it.toEntity() },
                    plans = finalSnapshot.studyPlans.values.map { it.toEntity() },
                    items = finalSnapshot.studyItems.values.map { it.toEntity() },
                    completions = finalSnapshot.itemCompletions.values.map { it.toEntity() },
                    goals = finalSnapshot.goalEvents.values.map { it.toEntity() },
                    clearExisting = clear,
                )
                userDao.replaceSyncedState(
                    overrides = finalSnapshot.dayOverrides.values.map { it.toEntity() },
                    sessions = finalSnapshot.studySessions.values.map { it.toEntity() },
                    errors = finalSnapshot.errorCards.values.map { it.toEntity() },
                    mocks = finalSnapshot.mockResults.values.map { it.toEntity() },
                    clearExisting = clear,
                )
            }
            // Restore safe non-secret preferences before reconciling external surfaces.
            incoming.preferences?.let { bp ->
                runCatching { prefs?.applyBackupPreferences(bp) }
            }
            // Reconcile external surfaces after transactional restore succeeds.
            context?.let { ctx ->
                runCatching { PulseWidgetUpdater.updateAll(ctx) }
                prefs?.let { p ->
                    runCatching {
                        val s = p.settings.first()
                        StudyReminderScheduler.sync(ctx, s.reminderEnabled, s.reminderHour, s.reminderMinute)
                    }
                }
            }
            finalSnapshot.toStats()
        }
    }

    private fun decodeValidated(inputStream: InputStream): UniversalBackupSnapshot {
        val raw = inputStream.use { stream ->
            val buffer = ByteArray(MAX_BACKUP_BYTES + 1)
            var total = 0
            while (total < buffer.size) {
                val read = stream.read(buffer, total, buffer.size - total)
                if (read <= 0) break
                total += read
            }
            require(total > 0) { "فایل پشتیبان خالیه." }
            require(total <= MAX_BACKUP_BYTES) { "حجم فایل پشتیبان بیشتر از حد مجازه." }
            String(buffer, 0, total, Charsets.UTF_8)
        }
        val incoming = json.decodeFromString<UniversalBackupSnapshot>(raw)
        require(incoming.schemaVersion in 1..3) {
            "نسخه فایل پشتیبان (${incoming.schemaVersion}) پشتیبانی نمی‌شه."
        }
        return incoming
    }

    private companion object {
        const val MAX_BACKUP_BYTES = 16 * 1024 * 1024 // 16 MB guard against OOM
    }

    private suspend fun readSnapshot(db: com.pulse.data.database.PulseDatabase): UniversalBackupSnapshot {
        val uDao = db.universalDao()
        val userDao = db.userDao()
        val exportedPrefs = prefs?.settings?.first()?.toBackupPreferences()
        return UniversalBackupSnapshot(
            schemaVersion = 3,
            exportedAt = System.currentTimeMillis(),
            subjects = uDao.getAllSubjects().associate { it.id to it.toDomain() },
            studyPlans = uDao.getAllStudyPlans().associate { it.id to it.toDomain() },
            studyItems = uDao.getAllStudyItems().associate { it.id to it.toDomain() },
            itemCompletions = uDao.getAllCompletions().associate {
                "${it.itemId}|${it.occurrenceDate}" to it.toDomain()
            },
            goalEvents = uDao.getAllGoalEvents().associate { it.id to it.toDomain() },
            dayOverrides = userDao.getAllDayOverrides().associate { it.localDate to it.toDomain() },
            studySessions = userDao.getAllStudySessions().associate { it.id to it.toDomain() },
            errorCards = userDao.getAllErrorCards().associate { it.id to it.toDomain() },
            mockResults = userDao.getAllMockResults().associate { it.id to it.toDomain() },
            preferences = exportedPrefs,
        )
    }

    private fun PulseSettings.toBackupPreferences() = BackupPreferences(
        darkMode = darkMode,
        oledBlack = oledBlack,
        dynamicColor = dynamicColor,
        calmMotion = calmMotion,
        accentPreset = accentPreset,
        soundEffectsEnabled = soundEffectsEnabled,
        ambientNoiseMode = ambientNoiseMode,
        finishBellStyle = finishBellStyle,
        floorShieldDefault = floorShieldDefault,
        reminderEnabled = reminderEnabled,
        reminderHour = reminderHour,
        reminderMinute = reminderMinute,
        enabledOccasionCategories = enabledOccasionCategories,
        reviewBoxEnabled = reviewBoxEnabled,
        fabOnRight = fabOnRight,
    )

    private fun UniversalBackupSnapshot.toStats() = BackupStats(
        subjectsCount = subjects.values.count { it.deletedAt == null },
        itemsCount = studyItems.values.count { it.deletedAt == null },
        sessionsCount = studySessions.values.count { it.deletedAt == null },
        errorCardsCount = errorCards.values.count { it.deletedAt == null },
        goalsCount = goalEvents.values.count { it.deletedAt == null },
    )
}
