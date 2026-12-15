package com.pulse.data.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.pulse.core.edition.CloudSyncProvider
import com.pulse.core.edition.ExternalScoreSummary
import com.pulse.core.edition.ExternalScoreTracker
import com.pulse.core.edition.PlanSeeder
import com.pulse.data.database.PulseDatabaseHolder
import com.pulse.data.database.SyncOutboxEntity
import com.pulse.data.database.replacePlanManifestAtomically
import com.pulse.data.database.toDomain
import com.pulse.data.database.toEntity
import com.pulse.data.preferences.PulsePreferences
import com.pulse.domain.engine.Sm2Scheduler
import com.pulse.domain.model.DayOverride
import com.pulse.domain.model.ErrorCard
import com.pulse.domain.model.GoalEvent
import com.pulse.domain.model.ItemCompletion
import com.pulse.domain.model.MockResult
import com.pulse.domain.model.PlanManifest
import com.pulse.domain.model.ReviewRating
import com.pulse.domain.model.StudyItem
import com.pulse.domain.model.StudyItemStatus
import com.pulse.domain.model.StudyPlan
import com.pulse.domain.model.StudySession
import com.pulse.domain.model.Subject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

class PulseRepository(
    private val context: Context,
    private val dbHolder: PulseDatabaseHolder,
    private val prefs: PulsePreferences,
    private val planSeeder: PlanSeeder,
    private val cloudSync: CloudSyncProvider,
    private val externalScoreTracker: ExternalScoreTracker,
    private val onWidgetRefresh: suspend (Context) -> Unit = {},
) {
    private val json = Json { ignoreUnknownKeys = true }

    val subjects: Flow<List<Subject>> = dbHolder.activeDbFlow.flatMapLatest { db ->
        db.universalDao().observeSubjects().map { list -> list.map { it.toDomain() } }
    }

    val studyItems: Flow<List<StudyItem>> = dbHolder.activeDbFlow.flatMapLatest { db ->
        db.universalDao().observeStudyItems().map { list -> list.map { it.toDomain() } }
    }

    val completionsMap: Flow<Map<Pair<String, String>, ItemCompletion>> = dbHolder.activeDbFlow.flatMapLatest { db ->
        db.universalDao().observeCompletions().map { list ->
            list.associate { (it.itemId to it.occurrenceDate) to it.toDomain() }
        }
    }

    val goalEvents: Flow<List<GoalEvent>> = dbHolder.activeDbFlow.flatMapLatest { db ->
        db.universalDao().observeGoalEvents().map { list -> list.map { it.toDomain() } }
    }

    val activePlan: Flow<StudyPlan?> = dbHolder.activeDbFlow.flatMapLatest { db ->
        db.universalDao().observeActivePlan().map { it?.toDomain() }
    }

    val dayOverridesMap: Flow<Map<String, DayOverride>> = dbHolder.activeDbFlow.flatMapLatest { db ->
        db.userDao().observeActiveDayOverrides().map { list -> list.associate { it.localDate to it.toDomain() } }
    }

    val activeErrorCards: Flow<List<ErrorCard>> = dbHolder.activeDbFlow.flatMapLatest { db ->
        db.userDao().observeActiveErrorCards().map { list -> list.map { it.toDomain() } }
    }

    val activeSessions: Flow<List<StudySession>> = dbHolder.activeDbFlow.flatMapLatest { db ->
        db.userDao().observeActiveStudySessions().map { list -> list.map { it.toDomain() } }
    }

    val activeMocks: Flow<List<MockResult>> = dbHolder.activeDbFlow.flatMapLatest { db ->
        db.userDao().observeActiveMockResults().map { list -> list.map { it.toDomain() } }
    }

    suspend fun ensureSeededFromEdition() {
        planSeeder.ensureSeededIfNeeded(dbHolder.realDb.universalDao())
        onWidgetRefresh(context)
    }

    suspend fun importPlanJson(rawJson: String): PlanManifest {
        val manifest = json.decodeFromString<PlanManifest>(rawJson)
        val dao = dbHolder.currentDb.universalDao()
        val existing = dao.getPlanById("personal_plan_main")
        if (existing?.checksum != manifest.checksum) {
            dao.replacePlanManifestAtomically(manifest)
            onWidgetRefresh(context)
        }
        return manifest
    }

    suspend fun upsertSubject(subject: Subject) {
        val now = System.currentTimeMillis()
        val final = subject.copy(
            createdAt = if (subject.createdAt == 0L) now else subject.createdAt,
            updatedAt = now,
        )
        dbHolder.currentDb.universalDao().upsertSubject(final.toEntity())
        enqueueSync(now)
    }

    suspend fun deleteSubject(subjectId: String) {
        val now = System.currentTimeMillis()
        dbHolder.currentDb.universalDao().softDeleteSubject(subjectId, now)
        enqueueSync(now)
    }

    suspend fun upsertStudyItem(item: StudyItem) {
        val now = System.currentTimeMillis()
        val final = item.copy(
            createdAt = if (item.createdAt == 0L) now else item.createdAt,
            updatedAt = now,
        )
        dbHolder.currentDb.universalDao().upsertStudyItem(final.toEntity())
        enqueueSync(now)
    }

    suspend fun deleteStudyItem(itemId: String) {
        val now = System.currentTimeMillis()
        dbHolder.currentDb.universalDao().softDeleteStudyItem(itemId, now)
        enqueueSync(now)
    }

    suspend fun updateItemStatus(itemId: String, status: StudyItemStatus) {
        val now = System.currentTimeMillis()
        val dao = dbHolder.currentDb.universalDao()
        val existing = dao.getStudyItemById(itemId)?.toDomain() ?: return
        dao.upsertStudyItem(existing.copy(status = status, updatedAt = now).toEntity())
        if (!existing.isRecurring) {
            toggleItemCompletion(itemId, ItemCompletion.ONCE, completed = status == StudyItemStatus.DONE)
        } else {
            enqueueSync(now)
        }
    }

    suspend fun toggleItemCompletion(
        itemId: String,
        occurrenceKey: String,
        completed: Boolean,
        addedMinutes: Int = 0,
    ) {
        val now = System.currentTimeMillis()
        val dao = dbHolder.currentDb.universalDao()
        val prev = dao.getCompletion(itemId, occurrenceKey)?.toDomain()
        val next = ItemCompletion(
            itemId = itemId,
            occurrenceDate = occurrenceKey,
            done = completed,
            actualMinutes = ((prev?.actualMinutes ?: 0) + addedMinutes).takeIf { it > 0 },
            completedAt = if (completed) now else null,
            updatedAt = now,
            deletedAt = null,
        )
        dao.upsertCompletion(next.toEntity())
        if (occurrenceKey == ItemCompletion.ONCE) {
            dao.getStudyItemById(itemId)?.let { entity ->
                val nextStatus = if (completed) StudyItemStatus.DONE else StudyItemStatus.TODO
                dao.upsertStudyItem(entity.copy(status = nextStatus.name, updatedAt = now))
            }
        }
        enqueueSync(now)
    }

    suspend fun moveItemToDate(itemId: String, targetDate: String?) {
        val now = System.currentTimeMillis()
        val dao = dbHolder.currentDb.universalDao()
        val existing = dao.getStudyItemById(itemId)?.toDomain() ?: return
        val next = existing.copy(
            originalDate = existing.originalDate ?: existing.scheduledDate,
            scheduledDate = targetDate,
            updatedAt = now,
        )
        dao.upsertStudyItem(next.toEntity())
        enqueueSync(now)
    }

    suspend fun upsertGoalEvent(goal: GoalEvent) {
        val now = System.currentTimeMillis()
        val dao = dbHolder.currentDb.universalDao()
        if (goal.isPrimaryCountdown) {
            val all = dao.getAllGoalEvents().filter { it.deletedAt == null && it.id != goal.id && it.isPrimaryCountdown }
            if (all.isNotEmpty()) {
                dao.upsertGoalEvents(all.map { it.copy(isPrimaryCountdown = false, updatedAt = now) })
            }
        }
        val final = goal.copy(
            createdAt = if (goal.createdAt == 0L) now else goal.createdAt,
            updatedAt = now,
        )
        dao.upsertGoalEvent(final.toEntity())
        enqueueSync(now)
    }

    suspend fun deleteGoalEvent(goalId: String) {
        val now = System.currentTimeMillis()
        dbHolder.currentDb.universalDao().softDeleteGoalEvent(goalId, now)
        enqueueSync(now)
    }

    suspend fun updateDayCap(localDate: String, newCapMinutes: Int) {
        val now = System.currentTimeMillis()
        val userDao = dbHolder.currentDb.userDao()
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
        val db = dbHolder.currentDb
        val finalItemId = session.itemId ?: session.taskId?.let { "plan_$it" }
        db.userDao().upsertStudySession(session.copy(itemId = finalItemId, updatedAt = now).toEntity())
        if (finalItemId != null) {
            val occKey = if (db.universalDao().getStudyItemById(finalItemId)?.recurrenceJson != null) {
                session.localDate
            } else {
                ItemCompletion.ONCE
            }
            val prev = db.universalDao().getCompletion(finalItemId, occKey)?.toDomain()
            db.universalDao().upsertCompletion(
                ItemCompletion(
                    itemId = finalItemId,
                    occurrenceDate = occKey,
                    done = prev?.done ?: false,
                    actualMinutes = (prev?.actualMinutes ?: 0) + session.durationMinutes,
                    completedAt = prev?.completedAt,
                    updatedAt = now,
                ).toEntity()
            )
        }
        enqueueSync(now)
    }

    suspend fun saveErrorCard(card: ErrorCard) {
        val now = System.currentTimeMillis()
        dbHolder.currentDb.userDao().upsertErrorCard(card.copy(updatedAt = now).toEntity())
        enqueueSync(now)
    }

    suspend fun reviewErrorCard(card: ErrorCard, rating: ReviewRating, today: LocalDate = LocalDate.now()) {
        val updated = Sm2Scheduler.review(card, rating, today, System.currentTimeMillis())
        dbHolder.currentDb.userDao().upsertErrorCard(updated.toEntity())
        enqueueSync(updated.updatedAt)
    }

    suspend fun deleteErrorCard(card: ErrorCard) {
        val now = System.currentTimeMillis()
        dbHolder.currentDb.userDao().upsertErrorCard(card.copy(updatedAt = now, deletedAt = now).toEntity())
        enqueueSync(now)
    }

    suspend fun restoreErrorCard(card: ErrorCard) {
        saveErrorCard(card.copy(deletedAt = null))
    }

    suspend fun saveMockResult(mock: MockResult) {
        val now = System.currentTimeMillis()
        dbHolder.currentDb.userDao().upsertMockResult(mock.copy(updatedAt = now).toEntity())
        enqueueSync(now)
    }

    suspend fun setDemoMode(enabled: Boolean) {
        dbHolder.setDemoMode(enabled)
        onWidgetRefresh(context)
    }

    suspend fun login(baseUrl: String, password: String): Boolean {
        val res = cloudSync.login(baseUrl, password)
        return res.isSuccess
    }

    suspend fun fetchExternalScore(): ExternalScoreSummary? {
        if (!externalScoreTracker.isEnabled) return null
        return externalScoreTracker.fetchLatestSummary().getOrNull()
    }

    private val syncPhase = MutableStateFlow<SyncPhase>(SyncPhase.Idle)
    private val activeSyncs = AtomicInteger(0)

    val syncStatus: Flow<SyncStatus> = combine(syncPhase, prefs.settings) { phase, st ->
        SyncStatus(
            phase = phase,
            lastSyncAt = normalizeEpochMs(st.lastSyncAt),
            isLoggedIn = cloudSync.isSupported && st.sessionCookie.isNotBlank(),
        )
    }

    suspend fun syncNow() {
        if (!cloudSync.isSupported || prefs.settings.first().isDemoMode) return
        activeSyncs.incrementAndGet()
        syncPhase.value = SyncPhase.Syncing
        var failure: Throwable? = null
        try {
            cloudSync.syncNow().getOrThrow()
            onWidgetRefresh(context)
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

    private suspend fun enqueueSync(now: Long) {
        onWidgetRefresh(context)
        if (!cloudSync.isSupported || prefs.settings.first().isDemoMode) return
        dbHolder.realDb.userDao().markOutbox(SyncOutboxEntity(enqueuedAt = now))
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
