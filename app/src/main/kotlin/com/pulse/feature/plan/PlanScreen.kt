package com.pulse.feature.plan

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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material.icons.rounded.ViewKanban
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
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
import com.pulse.feature.ai.AiAssistantSheet
import com.pulse.feature.ai.AiAssistantViewModel
import com.pulse.feature.common.GoalEditorSheet
import com.pulse.feature.common.SubjectManagerSheet
import com.pulse.feature.common.TaskEditorSheet
import com.pulse.feature.common.subjectPaletteFor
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
    var showSubjectManager by remember { mutableStateOf(false) }
    var showGoalEditor by remember { mutableStateOf(false) }
    var editingGoal by remember { mutableStateOf<GoalEvent?>(null) }
    var goalsExpanded by remember { mutableStateOf(false) }
    var showAiSheet by remember { mutableStateOf(false) }

    val effectiveViewMode = if (state.viewMode == PlanViewMode.REVIEW && !reviewBoxEnabled) {
        PlanViewMode.LIST
    } else {
        state.viewMode
    }

    val headerBlock: @Composable () -> Unit = {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "برنامه‌ریز",
                    style = MaterialTheme.typography.headlineMedium,
                )
                Text(
                    text = "${state.timeframeItems.size.toPersianDigits()} وظیفه فعال · ${state.inboxItems.size.toPersianDigits()} صندوق ورودی",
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
                        text = "زمان‌بندی",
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
                        text = if (reviewBoxEnabled) "تخته کار" else "صندوق و تخته کار",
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

            // Tidy Timeframe + Subject Filter bar
            item(key = "filters") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
                            PlanTimeframe.ALL_AND_INBOX to "همه",
                        ).forEach { (tf, label) ->
                            FilterChip(
                                selected = state.timeframe == tf,
                                onClick = { onIntent(PlanIntent.SetTimeframe(tf)) },
                                label = { Text(label) },
                            )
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

            // Clean Collapsible Goals Card
            item(key = "goals-card") {
                Surface(
                    onClick = { goalsExpanded = !goalsExpanded },
                    shape = RoundedCornerShape(18.dp),
                    color = cs.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(Icons.Rounded.Flag, contentDescription = null, modifier = Modifier.size(16.dp), tint = cs.primary)
                                Text(
                                    text = if (state.goals.isEmpty()) "اهداف و آزمون‌ها" else "${state.goals.size.toPersianDigits()} هدف فعال",
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TextButton(
                                    onClick = {
                                        editingGoal = null
                                        showGoalEditor = true
                                    },
                                ) {
                                    Text("+ جدید")
                                }
                                Icon(
                                    imageVector = if (goalsExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                        if (goalsExpanded && state.goals.isNotEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
                                        ) {
                                            Text(goal.title, style = MaterialTheme.typography.bodyMedium)
                                            val j = runCatching {
                                                JalaliCalendar.formatShort(LocalDate.parse(goal.targetDate))
                                            }.getOrDefault(goal.targetDate)
                                            Text(j, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (state.viewMode == PlanViewMode.KANBAN) {
                if (state.inboxItems.isNotEmpty()) {
                    item(key = "inbox-header") {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Rounded.Inbox, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text(
                                text = "صندوق ورودی (${state.inboxItems.size.toPersianDigits()})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                    itemsIndexed(
                        items = state.inboxItems,
                        key = { _, occ -> "inbox-${occ.item.id}" },
                    ) { index, occ ->
                        PlanOccurrenceRow(
                            occurrence = occ,
                            index = index,
                            totalCount = state.inboxItems.size,
                            onToggleDone = { onIntent(PlanIntent.ToggleItem(occ.item.id, "ONCE", !occ.done)) },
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
                if (state.timeframeItems.isEmpty() && state.inboxItems.isEmpty()) {
                    item(key = "empty-list") {
                        EmptyPlanCard(
                            title = "برنامه این بازه خالی است",
                            body = "با دکمه + یک وظیفه با تاریخ یا در صندوق ورودی ثبت کن.",
                        )
                    }
                } else {
                    itemsIndexed(
                        items = state.timeframeItems,
                        key = { _, occ -> "tf-${occ.item.id}:${occ.occurrenceKey}:${occ.occurrenceDate}" },
                    ) { index, occ ->
                        PlanOccurrenceRow(
                            occurrence = occ,
                            index = index,
                            totalCount = state.timeframeItems.size,
                            showDate = true,
                            onToggleDone = { onIntent(PlanIntent.ToggleItem(occ.item.id, occ.occurrenceKey, !occ.done)) },
                            onEdit = {
                                editingItem = occ.item
                                showTaskEditor = true
                            },
                        )
                    }

                    if (state.inboxItems.isNotEmpty() && state.timeframe == PlanTimeframe.ALL_AND_INBOX) {
                        item(key = "inbox-header-list") {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(top = 6.dp),
                            ) {
                                Icon(Icons.Rounded.Inbox, contentDescription = null, modifier = Modifier.size(18.dp))
                                Text(
                                    text = "صندوق ورودی (${state.inboxItems.size.toPersianDigits()})",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                        itemsIndexed(
                            items = state.inboxItems,
                            key = { _, occ -> "inbox-list-${occ.item.id}" },
                        ) { index, occ ->
                            PlanOccurrenceRow(
                                occurrence = occ,
                                index = index,
                                totalCount = state.inboxItems.size,
                                onToggleDone = { onIntent(PlanIntent.ToggleItem(occ.item.id, "ONCE", !occ.done)) },
                                onEdit = {
                                    editingItem = occ.item
                                    showTaskEditor = true
                                },
                            )
                        }
                    }
                }
            }

            if (state.burnup.isNotEmpty()) {
                item(key = "burnup") {
                    BurnupChart(points = state.burnup, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
        }
    }

    if (showTaskEditor) {
        TaskEditorSheet(
            initialItem = editingItem,
            subjects = state.subjects,
            defaultDate = state.selectedDate.toString(),
            onDismiss = {
                showTaskEditor = false
                editingItem = null
            },
            onSave = { item -> onIntent(PlanIntent.SaveItem(item)) },
            onDuplicate = { copy -> onIntent(PlanIntent.SaveItem(copy)) },
            onDelete = { id -> onIntent(PlanIntent.DeleteItem(id)) },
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
private fun PlanOccurrenceRow(
    occurrence: ResolvedStudyOccurrence,
    index: Int,
    totalCount: Int,
    showDate: Boolean = false,
    onToggleDone: () -> Unit,
    onEdit: () -> Unit,
) {
    val shape = segmentedItemShape(index, totalCount, outer = 20.dp, inner = 6.dp)
    val palette = subjectPaletteFor(occurrence.subject?.colorTokenIndex ?: 0)
    val priorityColor = when (occurrence.item.priority) {
        TaskPriority.P1 -> MaterialTheme.colorScheme.error
        TaskPriority.P2 -> MaterialTheme.colorScheme.tertiary
        TaskPriority.P3 -> MaterialTheme.colorScheme.primary
        TaskPriority.P4 -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(
        onClick = onEdit,
        shape = shape,
        color = if (occurrence.done) MaterialTheme.colorScheme.surfaceContainerLow else MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .reveal(index),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            IconButton(onClick = onToggleDone, modifier = Modifier.size(36.dp)) {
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
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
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
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            if (items.isEmpty()) {
                Text(
                    text = "موردی در این ستون نیست",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                items.forEach { occ ->
                    Surface(
                        onClick = { onEdit(occ) },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(occ.item.title.bidiIsolate(), style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    text = "${occ.subject?.name ?: "عمومی"} · ${occ.item.estimatedMinutes.toPersianDuration()}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            TextButton(onClick = { onAdvance(occ) }) {
                                Text("بعدی")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyPlanCard(title: String, body: String) {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
