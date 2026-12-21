package com.pulse.feature.plan

import androidx.lifecycle.viewModelScope
import com.pulse.core.edition.ContentLocalizer
import com.pulse.core.edition.PassThroughContentLocalizer
import com.pulse.core.mvi.BaseViewModel
import com.pulse.data.calendar.DeviceCalendarRepository
import com.pulse.data.preferences.PulsePreferences
import com.pulse.data.preferences.PulseSettings
import com.pulse.data.sync.PulseRepository
import com.pulse.domain.date.JalaliCalendar
import com.pulse.domain.engine.BurnupPoint
import com.pulse.domain.engine.PlanTimeframe
import com.pulse.domain.engine.RecurrenceEditScope
import com.pulse.domain.engine.RecurrenceEngine
import com.pulse.domain.engine.ResolvedStudyOccurrence
import com.pulse.domain.engine.UniversalPlanEngine
import com.pulse.domain.model.AppError
import com.pulse.domain.model.DayOverride
import com.pulse.domain.model.ExternalCalendarEvent
import com.pulse.domain.model.GoalEvent
import com.pulse.domain.model.ItemCompletion
import com.pulse.domain.model.StudyItem
import com.pulse.domain.model.StudyItemStatus
import com.pulse.domain.model.StudyPlan
import com.pulse.domain.model.Subject
import com.pulse.domain.text.bidiIsolate
import com.pulse.domain.text.toPersianDigits
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

internal const val CAP_STEP_MINUTES = 15
internal const val CAP_MAX_MINUTES = 600
private const val DEFAULT_CAP_MINUTES = 240

enum class PlanViewMode {
    LIST,
    CALENDAR,
    KANBAN,
    REVIEW,
}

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
    val selectedDate: LocalDate = LocalDate.now(),
    val today: LocalDate = LocalDate.now(),
    val timeframe: PlanTimeframe = PlanTimeframe.WEEK,
    val viewMode: PlanViewMode = PlanViewMode.LIST,
    val selectedSubjectId: String? = null,
    val subjects: List<Subject> = emptyList(),
    val goals: List<GoalEvent> = emptyList(),
    val timeframeItems: List<ResolvedStudyOccurrence> = emptyList(),
    val overdueItems: List<ResolvedStudyOccurrence> = emptyList(),
    val selectedDateItems: List<ResolvedStudyOccurrence> = emptyList(),
    val inboxItems: List<ResolvedStudyOccurrence> = emptyList(),
    val dayLoads: Map<String, DayLoad> = emptyMap(),
    val examByDate: Map<String, String> = emptyMap(),
    val selectedDateEvents: List<ExternalCalendarEvent> = emptyList(),
    val calendarEventDates: Set<String> = emptySet(),
    val burnup: List<BurnupPoint> = emptyList(),
    val activePlan: StudyPlan? = null,
    val isLoading: Boolean = true,
)

sealed interface PlanIntent {
    data class SelectDate(val date: LocalDate) : PlanIntent
    data class SetTimeframe(val timeframe: PlanTimeframe) : PlanIntent
    data class SetViewMode(val viewMode: PlanViewMode) : PlanIntent
    data class SelectSubjectFilter(val subjectId: String?) : PlanIntent
    data class UpdateDayCap(val localDate: String, val capMinutes: Int) : PlanIntent
    data class ToggleItem(val itemId: String, val occurrenceKey: String, val completed: Boolean) : PlanIntent
    data class AdvanceKanbanStatus(val itemId: String) : PlanIntent
    data class MoveItem(val itemId: String, val targetDate: String?) : PlanIntent
    data class MoveItems(val itemIds: Set<String>, val targetDate: String?) : PlanIntent
    data object MoveOverdueToToday : PlanIntent
    data class UndoMove(val itemId: String, val previousDate: String?) : PlanIntent
    data class UndoBatchMove(val moves: List<Pair<String, String?>>) : PlanIntent
    data class SaveItem(val item: StudyItem) : PlanIntent
    data class SaveRecurringScoped(
        val edited: StudyItem,
        val occurrenceDate: LocalDate,
        val scope: RecurrenceEditScope,
    ) : PlanIntent
    data class DeleteItem(val itemId: String) : PlanIntent
    data class DeleteRecurringScoped(
        val itemId: String,
        val occurrenceDate: LocalDate,
        val scope: RecurrenceEditScope,
    ) : PlanIntent
    data class SaveSubject(val subject: Subject) : PlanIntent
    data class SaveGoal(val goal: GoalEvent) : PlanIntent
    data class DeleteGoal(val goalId: String) : PlanIntent
}

