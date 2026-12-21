package com.pulse.feature.today

import android.content.Context
import androidx.lifecycle.viewModelScope
import com.pulse.core.edition.ContentLocalizer
import com.pulse.core.edition.EditionConfig
import com.pulse.core.edition.PassThroughContentLocalizer
import com.pulse.core.mvi.BaseViewModel
import com.pulse.data.calendar.DeviceCalendarRepository
import com.pulse.data.preferences.PulsePreferences
import com.pulse.data.preferences.PulseSettings
import com.pulse.data.sync.PulseRepository
import com.pulse.data.sync.SyncStatus
import com.pulse.domain.date.IranianHolidays
import com.pulse.domain.date.JalaliCalendar
import com.pulse.domain.engine.NextActionSelector
import com.pulse.domain.engine.RecurrenceEngine
import com.pulse.domain.engine.ResolvedStudyOccurrence
import com.pulse.domain.engine.UniversalPlanEngine
import com.pulse.domain.model.DayOverride
import com.pulse.domain.model.ExternalCalendarEvent
import com.pulse.domain.model.GoalEvent
import com.pulse.domain.model.ItemCompletion
import com.pulse.domain.model.StudyItem
import com.pulse.domain.model.StudyPlan
import com.pulse.domain.model.Subject
import com.pulse.domain.model.TaskPriority
import com.pulse.domain.text.toPersianDigits
import com.pulse.system.FocusTimerService
import com.pulse.system.PulseAudioEngine
import com.pulse.system.TimerServiceState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

