package com.pulse.feature.plan

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material3.FilledTonalButton
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.HorizontalDivider
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.BorderStroke
import com.pulse.ui.designsystem.PulseShapes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material.icons.rounded.ViewKanban
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pulse.domain.date.JalaliCalendar
import com.pulse.domain.engine.PlanTimeframe
import com.pulse.domain.engine.ResolvedStudyOccurrence
import com.pulse.domain.model.GoalEvent
import com.pulse.domain.model.StudyItem
import com.pulse.domain.model.StudyItemStatus
import com.pulse.domain.model.TaskPriority
import com.pulse.domain.text.bidiIsolate
import com.pulse.domain.text.toPersianDigits
import com.pulse.domain.text.toPersianDuration
import com.pulse.domain.text.toPersianDurationCompact
import com.pulse.feature.ai.AiAssistantSheet
import com.pulse.feature.ai.AiAssistantViewModel
import com.pulse.feature.common.GoalEditorSheet
import com.pulse.feature.common.SubjectManagerSheet
import com.pulse.feature.common.TaskEditorSheet
import com.pulse.feature.common.subjectPaletteFor
import com.pulse.ui.designsystem.PulseDatePickerDialog
import com.pulse.ui.designsystem.PulseHaptics
import com.pulse.ui.designsystem.reveal
import com.pulse.ui.designsystem.segmentedItemShape
import com.pulse.ui.designsystem.tabular
import java.time.LocalDate

@Composable
fun PlanRoute(
    viewModel: PlanViewModel,
    onOpenSettings: () -> Unit,
    onShowMessage: (String) -> Unit,
    onShowUndo: (String, () -> Unit) -> Unit,
    reviewBoxEnabled: Boolean = false,
    reviewContent: @Composable () -> Unit = {},
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is PlanEffect.ShowMessage -> onShowMessage(effect.text)
                is PlanEffect.ShowError -> onShowMessage(effect.error.userMessageFa)
                is PlanEffect.ShowUndo -> onShowUndo(effect.text) {
                    viewModel.onIntent(PlanIntent.UndoMove(effect.itemId, effect.previousDate))
                }
                is PlanEffect.ShowBatchUndo -> onShowUndo(effect.text) {
                    viewModel.onIntent(PlanIntent.UndoBatchMove(effect.moves))
                }
            }
        }
    }

    PlanScreen(
        state = state,
        onIntent = viewModel::onIntent,
        onOpenSettings = onOpenSettings,
        onShowMessage = onShowMessage,
        reviewBoxEnabled = reviewBoxEnabled,
        reviewContent = reviewContent,
    )
}

