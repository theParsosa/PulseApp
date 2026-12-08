package com.pulse.feature.today

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import android.content.Context
import androidx.lifecycle.viewModelScope
import com.pulse.core.mvi.BaseViewModel
import com.pulse.data.sync.PulseRepository
import com.pulse.domain.date.JalaliCalendar
import com.pulse.domain.engine.DailyPlanEngine
import com.pulse.domain.engine.SmartBacklogPlanner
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
    /** Real calendar today; re-checked every minute so the app rolls over at midnight. */
    private val todayFlow = MutableStateFlow(LocalDate.now())
    private var lastFloorComplete = false

    init {
        launchGuarded { repository.ensureSeededFromAssets() }

        viewModelScope.launch {
            while (true) {
                val now = LocalDate.now()
                val prev = todayFlow.value
                if (now != prev) {
                    // If the user was looking at "today", follow the new day.
                    if (selectedDate.value == prev) selectedDate.value = now
                    todayFlow.value = now
                }
                delay(60_000L)
            }
        }

        combine(
            selectedDate,
            repository.planManifest,
            repository.taskProgressMap,
            repository.dayOverridesMap,
            floorShield,
            showCompleted,
            FocusTimerService.timerState,
            todayFlow,
            repository.syncStatus,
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
            val todayDate = arr[7] as LocalDate
            val sync = arr[8] as com.pulse.data.sync.SyncStatus

            if (manifest == null) {
                TodayUiState(selectedDate = date, isLoading = true, sync = sync)
            } else {
                val summary = DailyPlanEngine.computeDayView(date, manifest, progress, overrides, shield)
                val phaseTitle = manifest.phases.firstOrNull { it.id == summary.planDay?.phaseId }?.title.orEmpty()
                val upNext = summary.visibleTasks.firstOrNull { progress[it.id]?.completed != true }
                val todayIso = todayDate.toString()
                val dayByNum = manifest.days.associateBy { it.dayNumber }
                val planStartIso = manifest.days.minOfOrNull { it.localDate } ?: todayIso
                val windowStartIso = maxOf(planStartIso, todayDate.minusDays(BACKLOG_LOOKBACK_DAYS).toString())
                val backlog = if (date != todayDate) {
                    emptyList()
                } else {
                    manifest.tasks.filter { task ->
                        val planned = dayByNum[task.dayNumber]?.localDate ?: return@filter false
                        val effective = effectiveTaskDate(task.id, planned, overrides)
                        effective >= windowStartIso && effective < todayIso &&
                            progress[task.id]?.completed != true
                    }
                }
                val backlogRecs = if (backlog.isEmpty()) {
                    emptyList()
                } else {
                    SmartBacklogPlanner.plan(backlog, todayDate, manifest, progress, overrides)
                }
                val maxCandIso = todayDate.plusDays(BACKLOG_LOOKBACK_DAYS).toString()
                val backlogCandDays = manifest.days
                    .filter { it.localDate in todayIso..maxCandIso && !it.isExamDay }
                    .sortedBy { it.localDate }
                val nextExam = manifest.exams
                    .mapNotNull { ex ->
                        val d = ChronoUnit.DAYS.between(date, LocalDate.parse(ex.localDate))
                        if (d >= 0) d to ex.title else null
                    }
                    .minByOrNull { it.first }
                val countdownStr = nextExam?.let { (d, title) ->
                    if (d == 0L) "امروز: $title" else "${d.toInt().toPersianDigits()} روز تا $title"
                }

                // Saturday-first week containing the selected date, with per-day completion.
                val weekStart = date.minusDays(((date.dayOfWeek.value + 1) % 7).toLong())
                val weekDates = (0L..6L).map { weekStart.plusDays(it) }
                val weekIso = weekDates.map { it.toString() }.toSet()
                val weekTasks = manifest.tasks.mapNotNull { t ->
                    val planned = dayByNum[t.dayNumber]?.localDate ?: return@mapNotNull null
                    val eff = effectiveTaskDate(t.id, planned, overrides)
                    if (eff in weekIso) eff to t else null
                }.groupBy({ it.first }, { it.second })
                val weekStrip = weekDates.mapIndexed { i, d ->
                    val ts = weekTasks[d.toString()].orEmpty()
                    val total = ts.sumOf { it.minutes }
                    val done = ts.filter { progress[it.id]?.completed == true }.sumOf { it.minutes }
                    WeekDayChip(
                        date = d,
                        weekdayLabel = PERSIAN_WEEKDAYS[i],
                        dayOfMonth = JalaliCalendar.fromLocalDate(d).day.toPersianDigits(),
                        completion = if (total > 0) (done.toFloat() / total).coerceIn(0f, 1f) else 0f,
                        hasTasks = ts.isNotEmpty(),
                        isToday = d == todayDate,
                        isSelected = d == date,
                    )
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
                    backlogRecommendations = backlogRecs,
                    backlogCandidateDays = backlogCandDays,
                    allDays = manifest.days,
                    progressMap = progress,
                    completedMinutes = summary.completedMinutes,
                    totalMinutes = summary.totalMinutes,
                    completedFloorMinutes = summary.completedFloorMinutes,
                    totalFloorMinutes = summary.totalFloorMinutes,
                    isFloorComplete = summary.isFloorComplete,
                    timer = timer,
                    isLoading = false,
                    today = todayDate,
                    hasTasksForDay = summary.allTasksForDay.isNotEmpty(),
                    weekStrip = weekStrip,
                    sync = sync,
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
            TodayIntent.JumpToToday -> selectedDate.value = todayFlow.value
            is TodayIntent.SelectDate -> selectedDate.value = intent.date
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
                val dst = todayFlow.value.toString()
                val current = state.value
                val dayByNum = current.allDays.associateBy { it.dayNumber }
                val overrides = repository.dayOverridesMap.first()
                val moves = current.backlogTasks.mapNotNull { t ->
                    val planned = dayByNum[t.dayNumber]?.localDate ?: return@mapNotNull null
                    val src = effectiveTaskDate(t.id, planned, overrides)
                    if (src == dst) return@mapNotNull null
                    repository.moveTaskToDate(src, t.id, dst)
                    src to t.id
                }
                if (moves.isNotEmpty()) {
                    emitEffect(
                        TodayEffect.ShowUndo(
                            "${moves.size.toPersianDigits()} تسک به امروز منتقل شد",
                            TodayIntent.UndoMoves(moves),
                        )
                    )
                }
            }
            is TodayIntent.UndoMoves -> launchGuarded {
                for ((src, taskId) in intent.moves) repository.undoMoveTask(src, taskId)
            }
            is TodayIntent.ApplyBacklogDecisions -> launchGuarded {
                val moves = mutableListOf<Pair<String, Int>>()
                val doneIds = mutableListOf<Int>()
                for (decision in intent.decisions) {
                    when (decision) {
                        is BacklogDecision.Move -> {
                            if (decision.sourceDate != decision.targetDate) {
                                repository.moveTaskToDate(decision.sourceDate, decision.task.id, decision.targetDate)
                                moves += decision.sourceDate to decision.task.id
                            }
                        }
                        is BacklogDecision.MarkDone -> {
                            repository.toggleTaskDone(decision.task.id, true, decision.task.minutes)
                            doneIds += decision.task.id
                        }
                    }
                }
                val count = moves.size + doneIds.size
                if (count > 0) {
                    emitEffect(
                        TodayEffect.ShowUndo(
                            "${count.toPersianDigits()} تسک تنظیم شد",
                            TodayIntent.UndoBacklogDecisions(moves, doneIds),
                        ),
                    )
                }
            }
            is TodayIntent.UndoBacklogDecisions -> launchGuarded {
                for ((src, taskId) in intent.moves) repository.undoMoveTask(src, taskId)
                for (taskId in intent.completedTaskIds) repository.toggleTaskDone(taskId, false, 0)
            }
            is TodayIntent.StartFocus -> launchGuarded {
                FocusTimerService.start(
                    context = appContext,
                    taskId = intent.task.id,
                    title = intent.task.title,
                    subject = intent.task.subject,
                    minutes = intent.customMinutes ?: intent.task.minutes.coerceAtLeast(1),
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
            }
        }
    }
}

/** Backlog only looks this far back, so an old plan doesn't flood today with stale tasks. */
private const val BACKLOG_LOOKBACK_DAYS = 14L

internal fun effectiveTaskDate(
    taskId: Int,
    plannedDate: String,
    overrides: Map<String, com.pulse.domain.model.DayOverride>,
): String = com.pulse.domain.engine.resolveEffectiveTaskDate(taskId, plannedDate, overrides)

/** Saturday-first single-letter weekday labels. */
private val PERSIAN_WEEKDAYS = listOf("ش", "ی", "د", "س", "چ", "پ", "ج")
