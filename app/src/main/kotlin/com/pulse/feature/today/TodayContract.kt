package com.pulse.feature.today

import com.pulse.data.preferences.PulseSettings
import com.pulse.data.sync.SyncStatus
import com.pulse.domain.date.JalaliCalendar
import com.pulse.domain.engine.RecurrenceEditScope
import com.pulse.domain.engine.ResolvedStudyOccurrence
import com.pulse.domain.model.AppError
import com.pulse.domain.model.ExternalCalendarEvent
import com.pulse.domain.model.GoalEvent
import com.pulse.domain.model.StudyItem
import com.pulse.domain.model.Subject
import com.pulse.system.TimerServiceState
import java.time.LocalDate

data class TodayDayMarker(
    val plannedMinutes: Int = 0,
    val completedMinutes: Int = 0,
    val completedCount: Int = 0,
    val totalCount: Int = 0,
    val examTitle: String? = null,
)

data class TodayUiState(
    val selectedDate: LocalDate = LocalDate.now(),
    val jalaliHeader: String = JalaliCalendar.formatShort(LocalDate.now()),
    val dayNumber: Int? = null,
    val totalPlanDays: Int = 0,
    val phaseTitle: String = "",
    val examBanner: String? = null,
    val nextExamCountdown: String? = null,
    val floorShieldOnly: Boolean = false,
    val showCompleted: Boolean = false,
    val occurrences: List<ResolvedStudyOccurrence> = emptyList(),
    val upNextOccurrence: ResolvedStudyOccurrence? = null,
    val upNextCandidateCount: Int = 0,
    val overdueOccurrences: List<ResolvedStudyOccurrence> = emptyList(),
    val inboxCount: Int = 0,
    val subjects: List<Subject> = emptyList(),
    val goals: List<GoalEvent> = emptyList(),
    val completedMinutes: Int = 0,
    val totalMinutes: Int = 0,
    val completedFloorMinutes: Int = 0,
    val totalFloorMinutes: Int = 0,
    val dailyCapMinutes: Int = 240,
    val isFloorComplete: Boolean = false,
    val isDemoMode: Boolean = false,
    val showOnboarding: Boolean = false,
    val enablePrivateSync: Boolean = false,
    val timer: TimerServiceState = TimerServiceState(),
    val ambientNoiseMode: String = "off",
    val isLoading: Boolean = true,
    /** Real calendar today (rolls over at midnight). */
    val today: LocalDate = LocalDate.now(),
    /** Whether the selected day has any planned/recurring items at all. */
    val hasTasksForDay: Boolean = false,
    val weekStrip: List<WeekDayChip> = emptyList(),
    val calendarDays: Map<String, TodayDayMarker> = emptyMap(),
    val calendarEvents: List<ExternalCalendarEvent> = emptyList(),
    val calendarEventDates: Set<String> = emptySet(),
    val settings: PulseSettings = PulseSettings(),
    val sync: SyncStatus = SyncStatus(),
) {
    val isToday: Boolean get() = selectedDate == today
    val progressFraction: Float
        get() = if (totalMinutes <= 0) 0f else (completedMinutes.toFloat() / totalMinutes).coerceIn(0f, 1f)
}

sealed interface TodayIntent {
    data class ShiftDay(val deltaDays: Long) : TodayIntent
    data object JumpToToday : TodayIntent
    data class SelectDate(val date: LocalDate) : TodayIntent
    data object ToggleFloorShield : TodayIntent
    data object ToggleShowCompleted : TodayIntent
    data object CycleNextAction : TodayIntent
    data class ToggleItem(
        val itemId: String,
        val occurrenceKey: String,
        val completed: Boolean,
    ) : TodayIntent
    data class MoveItemToDate(val itemId: String, val targetDate: String?) : TodayIntent
    data class UndoItemMoves(val moves: List<Pair<String, String?>>) : TodayIntent
    data class SaveStudyItem(val item: StudyItem) : TodayIntent
    data class SaveRecurringScoped(
        val edited: StudyItem,
        val occurrenceDate: LocalDate,
        val scope: RecurrenceEditScope,
    ) : TodayIntent
    data class DeleteStudyItem(val itemId: String) : TodayIntent
    data class DeleteRecurringScoped(
        val itemId: String,
        val occurrenceDate: LocalDate,
        val scope: RecurrenceEditScope,
    ) : TodayIntent
    data class SkipOccurrence(val itemId: String, val date: LocalDate) : TodayIntent
    data class UndoSkipOccurrence(val itemId: String, val date: LocalDate) : TodayIntent
    data class SaveSubject(val subject: Subject) : TodayIntent
    data class SaveGoal(val goal: GoalEvent) : TodayIntent
    data object PullBacklogToToday : TodayIntent
    data class ApplyBacklogDecisions(val decisions: List<UniversalBacklogDecision>) : TodayIntent
    data class UndoBacklogDecisions(
        val moves: List<Pair<String, String?>>,
        val completedItems: List<Pair<String, String>>,
    ) : TodayIntent
    data class StartFocus(
        val occurrence: ResolvedStudyOccurrence,
        val customMinutes: Int? = null,
    ) : TodayIntent
    data class StartPomodoro(
        val occurrence: ResolvedStudyOccurrence? = null,
        val workMinutes: Int = 25,
        val shortBreakMinutes: Int = 5,
        val longBreakMinutes: Int = 15,
        val totalRounds: Int = 4,
    ) : TodayIntent
    data object SkipBreak : TodayIntent
    data object TogglePauseTimer : TodayIntent
    data object Add1MinTimer : TodayIntent
    data object Add5MinTimer : TodayIntent
    data object FinishTimer : TodayIntent
    data object CancelTimer : TodayIntent
    data class SetAmbientNoise(val mode: String) : TodayIntent
    data object SyncNow : TodayIntent
    data class SetDemoMode(val enabled: Boolean) : TodayIntent
    data object CompleteOnboarding : TodayIntent
    data class OnboardingSetDarkMode(val mode: String) : TodayIntent
    data class OnboardingSetAccentPreset(val preset: String) : TodayIntent
    data class OnboardingSetReviewBox(val enabled: Boolean) : TodayIntent
    data class OnboardingSetCalendarSync(val enabled: Boolean) : TodayIntent
}

sealed interface TodayEffect {
    data object PlayFloorCelebrationHaptic : TodayEffect
    data class OpenTimer(val itemId: String?) : TodayEffect
    data class ShowMessage(val text: String) : TodayEffect
    data class ShowUndo(val text: String, val undo: TodayIntent) : TodayEffect
    data class ShowError(val error: AppError) : TodayEffect
}

sealed interface UniversalBacklogDecision {
    val occurrence: ResolvedStudyOccurrence

    data class Move(
        override val occurrence: ResolvedStudyOccurrence,
        val targetDate: String,
    ) : UniversalBacklogDecision

    data class MarkDone(
        override val occurrence: ResolvedStudyOccurrence,
    ) : UniversalBacklogDecision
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
    val isRedDay: Boolean = false,
    val holidayTitle: String? = null,
)
