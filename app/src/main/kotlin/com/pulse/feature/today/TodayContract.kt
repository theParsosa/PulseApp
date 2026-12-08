package com.pulse.feature.today

import com.pulse.domain.date.JalaliCalendar
import com.pulse.domain.engine.BacklogRecommendation
import com.pulse.domain.model.AppError
import com.pulse.domain.model.PlanDay
import com.pulse.domain.model.StudyTask
import com.pulse.domain.model.TaskProgress
import com.pulse.system.TimerServiceState
import java.time.LocalDate

data class TodayUiState(
    val selectedDate: LocalDate = LocalDate.now(),
    val jalaliHeader: String = JalaliCalendar.formatShort(LocalDate.now()),
    val dayNumber: Int? = null,
    val phaseTitle: String = "",
    val examBanner: String? = null,
    val nextExamCountdown: String? = null,
    val floorShieldOnly: Boolean = false,
    val showCompleted: Boolean = false,
    val tasks: List<StudyTask> = emptyList(),
    val upNextTask: StudyTask? = null,
    val backlogTasks: List<StudyTask> = emptyList(),
    val backlogRecommendations: List<BacklogRecommendation> = emptyList(),
    val backlogCandidateDays: List<PlanDay> = emptyList(),
    val allDays: List<PlanDay> = emptyList(),
    val progressMap: Map<Int, TaskProgress> = emptyMap(),
    val completedMinutes: Int = 0,
    val totalMinutes: Int = 0,
    val completedFloorMinutes: Int = 0,
    val totalFloorMinutes: Int = 0,
    val isFloorComplete: Boolean = false,
    val timer: TimerServiceState = TimerServiceState(),
    val isLoading: Boolean = true,
    /** Real calendar today (rolls over at midnight). */
    val today: LocalDate = LocalDate.now(),
    /** Whether the selected day has any planned/moved tasks at all (rest day vs. all done). */
    val hasTasksForDay: Boolean = false,
    val weekStrip: List<WeekDayChip> = emptyList(),
    val sync: com.pulse.data.sync.SyncStatus = com.pulse.data.sync.SyncStatus(),
) {
    val isToday: Boolean get() = selectedDate == today
    val progressFraction: Float
        get() = if (totalMinutes <= 0) 0f else (completedMinutes.toFloat() / totalMinutes).coerceIn(0f, 1f)
}

sealed interface TodayIntent {
    data class ShiftDay(val deltaDays: Long) : TodayIntent
    data object JumpToToday : TodayIntent
    data class SelectDate(val date: LocalDate) : TodayIntent
    /** Undo of one or more moves: (sourceDate ISO, taskId). */
    data class UndoMoves(val moves: List<Pair<String, Int>>) : TodayIntent
    data object ToggleFloorShield : TodayIntent
    data object ToggleShowCompleted : TodayIntent
    data class ToggleTask(val taskId: Int, val completed: Boolean) : TodayIntent
    data class MoveTaskToDate(val task: StudyTask, val targetDate: String) : TodayIntent
    data object PullBacklogToToday : TodayIntent
    data class ApplyBacklogDecisions(val decisions: List<BacklogDecision>) : TodayIntent
    data class UndoBacklogDecisions(
        val moves: List<Pair<String, Int>>,
        val completedTaskIds: List<Int>,
    ) : TodayIntent
    data class StartFocus(val task: StudyTask, val customMinutes: Int? = null) : TodayIntent
    data object TogglePauseTimer : TodayIntent
    data object Add5MinTimer : TodayIntent
    data object FinishTimer : TodayIntent
    data object SyncNow : TodayIntent
}

sealed interface TodayEffect {
    data object PlayFloorCelebrationHaptic : TodayEffect
    data class OpenTimer(val taskId: Int) : TodayEffect
    data class ShowMessage(val text: String) : TodayEffect
    data class ShowUndo(val text: String, val undo: TodayIntent) : TodayEffect
    data class ShowError(val error: AppError) : TodayEffect
}

/** Per-task user decision inside the Smart Backlog Recovery sheet. */
sealed interface BacklogDecision {
    val task: StudyTask
    data class Move(
        override val task: StudyTask,
        val sourceDate: String,
        val targetDate: String,
    ) : BacklogDecision

    data class MarkDone(override val task: StudyTask) : BacklogDecision
}

/** One cell of the Saturday-first week strip. */
data class WeekDayChip(
    val date: LocalDate,
    val weekdayLabel: String,
    val dayOfMonth: String,
    /** Completed minutes / total minutes, 0..1. */
    val completion: Float,
    val hasTasks: Boolean,
    val isToday: Boolean,
    val isSelected: Boolean,
)