class TodayViewModel(
    private val appContext: Context,
    private val repository: PulseRepository,
    private val prefs: PulsePreferences? = null,
    private val audio: PulseAudioEngine? = null,
    private val editionConfig: EditionConfig = EditionConfig(
        isPersonal = false,
        enablePrivateSync = false,
        enableMedofast = false,
        seedPersonalPlan = false,
        defaultWorkerUrl = "",
    ),
    private val localizer: ContentLocalizer = PassThroughContentLocalizer,
    private val calendarRepository: DeviceCalendarRepository? = null,
) : BaseViewModel<TodayUiState, TodayIntent, TodayEffect>(TodayUiState()) {

    private val floorShield = MutableStateFlow(false)
    private val showCompleted = MutableStateFlow(false)
    private val nextActionCycleIndex = MutableStateFlow(0)
    private val selectedDate = MutableStateFlow(LocalDate.now())
    private val todayFlow = MutableStateFlow(LocalDate.now())
    private var lastFloorComplete = false

    init {
        launchGuarded { repository.ensureSeededFromEdition() }

        viewModelScope.launch {
            while (true) {
                val now = LocalDate.now()
                val prev = todayFlow.value
                if (now != prev) {
                    if (selectedDate.value == prev) selectedDate.value = now
                    todayFlow.value = now
                }
                delay(60_000L)
            }
        }

        val settingsFlow = prefs?.settings ?: flowOf(PulseSettings())
        val baseFlow = combine(
            selectedDate,
            repository.subjects,
            repository.studyItems,
            repository.completionsMap,
            repository.goalEvents,
        ) { date, subjects, items, completions, goals ->
            BaseInputs(date, subjects, items, completions, goals)
        }
        val metaFlow = combine(
            repository.activePlan,
            repository.dayOverridesMap,
            floorShield,
            showCompleted,
            FocusTimerService.timerState
                .map { it.copy(remainingSeconds = 0) }
                .distinctUntilChanged(),
        ) { plan, overrides, shield, showDone, timer ->
            MetaInputs(plan, overrides, shield, showDone, timer)
        }
        val calChangesFlow = calendarRepository?.observeCalendarChanges()?.onStart { emit(Unit) } ?: flowOf(Unit)
        val envFlow = combine(
            todayFlow,
            repository.syncStatus,
            settingsFlow,
            calChangesFlow,
            nextActionCycleIndex,
        ) { todayDate, sync, settings, _, cycleIdx ->
            EnvInputs(todayDate, sync, settings, cycleIdx)
        }

        combine(baseFlow, metaFlow, envFlow) { base, meta, env ->
            buildUiState(base, meta, env)
        }.onEach { next ->
            if (next.isFloorComplete && !lastFloorComplete) {
                emitEffect(TodayEffect.PlayFloorCelebrationHaptic)
            }
            lastFloorComplete = next.isFloorComplete
            updateState { next }
        }.launchIn(viewModelScope)
    }

    private suspend fun buildUiState(
        base: BaseInputs,
        meta: MetaInputs,
        env: EnvInputs,
    ): TodayUiState {
        val date = base.date
        val todayDate = env.todayDate
        val settings = env.settings
        val localizedSubjects = base.subjects.map { s ->
            s.copy(name = localizer.localizeSubject(s.name))
        }
        val subjectMap = localizedSubjects.associateBy { it.id }
        val localizedItems = base.items.map { item ->
            item.copy(title = localizer.localizeTaskTitle(item.title))
        }
        val dateIso = date.toString()
        val dayOverride = meta.overrides[dateIso]
        val defaultCap = meta.plan?.dailyCapMinutes ?: 240

        val snapshot = UniversalPlanEngine.computeDaySnapshot(
            date = date,
            items = localizedItems,
            completions = base.completions,
            subjects = subjectMap,
            dayOverride = dayOverride,
            defaultDailyCapMinutes = defaultCap,
        )

        val visibleOccurrences = if (meta.shield) {
            snapshot.scheduledItems.filter { it.item.priority == TaskPriority.ESSENTIAL }
        } else {
            snapshot.scheduledItems
        }

        val rankedNext = NextActionSelector.rankedCandidates(
            candidates = visibleOccurrences,
            selectedDate = date,
            today = todayDate,
            nowTime = java.time.LocalTime.now(),
        )
        val upNext = NextActionSelector.select(
            candidates = visibleOccurrences,
            selectedDate = date,
            today = todayDate,
            nowTime = java.time.LocalTime.now(),
            cycleIndex = env.nextActionCycleIndex,
        )
        val overdue = if (date == todayDate) snapshot.overdueItems else emptyList()

        val goalForDay = base.goals.firstOrNull { it.targetDate == dateIso }?.title
        val nextGoal = base.goals
            .filter { it.isPrimaryCountdown }
            .mapNotNull { g ->
                val d = runCatching { ChronoUnit.DAYS.between(date, LocalDate.parse(g.targetDate)) }.getOrNull()
                if (d != null && d >= 0) d to g.title else null
            }
            .minByOrNull { it.first }
        val countdownStr = nextGoal?.let { (d, title) ->
            if (d == 0L) "امروز: $title" else "${d.toInt().toPersianDigits()} روز تا $title"
        }

        val planTotalDays = meta.plan?.let { p ->
            val start = runCatching { LocalDate.parse(p.startDate) }.getOrNull()
            val end = runCatching { LocalDate.parse(p.endDate) }.getOrNull()
            if (start != null && end != null) ChronoUnit.DAYS.between(start, end).toInt().coerceAtLeast(0) + 1 else 0
        } ?: 0
        val planDayIndex = meta.plan?.let { p ->
            val start = runCatching { LocalDate.parse(p.startDate) }.getOrNull() ?: return@let null
            val idx = ChronoUnit.DAYS.between(start, date).toInt() + 1
            if (idx in 1..planTotalDays) idx else null
        }

        // Saturday-first week strip
        val weekStart = date.minusDays(((date.dayOfWeek.value + 1) % 7).toLong())
        val weekDates = (0L..6L).map { weekStart.plusDays(it) }
        val weekStrip = weekDates.mapIndexed { i, d ->
            val daySnap = UniversalPlanEngine.computeDaySnapshot(
                date = d,
                items = localizedItems,
                completions = base.completions,
                subjects = subjectMap,
                dayOverride = meta.overrides[d.toString()],
                defaultDailyCapMinutes = defaultCap,
            )
            WeekDayChip(
                date = d,
                weekdayLabel = PERSIAN_WEEKDAYS[i],
                dayOfMonth = JalaliCalendar.fromLocalDate(d).day.toPersianDigits(),
                completion = daySnap.progressFraction,
                hasTasks = daySnap.scheduledItems.isNotEmpty(),
                isToday = d == todayDate,
                isSelected = d == date,
                isRedDay = IranianHolidays.isRedDay(d),
                holidayTitle = IranianHolidays.officialHolidayTitle(d),
            )
        }

        // Calendar markers across -35..+45 days + goal dates
        val goalByIso = base.goals.associateBy { it.targetDate }
        val calendarDates = buildSet {
            (-35L..45L).forEach { add(date.plusDays(it)) }
            base.goals.forEach { g -> runCatching { LocalDate.parse(g.targetDate) }.getOrNull()?.let(::add) }
        }
        val calendarDays = calendarDates.associate { d ->
            val iso = d.toString()
            val daySnap = UniversalPlanEngine.computeDaySnapshot(
                date = d,
                items = localizedItems,
                completions = base.completions,
                subjects = subjectMap,
                dayOverride = meta.overrides[iso],
                defaultDailyCapMinutes = defaultCap,
            )
            iso to TodayDayMarker(
                plannedMinutes = daySnap.plannedMinutes,
                completedMinutes = daySnap.completedMinutes,
                completedCount = daySnap.scheduledItems.count { it.done },
                totalCount = daySnap.scheduledItems.size,
                examTitle = goalByIso[iso]?.title,
            )
        }

        val showOnboarding = !editionConfig.isPersonal &&
            !settings.hasCompletedOnboarding &&
            !settings.isDemoMode &&
            base.items.isEmpty()

        val allCalEvents = if (calendarRepository != null && settings.calendarSyncEnabled && settings.selectedCalendarIds.isNotEmpty()) {
            calendarRepository.getEventsInRange(
                startDate = date.minusDays(35),
                endDate = date.plusDays(45),
                calendarIds = settings.selectedCalendarIds,
            )
        } else {
            emptyList()
        }
        val zone = ZoneId.systemDefault()
        val selectedEvents = allCalEvents.filter { ev ->
            val evStart = Instant.ofEpochMilli(ev.startEpochMillis).atZone(zone).toLocalDate()
            val evEnd = Instant.ofEpochMilli((ev.endEpochMillis - 1L).coerceAtLeast(ev.startEpochMillis)).atZone(zone).toLocalDate()
            !date.isBefore(evStart) && !date.isAfter(evEnd)
        }
        val calEventDates = allCalEvents.map { ev ->
            Instant.ofEpochMilli(ev.startEpochMillis).atZone(zone).toLocalDate().toString()
        }.toSet()

        return TodayUiState(
            selectedDate = date,
            jalaliHeader = JalaliCalendar.fromLocalDate(date).formatLongPersian(),
            dayNumber = planDayIndex,
            totalPlanDays = planTotalDays,
            phaseTitle = meta.plan?.title.orEmpty(),
            examBanner = goalForDay,
            nextExamCountdown = countdownStr,
            floorShieldOnly = meta.shield,
            showCompleted = meta.showDone,
            occurrences = visibleOccurrences,
            upNextOccurrence = upNext,
            upNextCandidateCount = rankedNext.size,
            overdueOccurrences = overdue,
            inboxCount = snapshot.inboxCount,
            subjects = localizedSubjects.filter { !it.isArchived },
            goals = base.goals,
            completedMinutes = snapshot.completedMinutes,
            totalMinutes = snapshot.plannedMinutes,
            completedFloorMinutes = snapshot.essentialCompletedMinutes,
            totalFloorMinutes = snapshot.essentialTotalMinutes,
            dailyCapMinutes = snapshot.dailyCapMinutes,
            isFloorComplete = snapshot.isEssentialComplete,
            isDemoMode = settings.isDemoMode,
            showOnboarding = showOnboarding,
            enablePrivateSync = editionConfig.enablePrivateSync,
            timer = meta.timer,
            ambientNoiseMode = settings.ambientNoiseMode,
            isLoading = false,
            today = todayDate,
            hasTasksForDay = snapshot.scheduledItems.isNotEmpty(),
            weekStrip = weekStrip,
            calendarDays = calendarDays,
            calendarEvents = selectedEvents,
            calendarEventDates = calEventDates,
            settings = env.settings,
            sync = env.sync,
        )
    }

    override fun onIntent(intent: TodayIntent) {
        when (intent) {
            is TodayIntent.ShiftDay -> {
                selectedDate.value = selectedDate.value.plusDays(intent.deltaDays)
                nextActionCycleIndex.value = 0
            }
            TodayIntent.JumpToToday -> {
                selectedDate.value = todayFlow.value
                nextActionCycleIndex.value = 0
            }
            is TodayIntent.SelectDate -> {
                selectedDate.value = intent.date
                nextActionCycleIndex.value = 0
            }
            TodayIntent.ToggleFloorShield -> {
                floorShield.value = !floorShield.value
                nextActionCycleIndex.value = 0
            }
            TodayIntent.ToggleShowCompleted -> showCompleted.value = !showCompleted.value
            TodayIntent.CycleNextAction -> nextActionCycleIndex.value += 1
            is TodayIntent.ToggleItem -> launchGuarded(
                onError = { launchGuarded { emitEffect(TodayEffect.ShowError(it)) } }
            ) {
                repository.toggleItemCompletion(intent.itemId, intent.occurrenceKey, intent.completed)
                if (intent.completed) {
                    val soundOn = prefs?.settings?.first()?.soundEffectsEnabled ?: false
                    if (soundOn) audio?.playTaskDone()
                    emitEffect(
                        TodayEffect.ShowUndo(
                            "وظیفه انجام شد",
                            TodayIntent.ToggleItem(intent.itemId, intent.occurrenceKey, false),
                        ),
                    )
                }
            }
            is TodayIntent.MoveItemToDate -> launchGuarded {
                val prevDate = repository.studyItems.first().firstOrNull { it.id == intent.itemId }?.scheduledDate
                repository.moveItemToDate(intent.itemId, intent.targetDate)
                emitEffect(TodayEffect.ShowUndo("وظیفه منتقل شد", TodayIntent.UndoItemMoves(listOf(intent.itemId to prevDate))))
            }
            is TodayIntent.UndoItemMoves -> launchGuarded {
                for ((itemId, prevDate) in intent.moves) {
                    repository.moveItemToDate(itemId, prevDate)
                }
            }
            is TodayIntent.SaveStudyItem -> launchGuarded {
                repository.upsertStudyItem(intent.item)
                emitEffect(TodayEffect.ShowMessage("ذخیره شد"))
            }
            is TodayIntent.SaveRecurringScoped -> launchGuarded {
                val original = repository.studyItems.first().firstOrNull { it.id == intent.edited.id }
                if (original == null) {
                    repository.upsertStudyItem(intent.edited)
                } else {
                    val itemsToSave = com.pulse.domain.engine.RecurrenceEngine.applyScopedEdit(
                        original = original,
                        edited = intent.edited,
                        occurrenceDate = intent.occurrenceDate,
                        scope = intent.scope,
                        newItemId = "item-${java.util.UUID.randomUUID()}",
                        nowMs = System.currentTimeMillis(),
                    )
                    itemsToSave.forEach { repository.upsertStudyItem(it) }
                }
                emitEffect(TodayEffect.ShowMessage("ذخیره شد"))
            }
            is TodayIntent.DeleteStudyItem -> launchGuarded {
                repository.deleteStudyItem(intent.itemId)
                emitEffect(TodayEffect.ShowMessage("وظیفه حذف شد"))
            }
            is TodayIntent.DeleteRecurringScoped -> launchGuarded {
                val original = repository.studyItems.first().firstOrNull { it.id == intent.itemId } ?: return@launchGuarded
                val updated = com.pulse.domain.engine.RecurrenceEngine.applyScopedDelete(
                    item = original,
                    occurrenceDate = intent.occurrenceDate,
                    scope = intent.scope,
                    nowMs = System.currentTimeMillis(),
                )
                repository.upsertStudyItem(updated)
                val msg = when (intent.scope) {
                    com.pulse.domain.engine.RecurrenceEditScope.THIS_ONLY -> "فقط همین نوبت حذف شد"
                    com.pulse.domain.engine.RecurrenceEditScope.THIS_AND_FUTURE -> "این نوبت و بعدی‌ها حذف شدند"
                    com.pulse.domain.engine.RecurrenceEditScope.ALL -> "همه‌ی موارد حذف شدند"
                }
                emitEffect(TodayEffect.ShowMessage(msg))
            }
            is TodayIntent.SkipOccurrence -> launchGuarded {
                val item = repository.studyItems.first().firstOrNull { it.id == intent.itemId } ?: return@launchGuarded
                val updated = com.pulse.domain.engine.RecurrenceEngine.skipOccurrence(item, intent.date)
                repository.upsertStudyItem(updated)
                emitEffect(
                    TodayEffect.ShowUndo(
                        "این نوبت رد شد",
                        TodayIntent.UndoSkipOccurrence(intent.itemId, intent.date),
                    ),
                )
            }
            is TodayIntent.UndoSkipOccurrence -> launchGuarded {
                val item = repository.studyItems.first().firstOrNull { it.id == intent.itemId } ?: return@launchGuarded
                val restored = com.pulse.domain.engine.RecurrenceEngine.unskipOccurrence(item, intent.date)
                repository.upsertStudyItem(restored)
            }
            is TodayIntent.SaveSubject -> launchGuarded {
                repository.upsertSubject(intent.subject)
            }
            is TodayIntent.SaveGoal -> launchGuarded {
                repository.upsertGoalEvent(intent.goal)
            }
            TodayIntent.PullBacklogToToday -> launchGuarded {
                val dst = todayFlow.value.toString()
                val overdue = state.value.overdueOccurrences
                val moves = overdue.mapNotNull { occ ->
                    val prev = occ.item.scheduledDate ?: return@mapNotNull null
                    if (prev == dst) return@mapNotNull null
                    repository.moveItemToDate(occ.item.id, dst)
                    occ.item.id to prev
                }
                if (moves.isNotEmpty()) {
                    emitEffect(
                        TodayEffect.ShowUndo(
                            "${moves.size.toPersianDigits()} وظیفه به امروز منتقل شد",
                            TodayIntent.UndoItemMoves(moves),
                        ),
                    )
                }
            }
            is TodayIntent.ApplyBacklogDecisions -> launchGuarded {
                val moves = mutableListOf<Pair<String, String?>>()
                val doneItems = mutableListOf<Pair<String, String>>()
                for (decision in intent.decisions) {
                    val item = decision.occurrence.item
                    when (decision) {
                        is UniversalBacklogDecision.Move -> {
                            if (item.scheduledDate != decision.targetDate) {
                                moves += item.id to item.scheduledDate
                                repository.moveItemToDate(item.id, decision.targetDate)
                            }
                        }
                        is UniversalBacklogDecision.MarkDone -> {
                            val key = decision.occurrence.occurrenceKey
                            repository.toggleItemCompletion(item.id, key, true, item.estimatedMinutes)
                            doneItems += item.id to key
                        }
                    }
                }
                val count = moves.size + doneItems.size
                if (count > 0) {
                    emitEffect(
                        TodayEffect.ShowUndo(
                            "${count.toPersianDigits()} وظیفه تنظیم شد",
                            TodayIntent.UndoBacklogDecisions(moves, doneItems),
                        ),
                    )
                }
            }
            is TodayIntent.UndoBacklogDecisions -> launchGuarded {
                for ((itemId, prevDate) in intent.moves) {
                    repository.moveItemToDate(itemId, prevDate)
                }
                for ((itemId, key) in intent.completedItems) {
                    repository.toggleItemCompletion(itemId, key, false, 0)
                }
            }
            is TodayIntent.StartFocus -> launchGuarded {
                val occ = intent.occurrence
                FocusTimerService.start(
                    context = appContext,
                    taskId = occ.item.legacyTaskId,
                    title = occ.item.title,
                    subject = occ.subject?.name ?: "عمومی",
                    minutes = intent.customMinutes ?: occ.item.estimatedMinutes.coerceAtLeast(1),
                    itemId = occ.item.id,
                    occurrenceKey = occ.occurrenceKey,
                )
                emitEffect(TodayEffect.OpenTimer(occ.item.id))
            }
            is TodayIntent.StartPomodoro -> launchGuarded {
                val occ = intent.occurrence
                FocusTimerService.startPomodoro(
                    context = appContext,
                    taskId = occ?.item?.legacyTaskId,
                    title = occ?.item?.title ?: "مطالعه آزاد پومودورو",
                    subject = occ?.subject?.name ?: "عمومی",
                    workMinutes = intent.workMinutes,
                    shortBreakMinutes = intent.shortBreakMinutes,
                    longBreakMinutes = intent.longBreakMinutes,
                    totalRounds = intent.totalRounds,
                    itemId = occ?.item?.id,
                    occurrenceKey = occ?.occurrenceKey,
                )
                emitEffect(TodayEffect.OpenTimer(occ?.item?.id))
            }
            TodayIntent.SkipBreak -> FocusTimerService.skipBreak(appContext)
            TodayIntent.TogglePauseTimer -> FocusTimerService.togglePause(appContext)
            TodayIntent.Add1MinTimer -> FocusTimerService.add1Min(appContext)
            TodayIntent.Add5MinTimer -> FocusTimerService.add5Min(appContext)
            TodayIntent.FinishTimer -> FocusTimerService.finish(appContext)
            TodayIntent.CancelTimer -> FocusTimerService.stop(appContext)
            is TodayIntent.SetAmbientNoise -> launchGuarded {
                prefs?.setAmbientNoiseMode(intent.mode)
                FocusTimerService.syncAmbient(appContext)
            }
            TodayIntent.SyncNow -> launchGuarded(
                onError = { launchGuarded { emitEffect(TodayEffect.ShowError(it)) } }
            ) {
                repository.syncNow()
            }
            is TodayIntent.SetDemoMode -> launchGuarded {
                repository.setDemoMode(intent.enabled)
                if (!intent.enabled) {
                    prefs?.setOnboardingDone(true)
                }
            }
            TodayIntent.CompleteOnboarding -> launchGuarded {
                prefs?.setOnboardingDone(true)
            }
            is TodayIntent.OnboardingSetDarkMode -> launchGuarded {
                prefs?.setDarkMode(intent.mode)
            }
            is TodayIntent.OnboardingSetAccentPreset -> launchGuarded {
                prefs?.setAccentPreset(intent.preset)
            }
            is TodayIntent.OnboardingSetReviewBox -> launchGuarded {
                prefs?.setReviewBoxEnabled(intent.enabled)
            }
            is TodayIntent.OnboardingSetCalendarSync -> launchGuarded {
                prefs?.setCalendarSyncEnabled(intent.enabled)
                if (intent.enabled && calendarRepository?.hasReadPermission() == true) {
                    val cals = calendarRepository.listDeviceCalendars()
                    if (cals.isNotEmpty()) {
                        prefs?.setSelectedCalendarIds(cals.map { it.id }.toSet())
                    }
                }
            }
        }
    }

    private data class BaseInputs(
        val date: LocalDate,
        val subjects: List<Subject>,
        val items: List<StudyItem>,
        val completions: Map<Pair<String, String>, ItemCompletion>,
        val goals: List<GoalEvent>,
    )

    private data class MetaInputs(
        val plan: StudyPlan?,
        val overrides: Map<String, DayOverride>,
        val shield: Boolean,
        val showDone: Boolean,
        val timer: TimerServiceState,
    )

    private data class EnvInputs(
        val todayDate: LocalDate,
        val sync: SyncStatus,
        val settings: PulseSettings,
        val nextActionCycleIndex: Int = 0,
    )
}

private val PERSIAN_WEEKDAYS = listOf("ش", "ی", "د", "س", "چ", "پ", "ج")
