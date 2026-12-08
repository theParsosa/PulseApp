package com.pulse.feature.plan

import androidx.lifecycle.viewModelScope
import com.pulse.core.mvi.BaseViewModel
import com.pulse.data.sync.PulseRepository
import com.pulse.domain.date.JalaliCalendar
import com.pulse.domain.engine.BurnupPoint
import com.pulse.domain.engine.DailyPlanEngine
import com.pulse.domain.engine.DailyViewSummary
import com.pulse.domain.engine.resolveEffectiveTaskDate
import com.pulse.domain.model.AppError
import com.pulse.domain.model.DayOverride
import com.pulse.domain.model.PlanDay
import com.pulse.domain.model.PlanManifest
import com.pulse.domain.model.StudyTask
import com.pulse.domain.model.TaskProgress
import com.pulse.domain.text.bidiIsolate
import com.pulse.domain.text.toPersianTaskTitle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import java.time.LocalDate

internal const val CAP_STEP_MINUTES = 15
internal const val CAP_MAX_MINUTES = 600

/** G11: per-day load after overrides (moves + custom cap). */
data class DayLoad(
    val plannedMinutes: Int,
    val completedMinutes: Int,
    val capMinutes: Int,
) {
    val isOverloaded: Boolean get() = plannedMinutes > 0 && plannedMinutes > capMinutes
    val isDone: Boolean get() = plannedMinutes > 0 && completedMinutes >= plannedMinutes
    val progress: Float
        get() = if (plannedMinutes <= 0) 0f else (completedMinutes.toFloat() / plannedMinutes).coerceIn(0f, 1f)
}

data class PlanUiState(
    val days: List<PlanDay> = emptyList(),
    val selectedDate: LocalDate = LocalDate.now(),
    val today: LocalDate = LocalDate.now(),
    val daySummary: DailyViewSummary? = null,
    val dayLoads: Map<String, DayLoad> = emptyMap(),
    val burnup: List<BurnupPoint> = emptyList(),
    val isLoading: Boolean = true,
)

sealed interface PlanIntent {
    data class SelectDate(val date: LocalDate) : PlanIntent
    data class UpdateDayCap(val localDate: String, val capMinutes: Int) : PlanIntent
    data class MoveTask(val sourceDate: String, val task: StudyTask, val targetDate: String) : PlanIntent
    data class UndoMove(val sourceDate: String, val taskId: Int) : PlanIntent
}

sealed interface PlanEffect {
    data class ShowMessage(val text: String) : PlanEffect
    data class ShowError(val error: AppError) : PlanEffect
    data class ShowUndo(val text: String, val sourceDate: String, val taskId: Int) : PlanEffect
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
                    today = LocalDate.now(),
                    daySummary = DailyPlanEngine.computeDayView(date, manifest, progress, overrides, false),
                    dayLoads = computeDayLoads(manifest, progress, overrides),
                    burnup = DailyPlanEngine.computeBurnup(manifest, progress, overrides),
                    isLoading = false,
                )
            }
        }.onEach { next -> updateState { next } }.launchIn(viewModelScope)
    }

    override fun onIntent(intent: PlanIntent) {
        when (intent) {
            is PlanIntent.SelectDate -> selectedDate.value = intent.date
            // G12: the stepper shows the value live; no toast per tap.
            is PlanIntent.UpdateDayCap -> launchGuarded {
                repository.updateDayCap(intent.localDate, intent.capMinutes.coerceIn(0, CAP_MAX_MINUTES))
            }
            is PlanIntent.MoveTask -> launchGuarded {
                if (intent.sourceDate == intent.targetDate) return@launchGuarded
                repository.moveTaskToDate(intent.sourceDate, intent.task.id, intent.targetDate)
                val target = JalaliCalendar.formatShort(LocalDate.parse(intent.targetDate))
                emitEffect(
                    PlanEffect.ShowUndo(
                        text = "«${intent.task.title.toPersianTaskTitle().bidiIsolate()}» به $target منتقل شد",
                        sourceDate = intent.sourceDate,
                        taskId = intent.task.id,
                    )
                )
            }
            is PlanIntent.UndoMove -> launchGuarded {
                repository.undoMoveTask(intent.sourceDate, intent.taskId)
            }
        }
    }

    private fun computeDayLoads(
        manifest: PlanManifest,
        progress: Map<Int, TaskProgress>,
        overrides: Map<String, DayOverride>,
    ): Map<String, DayLoad> {
        val dayByNumber = manifest.days.associateBy { it.dayNumber }
        val tasksByDate = manifest.tasks.groupBy { task ->
            dayByNumber[task.dayNumber]?.localDate?.let { resolveEffectiveTaskDate(task.id, it, overrides) }
        }
        return manifest.days.associate { day ->
            val tasks = tasksByDate[day.localDate].orEmpty()
            val cap = overrides[day.localDate]?.takeIf { it.deletedAt == null }?.customCapMinutes ?: day.capMinutes
            day.localDate to DayLoad(
                plannedMinutes = tasks.sumOf { it.minutes },
                completedMinutes = tasks.filter { progress[it.id]?.completed == true }.sumOf { it.minutes },
                capMinutes = cap,
            )
        }
    }
}
