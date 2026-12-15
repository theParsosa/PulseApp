package com.pulse.core.edition

import com.pulse.data.database.UniversalDao

data class EditionConfig(
    val isPersonal: Boolean,
    val enablePrivateSync: Boolean,
    val enableMedofast: Boolean,
    val seedPersonalPlan: Boolean,
    val defaultWorkerUrl: String,
)

interface PlanSeeder {
    suspend fun ensureSeededIfNeeded(dao: UniversalDao)
}

interface CloudSyncProvider {
    val isSupported: Boolean
    suspend fun syncNow(): Result<Unit>
    suspend fun login(baseUrl: String, password: String): Result<Unit>
}

data class ExternalScoreSummary(
    val pushedAt: Long = 0L,
    val latestPercentile: Double? = null,
    val latestScore: Double? = null,
    val examTitle: String? = null,
)

interface ExternalScoreTracker {
    val isEnabled: Boolean
    suspend fun fetchLatestSummary(): Result<ExternalScoreSummary?>
}

interface ContentLocalizer {
    fun localizeSubject(raw: String): String
    fun localizeTaskTitle(raw: String): String
    fun localizePhase(phaseId: String, fallback: String): String
}

object PassThroughContentLocalizer : ContentLocalizer {
    override fun localizeSubject(raw: String): String = raw
    override fun localizeTaskTitle(raw: String): String = raw
    override fun localizePhase(phaseId: String, fallback: String): String = fallback
}
