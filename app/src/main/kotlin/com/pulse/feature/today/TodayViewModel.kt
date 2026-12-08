package com.pulse.feature.today

import android.content.Context
import androidx.lifecycle.viewModelScope
import com.pulse.core.mvi.BaseViewModel
import com.pulse.data.sync.PulseRepository
import com.pulse.domain.date.JalaliCalendar
import com.pulse.domain.engine.DailyPlanEngine
import com.pulse.domain.model.StudyTask
import com.pulse.system.FocusTimerService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import java.time.LocalDate

class TodayViewModel(
    private val appContext: Context,
    private val repository: PulseRepository,
) : BaseViewModel<TodayUiState, TodayIntent, TodayEffect>(TodayUiState()) {

    private val floorShield = MutableStateFlow(false)
    private val selectedDate = MutableStateFlow(LocalDate.now())
    private var lastFloorComplete = false

    init {
        launchGuarded { repository.ensureSeededFromAssets() }

        combine(
            selectedDate,
            repository.planManifest,
            repository.taskProgressMap,
            repository.dayOverridesMap,
            floorShield,
            FocusTimerService.timerState,
        ) { arr ->
            val date = arr[0] as LocalDate
            val manifest = arr[1] as com.pulse.domain.model.PlanManifest?
            @Suppress("UNCHECKED_CAST")
            val progress = arr[2] as Map<Int, com.pulse.domain.model.TaskProgress>
            @Suppress("UNCHECKED_CAST")
            val overrides = arr[3] as Map<String, com.pulse.domain.model.DayOverride>
            val shield = arr[4] as Boolean
            val timer = arr[5] as com.pulse.system.TimerServiceState

            if (manifest == null) {
                TodayUiState(selectedDate = date, isLoading = true)
            } else {
                val summary = DailyPlanEngine.computeDayView(date, manifest, progress, overrides, shield)
                val phaseTitle = manifest.phases.firstOrNull { it.id == summary.planDay?.phaseId }?.title.orEmpty()
                TodayUiState(
                    selectedDate = date,
                    jalaliHeader = JalaliCalendar.fromLocalDate(date).formatLongPersian(),
                    dayNumber = summary.planDay?.dayNumber,
                    phaseTitle = phaseTitle,
                    examBanner = summary.planDay?.examTitle,
                    floorShieldOnly = shield,
                    tasks = summary.visibleTasks,
                    progressMap = progress,
                    completedMinutes = summary.completedMinutes,
                    totalMinutes = summary.totalMinutes,
                    completedFloorMinutes = summary.completedFloorMinutes,
                    totalFloorMinutes = summary.totalFloorMinutes,
                    isFloorComplete = summary.isFloorComplete,
                    timer = timer,
                    isLoading = false,
                )
            }
        }.onEach { next ->
            if (next.isFloorComplete && !lastFloorComplete) {
                emitEffect(TodayEffect.PlayFloorCelebrationHaptic)
            }
            lastFloorComplete = next.isFloorComplete
            updateState { next }
        }.launchIn(viewModelScope)
    }

    override fun onIntent(intent: TodayIntent) {
        when (intent) {
            TodayIntent.ToggleFloorShield -> floorShield.value = !floorShield.value
            is TodayIntent.ToggleTask -> launchGuarded(
                onError = { launchGuarded { emitEffect(TodayEffect.ShowError(it)) } }
            ) {
                repository.toggleTaskDone(intent.taskId, intent.completed)
            }
            is TodayIntent.MoveTaskTomorrow -> launchGuarded {
                val src = state.value.selectedDate.toString()
                val dst = state.value.selectedDate.plusDays(1).toString()
                repository.moveTaskToDate(src, intent.task.id, dst)
                emitEffect(TodayEffect.ShowMessage("به فردا منتقل شد"))
            }
            is TodayIntent.StartFocus -> launchGuarded {
                FocusTimerService.start(
                    context = appContext,
                    taskId = intent.task.id,
                    title = intent.task.title,
                    subject = intent.task.subject,
                    minutes = intent.task.minutes.coerceAtLeast(15),
                )
                emitEffect(TodayEffect.OpenTimer(intent.task.id))
            }
            TodayIntent.TogglePauseTimer -> FocusTimerService.togglePause(appContext)
            TodayIntent.Add5MinTimer -> FocusTimerService.add5Min(appContext)
            TodayIntent.FinishTimer -> FocusTimerService.finish(appContext)
            TodayIntent.SyncNow -> launchGuarded(
                onError = { launchGuarded { emitEffect(TodayEffect.ShowError(it)) } }
            ) {
                repository.syncNow()
                emitEffect(TodayEffect.ShowMessage("همگام‌سازی انجام شد"))
            }
        }
    }
}
