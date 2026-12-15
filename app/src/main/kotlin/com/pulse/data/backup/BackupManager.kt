package com.pulse.data.backup

import androidx.room.withTransaction
import com.pulse.data.database.PulseDatabaseHolder
import com.pulse.data.database.toDomain
import com.pulse.data.database.toEntity
import com.pulse.domain.engine.StateMergeEngine
import com.pulse.domain.engine.UniversalBackupSnapshot
import com.pulse.domain.model.ItemCompletion
import kotlinx.coroutines.Dispatchers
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

    suspend fun importJson(inputStream: InputStream, mode: RestoreMode): Result<BackupStats> = withContext(Dispatchers.IO) {
        runCatching {
            val raw = inputStream.bufferedReader().use { it.readText() }
            val incoming = json.decodeFromString<UniversalBackupSnapshot>(raw)
            require(incoming.schemaVersion in 1..2) {
                "نسخه فایل پشتیبان (${incoming.schemaVersion}) پشتیبانی نمی‌شود."
            }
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
            finalSnapshot.toStats()
        }
    }

    private suspend fun readSnapshot(db: com.pulse.data.database.PulseDatabase): UniversalBackupSnapshot {
        val uDao = db.universalDao()
        val userDao = db.userDao()
        return UniversalBackupSnapshot(
            schemaVersion = 2,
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
        )
    }

    private fun UniversalBackupSnapshot.toStats() = BackupStats(
        subjectsCount = subjects.values.count { it.deletedAt == null },
        itemsCount = studyItems.values.count { it.deletedAt == null },
        sessionsCount = studySessions.values.count { it.deletedAt == null },
        errorCardsCount = errorCards.values.count { it.deletedAt == null },
        goalsCount = goalEvents.values.count { it.deletedAt == null },
    )
}