@Composable
fun PlanScreen(
    state: PlanUiState,
    onIntent: (PlanIntent) -> Unit,
    onOpenSettings: () -> Unit,
    onShowMessage: (String) -> Unit = {},
    reviewBoxEnabled: Boolean = false,
    reviewContent: @Composable () -> Unit = {},
) {
    val view = LocalView.current
    val cs = MaterialTheme.colorScheme
    var showTaskEditor by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<StudyItem?>(null) }
    var newTaskDefaultDate by remember { mutableStateOf(state.selectedDate.toString()) }
    var reschedulingItem by remember { mutableStateOf<StudyItem?>(null) }
    var showSubjectManager by remember { mutableStateOf(false) }
    var showGoalEditor by remember { mutableStateOf(false) }
    var editingGoal by remember { mutableStateOf<GoalEvent?>(null) }
    var goalsExpanded by remember { mutableStateOf(false) }
    var showAiSheet by remember { mutableStateOf(false) }
    var selectedItemIds by remember { mutableStateOf(emptySet<String>()) }
    var showBatchDatePicker by remember { mutableStateOf(false) }

    val effectiveViewMode = if (state.viewMode == PlanViewMode.REVIEW && !reviewBoxEnabled) {
        PlanViewMode.LIST
    } else {
        state.viewMode
    }

    LaunchedEffect(effectiveViewMode) {
        selectedItemIds = emptySet()
    }
    BackHandler(enabled = selectedItemIds.isNotEmpty()) {
        selectedItemIds = emptySet()
    }
    val toggleSelection: (String) -> Unit = { id ->
        PulseHaptics.tap(view)
        selectedItemIds = if (id in selectedItemIds) selectedItemIds - id else selectedItemIds + id
    }

    val headerBlock: @Composable () -> Unit = {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "برنامه‌ریز و ساماندهی",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
                val overdueSuffix = if (state.overdueItems.isNotEmpty()) {
                    " · ${state.overdueItems.size.toPersianDigits()} عقب‌افتاده"
                } else {
                    ""
                }
                Text(
                    text = "${state.timeframeItems.size.toPersianDigits()} برنامه‌ریزی‌شده · ${state.inboxItems.size.toPersianDigits()} در صندوق$overdueSuffix",
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                )
            }
            Row {
                IconButton(onClick = { showAiSheet = true }) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = "دستیار هوش مصنوعی")
                }
                IconButton(onClick = onOpenSettings) {
                    Icon(Icons.Rounded.Settings, contentDescription = "تنظیمات")
                }
            }
        }
    }

    val modeSwitcherBlock: @Composable () -> Unit = {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val isList = effectiveViewMode != PlanViewMode.KANBAN && effectiveViewMode != PlanViewMode.REVIEW
            Surface(
                onClick = {
                    PulseHaptics.tap(view)
                    onIntent(PlanIntent.SetViewMode(PlanViewMode.LIST))
                },
                shape = CircleShape,
                color = if (isList) cs.primaryContainer else cs.surfaceContainer,
                modifier = Modifier.weight(1f),
            ) {
                Row(
                    modifier = Modifier.padding(vertical = 10.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ViewAgenda,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = if (isList) cs.onPrimaryContainer else cs.onSurfaceVariant,
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "برنامه روزانه",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isList) cs.onPrimaryContainer else cs.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
            val isBoard = effectiveViewMode == PlanViewMode.KANBAN
            Surface(
                onClick = {
                    PulseHaptics.tap(view)
                    onIntent(PlanIntent.SetViewMode(PlanViewMode.KANBAN))
                },
                shape = CircleShape,
                color = if (isBoard) cs.primaryContainer else cs.surfaceContainer,
                modifier = Modifier.weight(1f),
            ) {
                Row(
                    modifier = Modifier.padding(vertical = 10.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ViewKanban,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = if (isBoard) cs.onPrimaryContainer else cs.onSurfaceVariant,
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "صندوق و برد",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isBoard) cs.onPrimaryContainer else cs.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
            if (reviewBoxEnabled) {
                val isReview = effectiveViewMode == PlanViewMode.REVIEW
                Surface(
                    onClick = {
                        PulseHaptics.tap(view)
                        onIntent(PlanIntent.SetViewMode(PlanViewMode.REVIEW))
                    },
                    shape = CircleShape,
                    color = if (isReview) cs.primaryContainer else cs.surfaceContainer,
                    modifier = Modifier.weight(1f),
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Style,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = if (isReview) cs.onPrimaryContainer else cs.onSurfaceVariant,
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "جعبه مرور",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isReview) cs.onPrimaryContainer else cs.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }

    val todayIso = state.today.toString()
    val tomorrowIso = state.today.plusDays(1).toString()

    Box(modifier = Modifier.fillMaxSize()) {
        if (effectiveViewMode == PlanViewMode.REVIEW && reviewBoxEnabled) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding(),
            ) {
                Column(
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    headerBlock()
                    modeSwitcherBlock()
                }
                Box(modifier = Modifier.weight(1f)) {
                    reviewContent()
                }
            }
        } else {
            val groupedByDay = remember(state.timeframeItems) {
                state.timeframeItems.groupBy { it.occurrenceDate.ifBlank { todayIso } }
                    .toSortedMap()
                    .toList()
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 112.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item(key = "header") {
                    headerBlock()
                }

                item(key = "view-switcher") {
                    modeSwitcherBlock()
                }

                // Clear 3-tile Organize Triage Strip: Inbox | Overdue | Goals
                item(key = "triage-strip") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        TriageSummaryTile(
                            icon = Icons.Rounded.Inbox,
                            count = state.inboxItems.size,
                            label = "صندوق",
                            highlighted = state.inboxItems.isNotEmpty() && effectiveViewMode != PlanViewMode.KANBAN,
                            isAlert = false,
                            onClick = {
                                PulseHaptics.tap(view)
                                onIntent(PlanIntent.SetViewMode(PlanViewMode.KANBAN))
                            },
                            modifier = Modifier.weight(1f),
                        )
                        TriageSummaryTile(
                            icon = Icons.Rounded.WarningAmber,
                            count = state.overdueItems.size,
                            label = "عقب‌افتاده",
                            highlighted = state.overdueItems.isNotEmpty(),
                            isAlert = state.overdueItems.isNotEmpty(),
                            onClick = {
                                PulseHaptics.tap(view)
                                if (state.overdueItems.isNotEmpty()) {
                                    onIntent(PlanIntent.MoveOverdueToToday)
                                } else {
                                    onIntent(PlanIntent.SetViewMode(PlanViewMode.LIST))
                                }
                            },
                            modifier = Modifier.weight(1f),
                        )
                        TriageSummaryTile(
                            icon = Icons.Rounded.Flag,
                            count = state.goals.size,
                            label = "اهداف",
                            highlighted = goalsExpanded,
                            isAlert = false,
                            onClick = {
                                PulseHaptics.tap(view)
                                goalsExpanded = !goalsExpanded
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                // Expandable Goals Drawer (stays hidden cleanly until tapped)
                if (goalsExpanded) {
                    item(key = "goals-drawer") {
                        Surface(
                            shape = PulseShapes.Control,
                            color = cs.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "اهداف و رویدادهای پیش‌رو",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    TextButton(
                                        onClick = {
                                            editingGoal = null
                                            showGoalEditor = true
                                        },
                                    ) {
                                        Text("+ هدف جدید")
                                    }
                                }
                                if (state.goals.isEmpty()) {
                                    Text(
                                        text = "هنوز هدفی ثبت نشده؛ برای نمایش شمارش معکوس روی داشبورد یک هدف بساز.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = cs.onSurfaceVariant,
                                    )
                                } else {
                                    state.goals.forEach { goal ->
                                        Surface(
                                            onClick = {
                                                editingGoal = goal
                                                showGoalEditor = true
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            color = cs.surfaceContainer,
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Text(goal.title, style = MaterialTheme.typography.bodyMedium)
                                                val j = runCatching {
                                                    JalaliCalendar.formatShort(LocalDate.parse(goal.targetDate))
                                                }.getOrDefault(goal.targetDate)
                                                Text(j, style = MaterialTheme.typography.bodySmall, color = cs.primary)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Group & Timeframe Filters
                item(key = "filters") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (effectiveViewMode != PlanViewMode.KANBAN) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                listOf(
                                    PlanTimeframe.TODAY to "امروز",
                                    PlanTimeframe.WEEK to "این هفته",
                                    PlanTimeframe.MONTH to "این ماه",
                                    PlanTimeframe.ALL_AND_INBOX to "همه آینده",
                                ).forEach { (tf, label) ->
                                    FilterChip(
                                        selected = state.timeframe == tf,
                                        onClick = { onIntent(PlanIntent.SetTimeframe(tf)) },
                                        label = { Text(label) },
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            FilterChip(
                                selected = state.selectedSubjectId == null,
                                onClick = { onIntent(PlanIntent.SelectSubjectFilter(null)) },
                                label = { Text("همه گروه‌ها") },
                            )
                            state.subjects.forEach { subject ->
                                FilterChip(
                                    selected = state.selectedSubjectId == subject.id,
                                    onClick = {
                                        onIntent(
                                            PlanIntent.SelectSubjectFilter(
                                                if (state.selectedSubjectId == subject.id) null else subject.id,
                                            ),
                                        )
                                    },
                                    label = { Text(subject.name) },
                                )
                            }
                            AssistChip(
                                onClick = { showSubjectManager = true },
                                label = { Text("+ گروه") },
                            )
                        }
                    }
                }

                if (effectiveViewMode == PlanViewMode.KANBAN) {
                    // Organize View: 1-tap Inbox Triaging + Workflow Columns
                    if (state.inboxItems.isNotEmpty()) {
                        item(key = "inbox-header") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(Icons.Rounded.Inbox, contentDescription = null, modifier = Modifier.size(18.dp), tint = cs.primary)
                                    Text(
                                        text = "صندوق ورودی — آماده زمان‌بندی (${state.inboxItems.size.toPersianDigits()})",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                        itemsIndexed(
                            items = state.inboxItems,
                            key = { _, occ -> "inbox-${occ.item.id}" },
                        ) { index, occ ->
                            InboxTriageCard(
                                occurrence = occ,
                                index = index,
                                totalCount = state.inboxItems.size,
                                selected = occ.item.id in selectedItemIds,
                                selectionMode = selectedItemIds.isNotEmpty(),
                                onToggleSelect = { toggleSelection(occ.item.id) },
                                onScheduleToday = { onIntent(PlanIntent.MoveItem(occ.item.id, todayIso)) },
                                onScheduleTomorrow = { onIntent(PlanIntent.MoveItem(occ.item.id, tomorrowIso)) },
                                onPickDate = { reschedulingItem = occ.item },
                                onToggleDone = { onIntent(PlanIntent.ToggleItem(occ.item.id, "inbox", !occ.done)) },
                                onEdit = {
                                    editingItem = occ.item
                                    showTaskEditor = true
                                },
                            )
                        }
                    }

                    val pool = state.timeframeItems.distinctBy { it.item.id }
                    val todoList = pool.filter { !it.done && it.item.status == StudyItemStatus.TODO }
                    val inProgressList = pool.filter { !it.done && it.item.status == StudyItemStatus.IN_PROGRESS }
                    val doneList = pool.filter { it.done || it.item.status == StudyItemStatus.DONE }

                    item(key = "kanban-todo") {
                        KanbanGroupCard(
                            title = "برای انجام (${todoList.size.toPersianDigits()})",
                            items = todoList,
                            onAdvance = { onIntent(PlanIntent.AdvanceKanbanStatus(it.item.id)) },
                            onEdit = {
                                editingItem = it.item
                                showTaskEditor = true
                            },
                        )
                    }
                    item(key = "kanban-progress") {
                        KanbanGroupCard(
                            title = "در حال انجام (${inProgressList.size.toPersianDigits()})",
                            items = inProgressList,
                            onAdvance = { onIntent(PlanIntent.AdvanceKanbanStatus(it.item.id)) },
                            onEdit = {
                                editingItem = it.item
                                showTaskEditor = true
                            },
                        )
                    }
                    item(key = "kanban-done") {
                        KanbanGroupCard(
                            title = "انجام‌شده (${doneList.size.toPersianDigits()})",
                            items = doneList,
                            onAdvance = { onIntent(PlanIntent.AdvanceKanbanStatus(it.item.id)) },
                            onEdit = {
                                editingItem = it.item
                                showTaskEditor = true
                            },
                        )
                    }
                } else {
                    // Schedule View: Overdue + Clean Day-by-Day Grouped Agenda
                    if (state.overdueItems.isNotEmpty()) {
                        item(key = "overdue-header") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        Icons.Rounded.WarningAmber,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                        tint = cs.error,
                                    )
                                    Text(
                                        text = "عقب‌افتاده (${state.overdueItems.size.toPersianDigits()})",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = cs.error,
                                    )
                                }
                                TextButton(onClick = { onIntent(PlanIntent.MoveOverdueToToday) }) {
                                    Icon(Icons.Rounded.Today, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("همه به امروز")
                                }
                            }
                        }
                        itemsIndexed(
                            items = state.overdueItems,
                            key = { _, occ -> "overdue-${occ.item.id}" },
                        ) { index, occ ->
                            PlanOccurrenceRow(
                                occurrence = occ,
                                index = index,
                                totalCount = state.overdueItems.size,
                                showDate = true,
                                isOverdue = true,
                                selected = occ.item.id in selectedItemIds,
                                selectionMode = selectedItemIds.isNotEmpty(),
                                onToggleSelect = { toggleSelection(occ.item.id) },
                                onToggleDone = { onIntent(PlanIntent.ToggleItem(occ.item.id, occ.occurrenceKey, true)) },
                                onReschedule = { reschedulingItem = occ.item },
                                onEdit = {
                                    editingItem = occ.item
                                    showTaskEditor = true
                                },
                            )
                        }
                    }

                    if (groupedByDay.isEmpty() && state.overdueItems.isEmpty() && state.inboxItems.isEmpty()) {
                        item(key = "empty-list") {
                            EmptyPlanCard(
                                title = "برنامه این بازه خالی است",
                                body = "یک وظیفه تازه ثبت کن یا از دستیار هوشمند بخواه برنامه این بازه را بچیند.",
                                onAddTask = {
                                    editingItem = null
                                    showTaskEditor = true
                                },
                                onAskAi = { showAiSheet = true },
                            )
                        }
                    } else {
                        groupedByDay.forEach { (dateIso, dayItems) ->
                            val parsedDay = runCatching { LocalDate.parse(dateIso) }.getOrNull()
                            val dayTitle = when (dateIso) {
                                todayIso -> "امروز · ${parsedDay?.let { JalaliCalendar.formatShort(it) } ?: ""}"
                                tomorrowIso -> "فردا · ${parsedDay?.let { JalaliCalendar.formatShort(it) } ?: ""}"
                                else -> parsedDay?.let { JalaliCalendar.fromLocalDate(it).formatLongPersian() } ?: dateIso
                            }
                            val dayMinutes = dayItems.sumOf { it.item.estimatedMinutes }

                            item(key = "day-hdr-$dateIso") {
                              Column(modifier = Modifier.padding(top = 12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = dayTitle,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (dateIso == todayIso) cs.primary else cs.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "${dayItems.size.toPersianDigits()} وظیفه · ${dayMinutes.toPersianDurationCompact()}",
                                            style = MaterialTheme.typography.labelMedium.tabular,
                                            color = cs.onSurfaceVariant,
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            editingItem = null
                                            newTaskDefaultDate = dateIso
                                            showTaskEditor = true
                                        },
                                    ) {
                                        Icon(
                                            Icons.Rounded.Add,
                                            contentDescription = "افزودن وظیفه به این روز",
                                            modifier = Modifier.size(20.dp),
                                            tint = cs.primary,
                                        )
                                    }
                                }
                                HorizontalDivider(
                                    modifier = Modifier.padding(bottom = 6.dp),
                                    color = if (dateIso == todayIso) cs.primary.copy(alpha = 0.5f) else cs.outlineVariant,
                                )
                              }
                            }

                            itemsIndexed(
                                items = dayItems,
                                key = { _, occ -> "day-$dateIso-${occ.item.id}:${occ.occurrenceKey}" },
                            ) { index, occ ->
                                PlanOccurrenceRow(
                                    occurrence = occ,
                                    index = index,
                                    totalCount = dayItems.size,
                                    showDate = false,
                                    selected = occ.item.id in selectedItemIds,
                                    selectionMode = selectedItemIds.isNotEmpty(),
                                    onToggleSelect = { toggleSelection(occ.item.id) },
                                    onToggleDone = { onIntent(PlanIntent.ToggleItem(occ.item.id, occ.occurrenceKey, !occ.done)) },
                                    onReschedule = { reschedulingItem = occ.item },
                                    onEdit = {
                                        editingItem = occ.item
                                        showTaskEditor = true
                                    },
                                )
                            }
                        }

                        if (state.inboxItems.isNotEmpty()) {
                            item(key = "inbox-cta-footer") {
                                Surface(
                                    onClick = { onIntent(PlanIntent.SetViewMode(PlanViewMode.KANBAN)) },
                                    shape = PulseShapes.Control,
                                    color = cs.secondaryContainer.copy(alpha = 0.5f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 4.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Icon(Icons.Rounded.Inbox, contentDescription = null, tint = cs.onSecondaryContainer)
                                            Text(
                                                text = "${state.inboxItems.size.toPersianDigits()} وظیفه بدون تاریخ در صندوق منتظر زمان‌بندی هستند",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = cs.onSecondaryContainer,
                                            )
                                        }
                                        Text(
                                            text = "ساماندهی",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = cs.primary,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = selectedItemIds.isNotEmpty(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp, vertical = 96.dp),
        ) {
            Surface(
                shape = PulseShapes.Card,
                color = cs.primaryContainer,
                tonalElevation = 4.dp,
                shadowElevation = 6.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    IconButton(
                        onClick = { selectedItemIds = emptySet() },
                        modifier = Modifier.size(48.dp),
                    ) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = "لغو انتخاب",
                            tint = cs.onPrimaryContainer,
                        )
                    }
                    Text(
                        text = "${selectedItemIds.size.toPersianDigits()} انتخاب",
                        style = MaterialTheme.typography.labelLarge.tabular,
                        fontWeight = FontWeight.Bold,
                        color = cs.onPrimaryContainer,
                        maxLines = 1,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = {
                            onIntent(PlanIntent.MoveItems(selectedItemIds, todayIso))
                            selectedItemIds = emptySet()
                        },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text("امروز", maxLines = 1)
                    }
                    TextButton(
                        onClick = {
                            onIntent(PlanIntent.MoveItems(selectedItemIds, tomorrowIso))
                            selectedItemIds = emptySet()
                        },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text("فردا", maxLines = 1)
                    }
                    IconButton(
                        onClick = { showBatchDatePicker = true },
                        modifier = Modifier.size(48.dp),
                    ) {
                        Icon(
                            Icons.Rounded.CalendarMonth,
                            contentDescription = "انتخاب تاریخ گروهی",
                            tint = cs.onPrimaryContainer,
                        )
                    }
                }
            }
        }
    }

    if (showBatchDatePicker) {
        PulseDatePickerDialog(
            initialDate = state.selectedDate,
            today = state.today,
            allowClear = true,
            clearLabel = "انتقال به صندوق",
            title = "انتقال گروهی ${selectedItemIds.size.toPersianDigits()} وظیفه",
            onDismiss = { showBatchDatePicker = false },
            onSelectDate = { picked ->
                onIntent(PlanIntent.MoveItems(selectedItemIds, picked?.toString()))
                selectedItemIds = emptySet()
                showBatchDatePicker = false
            },
        )
    }

    if (reschedulingItem != null) {
        val targetItem = reschedulingItem!!
        val initDate = targetItem.scheduledDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        PulseDatePickerDialog(
            initialDate = initDate,
            today = state.today,
            allowClear = !targetItem.isRecurring,
            clearLabel = "انتقال به صندوق",
            title = "تغییر تاریخ وظیفه",
            onDismiss = { reschedulingItem = null },
            onSelectDate = { picked ->
                onIntent(PlanIntent.MoveItem(targetItem.id, picked?.toString()))
            },
        )
    }

    if (showTaskEditor) {
        TaskEditorSheet(
            initialItem = editingItem,
            subjects = state.subjects,
            defaultDate = newTaskDefaultDate,
            reviewBoxEnabled = reviewBoxEnabled,
            onDismiss = {
                showTaskEditor = false
                editingItem = null
            },
            onSave = { item -> onIntent(PlanIntent.SaveItem(item)) },
            onSaveScoped = { item, scope ->
                val occDate = item.scheduledDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: state.selectedDate
                onIntent(PlanIntent.SaveRecurringScoped(item, occDate, scope))
            },
            onDuplicate = { copy -> onIntent(PlanIntent.SaveItem(copy)) },
            onDelete = { id -> onIntent(PlanIntent.DeleteItem(id)) },
            onDeleteScoped = { item, scope ->
                val occDate = item.scheduledDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: state.selectedDate
                onIntent(PlanIntent.DeleteRecurringScoped(item.id, occDate, scope))
            },
            onRequestNewSubject = { showSubjectManager = true },
        )
    }

    if (showSubjectManager) {
        SubjectManagerSheet(
            initialSubject = null,
            existingCount = state.subjects.size,
            onDismiss = { showSubjectManager = false },
            onSave = { subject -> onIntent(PlanIntent.SaveSubject(subject)) },
        )
    }

    if (showGoalEditor) {
        GoalEditorSheet(
            initialGoal = editingGoal,
            onDismiss = {
                showGoalEditor = false
                editingGoal = null
            },
            onSave = { goal -> onIntent(PlanIntent.SaveGoal(goal)) },
            onDelete = { id -> onIntent(PlanIntent.DeleteGoal(id)) },
        )
    }

    if (showAiSheet) {
        val aiVm: AiAssistantViewModel = org.koin.androidx.compose.koinViewModel()
        AiAssistantSheet(
            viewModel = aiVm,
            onOpenAiSettings = {
                showAiSheet = false
                onOpenSettings()
            },
            onShowMessage = onShowMessage,
            onDismiss = { showAiSheet = false },
        )
    }
}

@Composable
private fun TriageSummaryTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    count: Int,
    label: String,
    highlighted: Boolean,
    isAlert: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val container = when {
        isAlert -> cs.errorContainer.copy(alpha = 0.72f)
        highlighted -> cs.primaryContainer.copy(alpha = 0.75f)
        else -> cs.surfaceContainerLow
    }
    val content = when {
        isAlert -> cs.onErrorContainer
        highlighted -> cs.onPrimaryContainer
        else -> cs.onSurface
    }
    Surface(
        onClick = onClick,
        shape = PulseShapes.Control,
        color = container,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .heightIn(min = 72.dp)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp), tint = content)
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = content.copy(alpha = 0.85f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = count.toPersianDigits(),
                style = MaterialTheme.typography.headlineSmall.tabular,
                fontWeight = FontWeight.Bold,
                color = content,
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun InboxTriageCard(
    occurrence: ResolvedStudyOccurrence,
    index: Int,
    totalCount: Int,
    selected: Boolean = false,
    selectionMode: Boolean = false,
    onToggleSelect: () -> Unit = {},
    onScheduleToday: () -> Unit,
    onScheduleTomorrow: () -> Unit,
    onPickDate: () -> Unit,
    onToggleDone: () -> Unit,
    onEdit: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val shape = segmentedItemShape(index, totalCount, outer = 20.dp, inner = 6.dp)
    val priorityColor = when (occurrence.item.priority) {
        TaskPriority.P1 -> cs.error
        TaskPriority.P2 -> cs.tertiary
        TaskPriority.P3 -> cs.primary
        TaskPriority.P4 -> cs.onSurfaceVariant
    }
    Surface(
        shape = shape,
        color = if (selected) cs.primaryContainer.copy(alpha = 0.65f) else cs.surfaceContainer,
        border = if (selected) BorderStroke(1.5.dp, cs.primary) else null,
        modifier = Modifier
            .fillMaxWidth()
            .reveal(index)
            .combinedClickable(
                onClick = { if (selectionMode) onToggleSelect() else onEdit() },
                onLongClick = onToggleSelect,
            ),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                IconButton(onClick = onToggleDone, modifier = Modifier.size(48.dp)) {
                    Icon(
                        imageVector = if (occurrence.done) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                        contentDescription = null,
                        tint = if (occurrence.done) cs.secondary else priorityColor,
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = occurrence.item.title.bidiIsolate(),
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${occurrence.subject?.name ?: "عمومی"} · ${occurrence.item.estimatedMinutes.toPersianDuration()}",
                        style = MaterialTheme.typography.bodySmall.tabular,
                        color = cs.onSurfaceVariant,
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                FilterChip(
                    selected = false,
                    onClick = onScheduleToday,
                    label = { Text("امروز") },
                )
                FilterChip(
                    selected = false,
                    onClick = onScheduleTomorrow,
                    label = { Text("فردا") },
                )
                FilterChip(
                    selected = false,
                    onClick = onPickDate,
                    leadingIcon = { Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(15.dp)) },
                    label = { Text("تاریخ دیگر") },
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PlanOccurrenceRow(
    occurrence: ResolvedStudyOccurrence,
    index: Int,
    totalCount: Int,
    showDate: Boolean = false,
    isOverdue: Boolean = false,
    selected: Boolean = false,
    selectionMode: Boolean = false,
    onToggleSelect: () -> Unit = {},
    onToggleDone: () -> Unit,
    onReschedule: (() -> Unit)? = null,
    onEdit: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val shape = segmentedItemShape(index, totalCount, outer = 20.dp, inner = 6.dp)
    val palette = subjectPaletteFor(occurrence.subject?.colorTokenIndex ?: 0)
    val priorityColor = when (occurrence.item.priority) {
        TaskPriority.P1 -> cs.error
        TaskPriority.P2 -> cs.tertiary
        TaskPriority.P3 -> cs.primary
        TaskPriority.P4 -> cs.onSurfaceVariant
    }
    Surface(
        shape = shape,
        color = when {
            selected -> cs.primaryContainer.copy(alpha = 0.65f)
            isOverdue -> cs.errorContainer.copy(alpha = 0.25f)
            occurrence.done -> cs.surfaceContainerLow
            else -> cs.surfaceContainer
        },
        border = if (selected) BorderStroke(1.5.dp, cs.primary) else null,
        modifier = Modifier
            .fillMaxWidth()
            .reveal(index)
            .combinedClickable(
                onClick = { if (selectionMode) onToggleSelect() else onEdit() },
                onLongClick = onToggleSelect,
            ),
    ) {
        Row(
            modifier = Modifier.padding(start = 10.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            IconButton(onClick = onToggleDone, modifier = Modifier.size(48.dp)) {
                Icon(
                    imageVector = if (occurrence.done) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                    contentDescription = null,
                    tint = if (occurrence.done) palette.accent else priorityColor,
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = occurrence.item.title.bidiIsolate(),
                    style = MaterialTheme.typography.titleSmall.copy(
                        textDecoration = if (occurrence.done) TextDecoration.LineThrough else TextDecoration.None,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val dateSuffix = if (showDate && occurrence.occurrenceDate.isNotBlank()) {
                    " · " + runCatching {
                        JalaliCalendar.formatShort(LocalDate.parse(occurrence.occurrenceDate))
                    }.getOrDefault(occurrence.occurrenceDate)
                } else {
                    ""
                }
                val timePart = occurrence.item.scheduledTime?.let { "${it.toPersianDigits()} · " }.orEmpty()
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (occurrence.item.priority != TaskPriority.P4) {
                        Icon(
                            imageVector = Icons.Rounded.Flag,
                            contentDescription = occurrence.item.priority.labelFa,
                            modifier = Modifier.size(12.dp),
                            tint = priorityColor,
                        )
                    }
                    Text(
                        text = "$timePart${occurrence.subject?.name ?: "عمومی"} · ${occurrence.item.estimatedMinutes.toPersianDuration()}$dateSuffix",
                        style = MaterialTheme.typography.bodySmall.tabular,
                        color = if (isOverdue) cs.error else cs.onSurfaceVariant,
                    )
                }
            }
            if (onReschedule != null && !occurrence.done) {
                IconButton(
                    onClick = onReschedule,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CalendarMonth,
                        contentDescription = "تغییر تاریخ",
                        modifier = Modifier.size(18.dp),
                        tint = cs.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun KanbanGroupCard(
    title: String,
    items: List<ResolvedStudyOccurrence>,
    onAdvance: (ResolvedStudyOccurrence) -> Unit,
    onEdit: (ResolvedStudyOccurrence) -> Unit,
) {
    Surface(
        shape = PulseShapes.Card,
        color = Color.Transparent,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            if (items.isEmpty()) {
                Text(
                    text = "موردی در این ستون نیست",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
                )
            } else {
                items.forEach { occ ->
                    Surface(
                        onClick = { onEdit(occ) },
                        shape = PulseShapes.Chip,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = occ.item.title.bidiIsolate(),
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${occ.subject?.name ?: "عمومی"} · ${occ.item.estimatedMinutes.toPersianDuration()}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            TextButton(onClick = { onAdvance(occ) }) {
                                Text("مرحله بعد")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyPlanCard(
    title: String,
    body: String,
    onAddTask: () -> Unit,
    onAskAi: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Surface(shape = CircleShape, color = cs.primaryContainer, modifier = Modifier.size(64.dp)) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    Icons.Rounded.EventAvailable,
                    contentDescription = null,
                    tint = cs.onPrimaryContainer,
                    modifier = Modifier.size(30.dp),
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = cs.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            FilledTonalButton(onClick = onAddTask, modifier = Modifier.heightIn(min = 48.dp)) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("افزودن وظیفه")
            }
            TextButton(onClick = onAskAi, modifier = Modifier.heightIn(min = 48.dp)) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("دستیار هوشمند")
            }
        }
    }
}
