package com.pulse.di

import com.pulse.BuildConfig
import com.pulse.core.edition.CloudSyncProvider
import com.pulse.core.edition.ContentLocalizer
import com.pulse.core.edition.EditionConfig
import com.pulse.core.edition.ExternalScoreSummary
import com.pulse.core.edition.ExternalScoreTracker
import com.pulse.core.edition.PlanSeeder
import com.pulse.data.database.UniversalDao
import org.koin.dsl.module

private object NoOpPlanSeeder : PlanSeeder {
    override suspend fun ensureSeededIfNeeded(dao: UniversalDao) = Unit
}

private object LocalOnlySyncProvider : CloudSyncProvider {
    override val isSupported: Boolean = false
    override suspend fun syncNow(): Result<Unit> = Result.success(Unit)
    override suspend fun login(baseUrl: String, password: String): Result<Unit> =
        Result.failure(UnsupportedOperationException("Cloud sync is not enabled in public edition"))
}

private object DisabledScoreTracker : ExternalScoreTracker {
    override val isEnabled: Boolean = false
    override suspend fun fetchLatestSummary(): Result<ExternalScoreSummary?> = Result.success(null)
}

private object PassThroughContentLocalizer : ContentLocalizer {
    override fun localizeSubject(raw: String): String = raw
    override fun localizeTaskTitle(raw: String): String = raw
    override fun localizePhase(phaseId: String, fallback: String): String = fallback
}

val editionModule = module {
    single {
        EditionConfig(
            isPersonal = false,
            enablePrivateSync = BuildConfig.ENABLE_PRIVATE_SYNC,
            enableMedofast = BuildConfig.ENABLE_MEDOFAST,
            seedPersonalPlan = BuildConfig.SEED_PERSONAL_PLAN,
            defaultWorkerUrl = BuildConfig.DEFAULT_WORKER_URL,
        )
    }
    single<PlanSeeder> { NoOpPlanSeeder }
    single<CloudSyncProvider> { LocalOnlySyncProvider }
    single<ExternalScoreTracker> { DisabledScoreTracker }
    single<ContentLocalizer> { PassThroughContentLocalizer }
}
