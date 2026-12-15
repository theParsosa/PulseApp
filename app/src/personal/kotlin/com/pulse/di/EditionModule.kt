package com.pulse.di

import android.content.Context
import com.pulse.BuildConfig
import com.pulse.core.edition.CloudSyncProvider
import com.pulse.core.edition.ContentLocalizer
import com.pulse.core.edition.EditionConfig
import com.pulse.core.edition.ExternalScoreSummary
import com.pulse.core.edition.ExternalScoreTracker
import com.pulse.core.edition.PlanSeeder
import com.pulse.data.database.PulseDatabaseHolder
import com.pulse.data.database.UniversalDao
import com.pulse.data.database.replacePlanManifestAtomically
import com.pulse.data.database.toDomain
import com.pulse.data.database.toEntity
import com.pulse.data.network.PulseApiClient
import com.pulse.data.network.StatePutResult
import com.pulse.data.preferences.PulsePreferences
import com.pulse.domain.engine.StateMergeEngine
import com.pulse.domain.engine.SyncSnapshot
import com.pulse.domain.model.AppError
import com.pulse.domain.model.ItemCompletion
import com.pulse.domain.model.PlanManifest
import com.pulse.domain.model.TaskProgress
import com.pulse.domain.text.toPersianPhaseTitle
import com.pulse.domain.text.toPersianSubject
import com.pulse.domain.text.toPersianTaskTitle
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

private class PersonalAssetPlanSeeder(
    private val context: Context,
) : PlanSeeder {
    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun ensureSeededIfNeeded(dao: UniversalDao) {
        val raw = runCatching {
            context.assets.open("initial_plan.json").bufferedReader().use { it.readText() }
        }.getOrNull() ?: return
        val manifest = json.decodeFromString<PlanManifest>(raw)
        val existing = dao.getPlanById("personal_plan_main")
        if (existing != null && existing.version >= manifest.version && existing.checksum == manifest.checksum) {
            return
        }
        dao.replacePlanManifestAtomically(
            manifest = manifest,
            planId = "personal_plan_main",
            planTitle = "برنامه ۵۳ روزه پیش‌کارورزی",
        )
    }
}

