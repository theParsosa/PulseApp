package com.pulse.feature.analytics

import androidx.lifecycle.viewModelScope
import com.pulse.core.mvi.BaseViewModel
import com.pulse.data.network.MedofastPayload
import com.pulse.data.sync.PulseRepository
import com.pulse.domain.engine.DailyPlanEngine
import com.pulse.domain.model.AppError
import com.pulse.domain.model.DistractionSummary
import com.pulse.domain.model.MockResult
import com.pulse.domain.model.SubjectSummary
import com.pulse.system.DistractionTracker
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import java.time.LocalDate
import java.util.UUID

data class AnalyticsUiState(
    val hasUsagePermission: Boolean = false,
    val distraction: DistractionSummary = DistractionSummary(LocalDate.now().toString(), 0, emptyList()),
    val todayStudyMinutes: Int = 0,
    val overallDoneTasks: Int = 0,
    val overallTotalTasks: Int = 0,
    val overallDoneMinutes: Int = 0,
    val overallTotalMinutes: Int = 0,
    val medofast: MedofastPayload? = null,
    val mocks: List<MockResult> = emptyList(),
    val subjects: List<SubjectSummary> = emptyList(),
) {
    val overallFraction: Float
        get() = if (overallTotalMinutes <= 0) 0f else (overallDoneMinutes.toFloat() / overallTotalMinutes).coerceIn(0f, 1f)
}

sealed interface AnalyticsIntent {
    data object Refresh : AnalyticsIntent
    data object RequestUsageAccess : AnalyticsIntent
    data class AddManualMock(val title: String, val scorePercent: Double) : AnalyticsIntent
}

sealed interface AnalyticsEffect {
    data class ShowMessage(val text: String) : AnalyticsEffect
    data class ShowError(val error: AppError) : AnalyticsEffect
}

class AnalyticsViewModel(
    private val repository: PulseRepository,
    private val distractionTracker: DistractionTracker,
) : BaseViewModel<AnalyticsUiState, AnalyticsIntent, AnalyticsEffect>(AnalyticsUiState()) {

    init {
        combine(
            repository.planManifest,
            repository.taskProgressMap,
            repository.activeSessions,
            repository.activeMocks,
        ) { manifest, progress, sessions, mocks ->
            val todayIso = LocalDate.now().toString()
            val todayStudy = sessions.filter { it.localDate == todayIso }.sumOf { it.durationMinutes }
            val subjects = manifest?.let { DailyPlanEngine.computeSubjectSummaries(it, progress) }.orEmpty()
            val totalTasks = manifest?.tasks?.size ?: 0
            val doneTasks = manifest?.tasks?.count { progress[it.id]?.completed == true } ?: 0
            val totalMin = manifest?.tasks?.sumOf { it.minutes } ?: 0
            val doneMin = manifest?.tasks?.filter { progress[it.id]?.completed == true }?.sumOf { it.minutes } ?: 0

            state.value.copy(
                hasUsagePermission = distractionTracker.hasUsageAccess(),
                distraction = distractionTracker.queryTodaySummary(),
                todayStudyMinutes = todayStudy,
                overallDoneTasks = doneTasks,
                overallTotalTasks = totalTasks,
                overallDoneMinutes = doneMin,
                overallTotalMinutes = totalMin,
                mocks = mocks,
                subjects = subjects,
            )
        }.onEach { updateState { it } }.launchIn(viewModelScope)

        onIntent(AnalyticsIntent.Refresh)
    }

    override fun onIntent(intent: AnalyticsIntent) {
        when (intent) {
            AnalyticsIntent.Refresh -> launchGuarded {
                val mf = repository.fetchMedofast()
                updateState {
                    copy(
                        hasUsagePermission = distractionTracker.hasUsageAccess(),
                        distraction = distractionTracker.queryTodaySummary(),
                        medofast = mf?.data ?: medofast,
                    )
                }
            }
            AnalyticsIntent.RequestUsageAccess -> distractionTracker.openUsageAccessSettings()
            is AnalyticsIntent.AddManualMock -> launchGuarded {
                repository.saveMockResult(
                    MockResult(
                        id = UUID.randomUUID().toString(),
                        title = intent.title,
                        localDate = LocalDate.now().toString(),
                        scorePercent = intent.scorePercent,
                        updatedAt = System.currentTimeMillis(),
                    )
                )
                emitEffect(AnalyticsEffect.ShowMessage("نتیجه آزمون ثبت شد"))
            }
        }
    }
}
