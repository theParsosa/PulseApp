package com.pulse.data.sync

import kotlinx.coroutines.flow.MutableStateFlow
import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.pulse.data.database.PlanDao
import com.pulse.data.database.SyncOutboxEntity
import com.pulse.data.database.UserDao
import com.pulse.data.database.replacePlanAtomically
import com.pulse.data.database.toDomain
import com.pulse.data.database.toEntity
import com.pulse.data.network.MedofastStatusResponse
import com.pulse.data.network.PulseApiClient
import com.pulse.data.network.StatePutResult
import com.pulse.data.preferences.PulsePreferences
import com.pulse.domain.engine.Sm2Scheduler
import com.pulse.domain.engine.StateMergeEngine
import com.pulse.domain.engine.SyncSnapshot
import com.pulse.domain.model.AppError
import com.pulse.domain.model.DayOverride
import com.pulse.domain.model.ErrorCard
import com.pulse.domain.model.MockResult
import com.pulse.domain.model.PlanManifest
import com.pulse.domain.model.ReviewRating
import com.pulse.domain.model.StudySession
import com.pulse.domain.model.TaskProgress
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import java.time.LocalDate
import java.util.concurrent.TimeUnit

class PulseRepository(
    private val context: Context,
    private val planDao: PlanDao,
    private val userDao: UserDao,
    private val prefs: PulsePreferences,
    private val api: PulseApiClient,
    private val onWidgetRefresh: suspend (Context) -> Unit = {},
) {
    private val json = Json { ignoreUnknownKeys = true }

    val planManifest: Flow<PlanManifest?> = combine(
        planDao.observeMeta(),
        planDao.observePhases(),
        planDao.observeDays(),
        planDao.observeTasks(),
        planDao.observeExams(),
    ) { meta, phases, days, tasks, exams ->
        if (meta == null) null
        else PlanManifest(
            version = meta.version,
            checksum = meta.checksum,
            phases = phases.map { it.toDomain() },
            days = days.map { it.toDomain() },
            tasks = tasks.map { it.toDomain() },
            exams = exams.map { it.toDomain() },
        )
    }

    val taskProgressMap: Flow<Map<Int, TaskProgress>> =
        userDao.observeTaskProgress().map { list -> list.associate { it.taskId to it.toDomain() } }

    val dayOverridesMap: Flow<Map<String, DayOverride>> =
        userDao.observeActiveDayOverrides().map { list -> list.associate { it.localDate to it.toDomain() } }

    val activeErrorCards: Flow<List<ErrorCard>> =
        userDao.observeActiveErrorCards().map { list -> list.map { it.toDomain() } }

    val activeSessions: Flow<List<StudySession>> =
        userDao.observeActiveStudySessions().map { list -> list.map { it.toDomain() } }

    val activeMocks: Flow<List<MockResult>> =
        userDao.observeActiveMockResults().map { list -> list.map { it.toDomain() } }

    suspend fun ensureSeededFromAssets() {
        val raw = context.assets.open("initial_plan.json").bufferedReader().use { it.readText() }
        val manifest = json.decodeFromString<PlanManifest>(raw)
        val existing = planDao.getMeta()
        if (existing != null && existing.version >= manifest.version) return
        planDao.replacePlanAtomically(manifest)
        onWidgetRefresh(context)
    }

    suspend fun importPlanJson(rawJson: String): PlanManifest {
        val manifest = json.decodeFromString<PlanManifest>(rawJson)
        val existing = planDao.getMeta()
        if (existing?.checksum != manifest.checksum) {
            planDao.replacePlanAtomically(manifest)
            onWidgetRefresh(context)
        }
        return manifest
    }

    suspend fun toggleTaskDone(taskId: Int, completed: Boolean, addedMinutes: Int = 0) {
        val now = System.currentTimeMillis()
        val prev = userDao.getTaskProgress(taskId)
        val next = TaskProgress(
            taskId = taskId,
            completed = completed,
            completedAt = if (completed) now else null,
            actualMinutes = (prev?.actualMinutes ?: 0) + addedMinutes,
            updatedAt = now,
        )
        userDao.upsertTaskProgress(next.toEntity())
        enqueueSync(now)
    }

    suspend fun moveTaskToDate(sourceDate: String, taskId: Int, targetDate: String) {
        val now = System.currentTimeMillis()
        val existing = userDao.getAllDayOverrides().firstOrNull { it.localDate == sourceDate }?.toDomain()
        val updatedMoved = (existing?.movedTasks ?: emptyMap()) + (taskId to targetDate)
        val next = DayOverride(
            localDate = sourceDate,
            customCapMinutes = existing?.customCapMinutes,
            movedTasks = updatedMoved,
            updatedAt = now,
            deletedAt = null,
        )
        userDao.upsertDayOverride(next.toEntity())
        enqueueSync(now)
    }

    /** Reverts one [moveTaskToDate] (undo). No-op if [taskId] isn't moved away from [sourceDate]. */
    suspend fun undoMoveTask(sourceDate: String, taskId: Int) {
        val now = System.currentTimeMillis()
        val existing = userDao.getAllDayOverrides().firstOrNull { it.localDate == sourceDate }?.toDomain() ?: return
        if (taskId !in existing.movedTasks) return
        val next = DayOverride(
            localDate = sourceDate,
            customCapMinutes = existing.customCapMinutes,
            movedTasks = existing.movedTasks - taskId,
            updatedAt = now,
            deletedAt = null,
        )
        userDao.upsertDayOverride(next.toEntity())
        enqueueSync(now)
    }

    suspend fun updateDayCap(localDate: String, newCapMinutes: Int) {
        val now = System.currentTimeMillis()
        val existing = userDao.getAllDayOverrides().firstOrNull { it.localDate == localDate }?.toDomain()
        val next = DayOverride(
            localDate = localDate,
            customCapMinutes = newCapMinutes,
            movedTasks = existing?.movedTasks ?: emptyMap(),
            updatedAt = now,
            deletedAt = null,
        )
        userDao.upsertDayOverride(next.toEntity())
        enqueueSync(now)
    }

    suspend fun logStudySession(session: StudySession) {
        val now = System.currentTimeMillis()
        userDao.upsertStudySession(session.copy(updatedAt = now).toEntity())
        session.taskId?.let { tid ->
            val prev = userDao.getTaskProgress(tid)
            userDao.upsertTaskProgress(
                TaskProgress(
                    taskId = tid,
                    completed = prev?.completed ?: false,
                    completedAt = prev?.completedAt,
                    actualMinutes = (prev?.actualMinutes ?: 0) + session.durationMinutes,
                    updatedAt = now,
                ).toEntity()
            )
        }
        enqueueSync(now)
    }

    suspend fun saveErrorCard(card: ErrorCard) {
        val now = System.currentTimeMillis()
        userDao.upsertErrorCard(card.copy(updatedAt = now).toEntity())
        enqueueSync(now)
    }

    suspend fun reviewErrorCard(card: ErrorCard, rating: ReviewRating, today: LocalDate = LocalDate.now()) {
        val updated = Sm2Scheduler.review(card, rating, today, System.currentTimeMillis())
        userDao.upsertErrorCard(updated.toEntity())
        enqueueSync(updated.updatedAt)
    }

    suspend fun deleteErrorCard(card: ErrorCard) {
        val now = System.currentTimeMillis()
        userDao.upsertErrorCard(card.copy(updatedAt = now, deletedAt = now).toEntity())
        enqueueSync(now)
    }

    /** Undo for [deleteErrorCard] — delete is a soft delete, so clearing deletedAt restores it. */
    suspend fun restoreErrorCard(card: ErrorCard) {
        saveErrorCard(card.copy(deletedAt = null))
    }

    suspend fun saveMockResult(mock: MockResult) {
        val now = System.currentTimeMillis()
        userDao.upsertMockResult(mock.copy(updatedAt = now).toEntity())
        enqueueSync(now)
    }

    suspend fun login(baseUrl: String, password: String): Boolean {
        val normalized = baseUrl.trim().trimEnd('/').let {
            if (it.startsWith("http://") || it.startsWith("https://")) it else "https://$it"
        }
        val cookie = api.login(normalized, password) ?: return false
        prefs.updateSession(normalized, cookie)
        return true
    }

    suspend fun fetchMedofast(): MedofastStatusResponse? {
        val s = prefs.settings.first()
        if (s.sessionCookie.isBlank()) return null
        return api.getMedofastStatus(s.workerBaseUrl, s.sessionCookie)
    }

    private val syncPhase = MutableStateFlow<SyncPhase>(SyncPhase.Idle)
    private val activeSyncs = java.util.concurrent.atomic.AtomicInteger(0)

    /** G6: live sync state for the UI (phase + last successful sync + login). */
    val syncStatus: Flow<SyncStatus> = combine(syncPhase, prefs.settings) { phase, st ->
        SyncStatus(
            phase = phase,
            lastSyncAt = normalizeEpochMs(st.lastSyncAt),
            isLoggedIn = st.sessionCookie.isNotBlank(),
        )
    }

    /** Single entry point for manual + WorkManager syncs; publishes [syncStatus]. */
    suspend fun syncNow() {
        activeSyncs.incrementAndGet()
        syncPhase.value = SyncPhase.Syncing
        var failure: Throwable? = null
        try {
            syncNowInternal()
        } catch (t: Throwable) {
            failure = t
            throw t
        } finally {
            val left = activeSyncs.decrementAndGet()
            val f = failure
            syncPhase.value = when {
                f != null && f !is kotlin.coroutines.cancellation.CancellationException ->
                    SyncPhase.Failed(f.message.orEmpty())
                left > 0 -> SyncPhase.Syncing
                else -> SyncPhase.Idle
            }
        }
    }

    private suspend fun syncNowInternal() {
        val s = prefs.settings.first()
        if (s.sessionCookie.isBlank()) return

        // 1. Check remote plan update
        val remotePlan = api.getPlan(s.workerBaseUrl, s.sessionCookie)
        if (remotePlan != null && remotePlan.checksum != planDao.getMeta()?.checksum) {
            planDao.replacePlanAtomically(remotePlan)
        }

        // 2. Pull remote state and merge with local
        val localSnapshot = readLocalSnapshot()
        val remoteGet = api.getState(s.workerBaseUrl, s.sessionCookie)
            ?: throw IllegalStateException(AppError.SessionExpired.userMessageFa)

        var merged = StateMergeEngine.merge(localSnapshot, remoteGet.snapshot)
        var rawState: JsonObject = remoteGet.rawState
        var baseRev = remoteGet.rev

        // 3. Push with retry on 409 Conflict
        when (val putRes = api.putState(s.workerBaseUrl, s.sessionCookie, baseRev, rawState, merged)) {
            is StatePutResult.Success -> {
                persistSnapshot(merged)
                prefs.updateSyncMeta(putRes.rev, putRes.updatedAt)
                userDao.clearOutbox()
                onWidgetRefresh(context)
            }
            is StatePutResult.Conflict -> {
                merged = StateMergeEngine.merge(merged, putRes.snapshot)
                rawState = putRes.rawState
                baseRev = putRes.serverRev
                val retry = api.putState(s.workerBaseUrl, s.sessionCookie, baseRev, rawState, merged)
                if (retry is StatePutResult.Success) {
                    persistSnapshot(merged)
                    prefs.updateSyncMeta(retry.rev, retry.updatedAt)
                    userDao.clearOutbox()
                    onWidgetRefresh(context)
                }
            }
            StatePutResult.Unauthorized -> {
                throw IllegalStateException(AppError.SessionExpired.userMessageFa)
            }
        }
    }

    private suspend fun readLocalSnapshot(): SyncSnapshot = SyncSnapshot(
        taskProgress = userDao.getAllTaskProgress().associate { it.taskId to it.toDomain() },
        dayOverrides = userDao.getAllDayOverrides().associate { it.localDate to it.toDomain() },
        studySessions = userDao.getAllStudySessions().associate { it.id to it.toDomain() },
        errorCards = userDao.getAllErrorCards().associate { it.id to it.toDomain() },
        mockResults = userDao.getAllMockResults().associate { it.id to it.toDomain() },
    )

    private suspend fun persistSnapshot(snapshot: SyncSnapshot) {
        userDao.replaceSyncedState(
            progress = snapshot.taskProgress.values.map { it.toEntity() },
            overrides = snapshot.dayOverrides.values.map { it.toEntity() },
            sessions = snapshot.studySessions.values.map { it.toEntity() },
            errors = snapshot.errorCards.values.map { it.toEntity() },
            mocks = snapshot.mockResults.values.map { it.toEntity() },
        )
    }

    private suspend fun enqueueSync(now: Long) {
        userDao.markOutbox(SyncOutboxEntity(enqueuedAt = now))
        onWidgetRefresh(context)
        val req = OneTimeWorkRequestBuilder<SyncWorker>()
            .setInitialDelay(3, TimeUnit.SECONDS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 10, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            SyncWorker.UNIQUE_WORK_NAME,
            ExistingWorkPolicy.KEEP,
            req,
        )
    }
}