sealed interface PlanEffect {
    data class ShowMessage(val text: String) : PlanEffect
    data class ShowError(val error: AppError) : PlanEffect
    data class ShowUndo(val text: String, val itemId: String, val previousDate: String?) : PlanEffect
    data class ShowBatchUndo(val text: String, val moves: List<Pair<String, String?>>) : PlanEffect
}

class PlanViewModel(
    private val repository: PulseRepository,
    private val localizer: ContentLocalizer = PassThroughContentLocalizer,
    private val calendarRepository: DeviceCalendarRepository? = null,
    private val prefs: PulsePreferences? = null,
) : BaseViewModel<PlanUiState, PlanIntent, PlanEffect>(PlanUiState()) {

    private val selectedDate = MutableStateFlow(LocalDate.now())
    private val timeframe = MutableStateFlow(PlanTimeframe.WEEK)
    private val viewMode = MutableStateFlow(PlanViewMode.LIST)
    private val subjectFilter = MutableStateFlow<String?>(null)

    init {
        val dataFlow = combine(
            repository.subjects,
            repository.studyItems,
            repository.completionsMap,
            repository.goalEvents,
            repository.activePlan,
        ) { subjects, items, completions, goals, plan ->
            DataBundle(subjects, items, completions, goals, plan)
        }
        val settingsFlow = prefs?.settings ?: flowOf(PulseSettings())
        val calChangesFlow = calendarRepository?.observeCalendarChanges()?.onStart { emit(Unit) } ?: flowOf(Unit)
        val uiControlFlow = combine(
            selectedDate,
            timeframe,
            viewMode,
            subjectFilter,
            repository.dayOverridesMap,
        ) { date, tf, mode, subId, overrides ->
            ControlBundle(date, tf, mode, subId, overrides)
        }

        combine(dataFlow, uiControlFlow, settingsFlow, calChangesFlow) { data, ctrl, settings, _ ->
            buildPlanState(data, ctrl, settings)
        }.onEach { next -> updateState { next } }.launchIn(viewModelScope)
    }

    private suspend fun buildPlanState(
        data: DataBundle,
        ctrl: ControlBundle,
        settings: PulseSettings,
    ): PlanUiState {
        val localizedSubjects = data.subjects
            .filter { !it.isArchived }
            .map { it.copy(name = localizer.localizeSubject(it.name)) }
        val subjectMap = localizedSubjects.associateBy { it.id }
        val localizedItems = data.items
            .filter { it.deletedAt == null && !it.isArchived }
            .map { it.copy(title = localizer.localizeTaskTitle(it.title)) }

        val today = LocalDate.now()
        val filterId = ctrl.subjectId
        val filteredItems = if (filterId == null) {
            localizedItems
        } else {
            localizedItems.filter { it.subjectId == filterId }
        }

        val timeframeItems = UniversalPlanEngine.computeTimeframeItems(
            scope = ctrl.timeframe,
            anchorDate = ctrl.date,
            items = filteredItems,
            completions = data.completions,
            subjects = subjectMap,
        ).sortedWith(
            compareBy<ResolvedStudyOccurrence>(
                { it.occurrenceDate },
                { it.done },
                { it.item.scheduledTime ?: "99:99" },
                { it.item.priority.level },
            ),
        )

        val todayIso = today.toString()
        val overdueItems = filteredItems
            .asSequence()
            .filter { !it.isRecurring && it.scheduledDate != null && it.scheduledDate!! < todayIso }
            .mapNotNull { item ->
                val dateKey = item.scheduledDate ?: return@mapNotNull null
                val comp = data.completions[item.id to dateKey]?.takeIf { it.deletedAt == null }
                val done = comp?.done == true || item.status == StudyItemStatus.DONE
                if (done) return@mapNotNull null
                ResolvedStudyOccurrence(
                    item = item,
                    subject = item.subjectId?.let { subjectMap[it] },
                    occurrenceDate = dateKey,
                    occurrenceKey = dateKey,
                    done = false,
                    actualMinutes = comp?.actualMinutes ?: 0,
                )
            }
            .sortedWith(compareBy({ it.occurrenceDate }, { it.item.priority.level }))
            .toList()

        val selectedDaySnapshot = UniversalPlanEngine.computeDaySnapshot(
            date = ctrl.date,
            items = filteredItems,
            completions = data.completions,
            subjects = subjectMap,
            dayOverride = ctrl.overrides[ctrl.date.toString()],
            defaultDailyCapMinutes = DEFAULT_CAP_MINUTES,
        )

        val inboxItems = filteredItems
            .filter { it.scheduledDate == null && !it.isRecurring }
            .map { item ->
                val comp = data.completions[item.id to "inbox"]?.takeIf { it.deletedAt == null }
                ResolvedStudyOccurrence(
                    item = item,
                    subject = item.subjectId?.let { subjectMap[it] },
                    occurrenceDate = "",
                    occurrenceKey = "inbox",
                    done = comp?.done == true || item.status == StudyItemStatus.DONE,
                    actualMinutes = comp?.actualMinutes ?: 0,
                )
            }

        val startRange = data.plan?.let { runCatching { LocalDate.parse(it.startDate) }.getOrNull() }
            ?: today.minusDays(14)
        val endRange = data.plan?.let { runCatching { LocalDate.parse(it.endDate) }.getOrNull() }
            ?: today.plusDays(45)

        val dayLoads = buildMap {
            var cursor = startRange
            var guard = 0
            while (!cursor.isAfter(endRange) && guard < 120) {
                val iso = cursor.toString()
                val snap = UniversalPlanEngine.computeDaySnapshot(
                    date = cursor,
                    items = localizedItems,
                    completions = data.completions,
                    subjects = subjectMap,
                    dayOverride = ctrl.overrides[iso],
                    defaultDailyCapMinutes = DEFAULT_CAP_MINUTES,
                )
                put(
                    iso,
                    DayLoad(
                        plannedMinutes = snap.plannedMinutes,
                        completedMinutes = snap.completedMinutes,
                        capMinutes = snap.dailyCapMinutes,
                    ),
                )
                cursor = cursor.plusDays(1)
                guard++
            }
        }

        val examByDate = data.goals.associate { it.targetDate to it.title }
        val burnup = UniversalPlanEngine.computeUniversalBurnup(
            today = today,
            activePlan = data.plan,
            items = localizedItems,
            completions = data.completions,
        )

        val allCalEvents = if (calendarRepository != null && settings.calendarSyncEnabled && settings.selectedCalendarIds.isNotEmpty()) {
            calendarRepository.getEventsInRange(startRange, endRange, settings.selectedCalendarIds)
        } else {
            emptyList()
        }
        val zone = ZoneId.systemDefault()
        val selectedEvents = allCalEvents.filter { ev ->
            val evStart = Instant.ofEpochMilli(ev.startEpochMillis).atZone(zone).toLocalDate()
            val evEnd = Instant.ofEpochMilli((ev.endEpochMillis - 1L).coerceAtLeast(ev.startEpochMillis)).atZone(zone).toLocalDate()
            !ctrl.date.isBefore(evStart) && !ctrl.date.isAfter(evEnd)
        }
        val calEventDates = allCalEvents.map { ev ->
            Instant.ofEpochMilli(ev.startEpochMillis).atZone(zone).toLocalDate().toString()
        }.toSet()

        return PlanUiState(
            selectedDate = ctrl.date,
            today = today,
            timeframe = ctrl.timeframe,
            viewMode = ctrl.viewMode,
            selectedSubjectId = filterId,
            subjects = localizedSubjects,
            goals = data.goals,
            timeframeItems = timeframeItems,
            overdueItems = overdueItems,
            selectedDateItems = selectedDaySnapshot.scheduledItems,
            inboxItems = inboxItems,
            dayLoads = dayLoads,
            examByDate = examByDate,
            selectedDateEvents = selectedEvents,
            calendarEventDates = calEventDates,
            burnup = burnup,
            activePlan = data.plan,
            isLoading = false,
        )
    }

    override fun onIntent(intent: PlanIntent) {
        when (intent) {
            is PlanIntent.SelectDate -> selectedDate.value = intent.date
            is PlanIntent.SetTimeframe -> timeframe.value = intent.timeframe
            is PlanIntent.SetViewMode -> viewMode.value = intent.viewMode
            is PlanIntent.SelectSubjectFilter -> subjectFilter.value = intent.subjectId
            is PlanIntent.UpdateDayCap -> launchGuarded {
                repository.updateDayCap(intent.localDate, intent.capMinutes.coerceIn(0, CAP_MAX_MINUTES))
            }
            is PlanIntent.ToggleItem -> launchGuarded {
                repository.toggleItemCompletion(intent.itemId, intent.occurrenceKey, intent.completed)
            }
            is PlanIntent.AdvanceKanbanStatus -> launchGuarded {
                val item = repository.studyItems.first().firstOrNull { it.id == intent.itemId } ?: return@launchGuarded
                val nextStatus = when (item.status) {
                    StudyItemStatus.TODO -> StudyItemStatus.IN_PROGRESS
                    StudyItemStatus.IN_PROGRESS -> StudyItemStatus.DONE
                    StudyItemStatus.DONE -> StudyItemStatus.TODO
                }
                repository.updateItemStatus(item.id, nextStatus)
                if (!item.isRecurring) {
                    val key = item.scheduledDate ?: "inbox"
                    repository.toggleItemCompletion(item.id, key, nextStatus == StudyItemStatus.DONE)
                }
            }
            is PlanIntent.MoveItem -> launchGuarded {
                val item = repository.studyItems.first().firstOrNull { it.id == intent.itemId } ?: return@launchGuarded
                val prevDate = item.scheduledDate
                if (prevDate == intent.targetDate) return@launchGuarded
                repository.moveItemToDate(intent.itemId, intent.targetDate)
                val targetLabel = intent.targetDate?.let {
                    JalaliCalendar.formatShort(LocalDate.parse(it))
                } ?: "صندوق ورودی"
                emitEffect(
                    PlanEffect.ShowUndo(
                        text = "«${item.title.bidiIsolate()}» به $targetLabel منتقل شد",
                        itemId = intent.itemId,
                        previousDate = prevDate,
                    ),
                )
            }
            is PlanIntent.MoveItems -> launchGuarded {
                if (intent.itemIds.isEmpty()) return@launchGuarded
                val allItems = repository.studyItems.first().associateBy { it.id }
                val moves = intent.itemIds.mapNotNull { id ->
                    val item = allItems[id] ?: return@mapNotNull null
                    if (item.scheduledDate == intent.targetDate) return@mapNotNull null
                    repository.moveItemToDate(id, intent.targetDate)
                    id to item.scheduledDate
                }
                if (moves.isEmpty()) return@launchGuarded
                val targetLabel = intent.targetDate?.let {
                    JalaliCalendar.formatShort(LocalDate.parse(it))
                } ?: "صندوق ورودی"
                emitEffect(
                    PlanEffect.ShowBatchUndo(
                        text = "${moves.size.toPersianDigits()} وظیفه به $targetLabel منتقل شد",
                        moves = moves,
                    ),
                )
            }
            PlanIntent.MoveOverdueToToday -> launchGuarded {
                val todayStr = LocalDate.now().toString()
                val overdue = state.value.overdueItems
                if (overdue.isEmpty()) return@launchGuarded
                val moves = overdue.map { occ ->
                    repository.moveItemToDate(occ.item.id, todayStr)
                    occ.item.id to occ.item.scheduledDate
                }
                emitEffect(
                    PlanEffect.ShowBatchUndo(
                        text = "${moves.size.toPersianDigits()} وظیفه عقب‌افتاده به امروز منتقل شد",
                        moves = moves,
                    ),
                )
            }
            is PlanIntent.UndoMove -> launchGuarded {
                repository.moveItemToDate(intent.itemId, intent.previousDate)
            }
            is PlanIntent.UndoBatchMove -> launchGuarded {
                intent.moves.forEach { (id, prevDate) ->
                    repository.moveItemToDate(id, prevDate)
                }
            }
            is PlanIntent.SaveItem -> launchGuarded {
                repository.upsertStudyItem(intent.item)
                emitEffect(PlanEffect.ShowMessage("ذخیره شد"))
            }
            is PlanIntent.SaveRecurringScoped -> launchGuarded {
                val original = repository.studyItems.first().firstOrNull { it.id == intent.edited.id }
                if (original == null) {
                    repository.upsertStudyItem(intent.edited)
                } else {
                    val itemsToSave = RecurrenceEngine.applyScopedEdit(
                        original = original,
                        edited = intent.edited,
                        occurrenceDate = intent.occurrenceDate,
                        scope = intent.scope,
                        newItemId = "item-${java.util.UUID.randomUUID()}",
                        nowMs = System.currentTimeMillis(),
                    )
                    itemsToSave.forEach { repository.upsertStudyItem(it) }
                }
                emitEffect(PlanEffect.ShowMessage("ذخیره شد"))
            }
            is PlanIntent.DeleteItem -> launchGuarded {
                repository.deleteStudyItem(intent.itemId)
                emitEffect(PlanEffect.ShowMessage("حذف شد"))
            }
            is PlanIntent.DeleteRecurringScoped -> launchGuarded {
                val original = repository.studyItems.first().firstOrNull { it.id == intent.itemId } ?: return@launchGuarded
                val updated = RecurrenceEngine.applyScopedDelete(
                    item = original,
                    occurrenceDate = intent.occurrenceDate,
                    scope = intent.scope,
                    nowMs = System.currentTimeMillis(),
                )
                repository.upsertStudyItem(updated)
                val msg = when (intent.scope) {
                    RecurrenceEditScope.THIS_ONLY -> "فقط همین نوبت حذف شد"
                    RecurrenceEditScope.THIS_AND_FUTURE -> "این نوبت و بعدی‌ها حذف شدند"
                    RecurrenceEditScope.ALL -> "همه‌ی موارد حذف شدند"
                }
                emitEffect(PlanEffect.ShowMessage(msg))
            }
            is PlanIntent.SaveSubject -> launchGuarded {
                repository.upsertSubject(intent.subject)
            }
            is PlanIntent.SaveGoal -> launchGuarded {
                repository.upsertGoalEvent(intent.goal)
            }
            is PlanIntent.DeleteGoal -> launchGuarded {
                repository.deleteGoalEvent(intent.goalId)
            }
        }
    }

    private data class DataBundle(
        val subjects: List<Subject>,
        val items: List<StudyItem>,
        val completions: Map<Pair<String, String>, ItemCompletion>,
        val goals: List<GoalEvent>,
        val plan: StudyPlan?,
    )

    private data class ControlBundle(
        val date: LocalDate,
        val timeframe: PlanTimeframe,
        val viewMode: PlanViewMode,
        val subjectId: String?,
        val overrides: Map<String, DayOverride>,
    )
}