private class CloudflareSyncProvider(
    private val dbHolder: PulseDatabaseHolder,
    private val prefs: PulsePreferences,
    private val api: PulseApiClient,
) : CloudSyncProvider {
    override val isSupported: Boolean = true

    override suspend fun login(baseUrl: String, password: String): Result<Unit> = runCatching {
        val normalized = baseUrl.trim().trimEnd('/').let {
            if (it.startsWith("http://") || it.startsWith("https://")) it else "https://$it"
        }
        val cookie = api.login(normalized, password)
            ?: throw IllegalStateException("نام کاربری یا رمز عبور نادرست است")
        prefs.updateSession(normalized, cookie)
    }

    override suspend fun syncNow(): Result<Unit> = runCatching {
        val s = prefs.settings.first()
        if (s.sessionCookie.isBlank()) return@runCatching
        val db = dbHolder.realDb
        val universalDao = db.universalDao()
        val userDao = db.userDao()

        val remotePlan = api.getPlan(s.workerBaseUrl, s.sessionCookie)
        val localPlan = universalDao.getPlanById("personal_plan_main")
        if (remotePlan != null && remotePlan.checksum != localPlan?.checksum) {
            universalDao.replacePlanManifestAtomically(remotePlan, planId = "personal_plan_main")
        }

        val items = universalDao.getAllStudyItems()
        val legacyByItemId = items.mapNotNull { it.legacyTaskId?.let { tid -> it.id to tid } }.toMap()
        val itemByLegacyId = items.mapNotNull { it.legacyTaskId?.let { tid -> tid to it.id } }.toMap()

        val localCompletions = universalDao.getAllCompletions()
        val localProgress = buildMap {
            for (c in localCompletions) {
                val tid = legacyByItemId[c.itemId] ?: continue
                if (c.occurrenceDate != ItemCompletion.ONCE) continue
                put(
                    tid,
                    TaskProgress(
                        taskId = tid,
                        completed = c.done,
                        completedAt = c.completedAt,
                        actualMinutes = c.actualMinutes ?: 0,
                        updatedAt = c.updatedAt,
                    ),
                )
            }
        }

        val localSnapshot = SyncSnapshot(
            taskProgress = localProgress,
            dayOverrides = userDao.getAllDayOverrides().associate { it.localDate to it.toDomain() },
            studySessions = userDao.getAllStudySessions().associate { it.id to it.toDomain() },
            errorCards = userDao.getAllErrorCards().associate { it.id to it.toDomain() },
            mockResults = userDao.getAllMockResults().associate { it.id to it.toDomain() },
        )

        val remoteGet = api.getState(s.workerBaseUrl, s.sessionCookie)
            ?: throw IllegalStateException(AppError.SessionExpired.userMessageFa)

        var merged = StateMergeEngine.merge(localSnapshot, remoteGet.snapshot)
        var rawState: JsonObject = remoteGet.rawState
        var baseRev = remoteGet.rev

        when (val putRes = api.putState(s.workerBaseUrl, s.sessionCookie, baseRev, rawState, merged)) {
            is StatePutResult.Success -> {
                persistMerged(universalDao, userDao, itemByLegacyId, merged)
                prefs.updateSyncMeta(putRes.rev, putRes.updatedAt)
                userDao.clearOutbox()
            }
            is StatePutResult.Conflict -> {
                merged = StateMergeEngine.merge(merged, putRes.snapshot)
                rawState = putRes.rawState
                baseRev = putRes.serverRev
                val retry = api.putState(s.workerBaseUrl, s.sessionCookie, baseRev, rawState, merged)
                if (retry is StatePutResult.Success) {
                    persistMerged(universalDao, userDao, itemByLegacyId, merged)
                    prefs.updateSyncMeta(retry.rev, retry.updatedAt)
                    userDao.clearOutbox()
                }
            }
            StatePutResult.Unauthorized -> {
                throw IllegalStateException(AppError.SessionExpired.userMessageFa)
            }
        }
    }

    private suspend fun persistMerged(
        universalDao: UniversalDao,
        userDao: com.pulse.data.database.UserDao,
        itemByLegacyId: Map<Int, String>,
        merged: SyncSnapshot,
    ) {
        val mappedCompletions = merged.taskProgress.values.mapNotNull { tp ->
            val itemId = itemByLegacyId[tp.taskId] ?: return@mapNotNull null
            ItemCompletion(
                itemId = itemId,
                occurrenceDate = ItemCompletion.ONCE,
                done = tp.completed,
                actualMinutes = tp.actualMinutes,
                completedAt = tp.completedAt,
                updatedAt = tp.updatedAt,
            ).toEntity()
        }
        universalDao.upsertCompletions(mappedCompletions)
        userDao.replaceSyncedState(
            overrides = merged.dayOverrides.values.map { it.toEntity() },
            sessions = merged.studySessions.values.map { it.toEntity() },
            errors = merged.errorCards.values.map { it.toEntity() },
            mocks = merged.mockResults.values.map { it.toEntity() },
        )
    }
}

private class MedofastScoreTracker(
    private val prefs: PulsePreferences,
    private val api: PulseApiClient,
) : ExternalScoreTracker {
    override val isEnabled: Boolean = true

    override suspend fun fetchLatestSummary(): Result<ExternalScoreSummary?> = runCatching {
        val s = prefs.settings.first()
        if (s.sessionCookie.isBlank()) return@runCatching null
        val resp = api.getMedofastStatus(s.workerBaseUrl, s.sessionCookie) ?: return@runCatching null
        resp.data?.let {
            ExternalScoreSummary(
                pushedAt = it.pushedAt,
                latestPercentile = it.latestPercentile,
                latestScore = it.latestScore,
                examTitle = it.examTitle,
            )
        }
    }
}

private object MedicalPersianContentLocalizer : ContentLocalizer {
    override fun localizeSubject(raw: String): String = raw.toPersianSubject()
    override fun localizeTaskTitle(raw: String): String = raw.toPersianTaskTitle()
    override fun localizePhase(phaseId: String, fallback: String): String = fallback.toPersianPhaseTitle()
}

val editionModule = module {
    single {
        EditionConfig(
            isPersonal = true,
            enablePrivateSync = BuildConfig.ENABLE_PRIVATE_SYNC,
            enableMedofast = BuildConfig.ENABLE_MEDOFAST,
            seedPersonalPlan = BuildConfig.SEED_PERSONAL_PLAN,
            defaultWorkerUrl = BuildConfig.DEFAULT_WORKER_URL,
        )
    }
    single<PlanSeeder> { PersonalAssetPlanSeeder(androidContext()) }
    single<CloudSyncProvider> { CloudflareSyncProvider(get(), get(), get()) }
    single<ExternalScoreTracker> { MedofastScoreTracker(get(), get()) }
    single<ContentLocalizer> { MedicalPersianContentLocalizer }
}
