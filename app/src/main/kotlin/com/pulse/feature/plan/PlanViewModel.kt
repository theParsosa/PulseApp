package com.pulse.feature.plan

import androidx.lifecycle.viewModelScope
import com.pulse.core.mvi.BaseViewModel
import com.pulse.data.sync.PulseRepository
import com.pulse.domain.engine.BurnupPoint
import com.pulse.domain.engine.DailyPlanEngine
import com.pulse.domain.engine.DailyViewSummary
import com.pulse.domain.model.AppError
import com.pulse.domain.model.PlanDay
import com.pulse.domain.model.StudyTask
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import java.time.LocalDate

data class PlanUiState(
    val days: List<PlanDay> = emptyList(),
    val selectedDate: LocalDate = LocalDate.now(),
    val daySummary: DailyViewSummary? = null,
    val burnup: List<BurnupPoint> = emptyList(),
    val isLoading: Boolean = true,
)

sealed interface PlanIntent {
    data class SelectDate(val date: LocalDate) : PlanIntent
    data class UpdateDayCap(val localDate: String, val capMinutes: Int) : PlanIntent
    data class MoveTask(val sourceDate: String, val task: StudyTask, val targetDate: String) : PlanIntent
}

sealed interface PlanEffect {
    data class ShowMessage(val text: String) : PlanEffect
    data class ShowError(val error: AppError) : PlanEffect
}

class PlanViewModel(
    private val repository: PulseRepository,
) : BaseViewModel<PlanUiState, PlanIntent, PlanEffect>(PlanUiState()) {

    private val selectedDate = MutableStateFlow(LocalDate.now())

    init {
        combine(
            selectedDate,
            repository.planManifest,
            repository.taskProgressMap,
            repository.dayOverridesMap,
        ) { date, manifest, progress, overrides ->
            if (manifest == null) {
                PlanUiState(selectedDate = date, isLoading = true)
            } else {
                PlanUiState(
                    days = manifest.days,
                    selectedDate = date,
                    daySummary = DailyPlanEngine.computeDayView(date, manifest, progress, overrides, false),
                    burnup = DailyPlanEngine.computeBurnup(manifest, progress, overrides),
                    isLoading = false,
                )
            }
        }.onEach { updateState { it } }.launchIn(viewModelScope)
    }

    override fun onIntent(intent: PlanIntent) {
        when (intent) {
            is PlanIntent.SelectDate -> selectedDate.value = intent.date
            is PlanIntent.UpdateDayCap -> launchGuarded {
                repository.updateDayCap(intent.localDate, intent.capMinutes)
                emitEffect(PlanEffect.ShowMessage("ظرفیت روز به‌روزرسانی شد"))
            }
            is PlanIntent.MoveTask -> launchGuarded {
                repository.moveTaskToDate(intent.sourceDate, intent.task.id, intent.targetDate)
                emitEffect(PlanEffect.ShowMessage("تسک جابه‌جا شد"))
            }
        }
    }
}
