package com.pulse.feature.today

import android.content.Context
import androidx.lifecycle.viewModelScope
import com.pulse.core.mvi.BaseViewModel
import com.pulse.data.sync.PulseRepository
import com.pulse.domain.date.JalaliCalendar
import com.pulse.domain.engine.DailyPlanEngine
import com.pulse.domain.text.toPersianDigits
import com.pulse.system.FocusTimerService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import java.time.LocalDate
import java.time.temporal.ChronoUnit

class TodayViewModel(
    private val appContext: Context,
    private val repository: PulseRepository,
) : BaseViewModel<TodayUiState, TodayIntent, TodayEffect>(TodayUiState()) {

    private val floorShield = MutableStateFlow(false)
    private val showCompleted = MutableStateFlow(false)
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
            showCompleted,
            FocusTimerService.timerState,
        ) { arr ->
            val date = arr[0] as LocalDate
            val manifest = arr[1] as com.pulse.domain.model.PlanManifest?
            @Suppress("UNCHECKED_CAST")
            val progress = arr[2] as Map<Int, com.pulse.domain.model.TaskProgress>
            @Suppress("UNCHECKED_CAST")
            val overrides = arr[3] as Map<String, com.pulse.domain.model.DayOverride>
            val shield = arr[4] as Boolean
            val showDone = arr[5] as Boolean
            val timer = arr[6] as com.pulse.system.TimerServiceState

            if (manifest == null) {
                TodayUiState(selectedDate = date, isLoading = true)
            } else {
                val summary = DailyPlanEngine.computeDayView(date, manifest, progress, overrides, shield)
                val phaseTitle = manifest.phases.firstOrNull { it.id == summary.planDay?.phaseId }?.title.orEmpty()
                val upNext = summary.visibleTasks.firstOrNull { progress[it.id]?.completed != true }
                val dateIso = date.toString()
                val dayByNum = manifest.days.associateBy { it.dayNumber }
                val backlog = manifest.tasks.filter { task ->
                    val taskDate = dayByNum[task.dayNumber]?.localDate ?: return@filter false
                    taskDate < dateIso && taskDate >= "2026-12-08" && progress[task.id]?.completed != true
                }
                val nextExam = manifest.exams
                    .mapNotNull { ex ->
                        val d = ChronoUnit.DAYS.between(date, LocalDate.parse(ex.localDate))
                        if (d >= 0) d to ex.title else null
                    }
                    .minByOrNull { it.first }
                val countdownStr = nextExam?.let { (d, title) ->
                    if (d == 0L) "امروز: $title" else "${d.toInt().toPersianDigits()} روز تا $title"
                }

                TodayUiState(
                    selectedDate = date,
                    jalaliHeader = JalaliCalendar.fromLocalDate(date).formatLongPersian(),
                    dayNumber = summary.planDay?.dayNumber,
                    phaseTitle = phaseTitle,
                    examBanner = summary.planDay?.examTitle,
                    nextExamCountdown = countdownStr,
                    floorShieldOnly = shield,
                    showCompleted = showDone,
                    tasks = summary.visibleTasks,
                    upNextTask = upNext,
                    backlogTasks = backlog,
                    allDays = manifest.days,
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
            is TodayIntent.ShiftDay -> selectedDate.value = selectedDate.value.plusDays(intent.deltaDays)
            TodayIntent.JumpToToday -> selectedDate.value = LocalDate.now()
            TodayIntent.ToggleFloorShield -> floorShield.value = !floorShield.value
            TodayIntent.ToggleShowCompleted -> showCompleted.value = !showCompleted.value
            is TodayIntent.ToggleTask -> launchGuarded(
                onError = { launchGuarded { emitEffect(TodayEffect.ShowError(it)) } }
            ) {
                repository.toggleTaskDone(intent.taskId, intent.completed)
                if (intent.completed) {
                    emitEffect(TodayEffect.ShowUndo("تسک انجام شد", TodayIntent.ToggleTask(intent.taskId, false)))
                }
            }
            is TodayIntent.MoveTaskToDate -> launchGuarded {
                val src = state.value.selectedDate.toString()
                repository.moveTaskToDate(src, intent.task.id, intent.targetDate)
                emitEffect(TodayEffect.ShowUndo("تسک منتقل شد", TodayIntent.UndoMoves(listOf(src to intent.task.id))))
            }
            TodayIntent.PullBacklogToToday -> launchGuarded {
                val dst = state.value.selectedDate.toString()
                val dayByNum = state.value.allDays.associateBy { it.dayNumber }
                for (t in state.value.backlogTasks.take(5)) {
                    val src = dayByNum[t.dayNumber]?.localDate ?: continue
                    repository.moveTaskToDate(src, t.id, dst)
                }
                emitEffect(TodayEffect.ShowMessage("تسک‌های عقب‌افتاده به امروز منتقل شدند"))
            }
            is TodayIntent.UndoMoves -> launchGuarded {
                for ((src, taskId) in intent.moves) repository.undoMoveTask(src, taskId)
            }
            is TodayIntent.StartFocus -> launchGuarded {
                FocusTimerService.start(
                    context = appContext,
                    taskId = intent.task.id,
                    title = intent.task.title,
                    subject = intent.task.subject,
                    minutes = intent.customMinutes ?: intent.task.minutes.coerceAtLeast(15),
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
