package com.pulse.feature.plan

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pulse.domain.model.StudyTask
import com.pulse.domain.text.bidiIsolate
import com.pulse.domain.text.toPersianDigits
import com.pulse.domain.text.toPersianDuration
import com.pulse.domain.text.toPersianSubject
import com.pulse.domain.text.toPersianTaskTitle
import com.pulse.ui.designsystem.reveal
import com.pulse.ui.designsystem.springClick
import java.time.LocalDate

@Composable
fun PlanRoute(
    viewModel: PlanViewModel,
    onOpenSettings: () -> Unit,
    onShowMessage: (String) -> Unit,
    onShowUndo: (String, () -> Unit) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var moveSheetTask by remember { mutableStateOf<StudyTask?>(null) }

    LaunchedEffect(Unit) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is PlanEffect.ShowMessage -> onShowMessage(effect.text)
                is PlanEffect.ShowError -> onShowMessage(effect.error.userMessageFa)
                is PlanEffect.ShowUndo -> onShowUndo(effect.text) {
                    viewModel.onIntent(PlanIntent.UndoMove(effect.sourceDate, effect.taskId))
                }
            }
        }
    }

    // Keep the selected day in view on the timeline.
    val timelineState = rememberLazyListState()
    val selectedIndex = state.days.indexOfFirst { it.localDate == state.selectedDate.toString() }
    LaunchedEffect(selectedIndex) {
        if (selectedIndex >= 0) timelineState.animateScrollToItem((selectedIndex - 1).coerceAtLeast(0))
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "نقشه راه ${state.days.size.coerceAtLeast(1).toPersianDigits()} روزه",
                    style = MaterialTheme.typography.headlineSmall,
                )
                IconButton(onClick = onOpenSettings) {
                    Icon(Icons.Rounded.Settings, contentDescription = "تنظیمات")
                }
            }
        }

        item(key = "burnup") {
            BurnupChart(points = state.burnup)
        }

        item(key = "timeline") {
            LazyRow(state = timelineState, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(state.days, key = { it.dayNumber }) { day ->
                    PlanDayChip(
                        day = day,
                        load = state.dayLoads[day.localDate],
                        selected = day.localDate == state.selectedDate.toString(),
                        isToday = day.localDate == state.today.toString(),
                        onClick = { viewModel.onIntent(PlanIntent.SelectDate(LocalDate.parse(day.localDate))) },
                    )
                }
            }
        }

        val summary = state.daySummary
        if (summary != null) {
            item(key = "cap-row") {
                // Local draft so rapid taps step from the latest value, not a stale DB emission.
                var capDraft by remember(state.selectedDate, summary.effectiveCapMinutes) {
                    mutableIntStateOf(summary.effectiveCapMinutes)
                }
                CapStepperCard(
                    capMinutes = capDraft,
                    loadMinutes = summary.totalMinutes,
                    completedMinutes = summary.completedMinutes,
                    onCapChange = { value ->
                        capDraft = value
                        viewModel.onIntent(PlanIntent.UpdateDayCap(state.selectedDate.toString(), value))
                    },
                )
            }

            if (summary.allTasksForDay.isEmpty()) {
                item(key = "empty") {
                    Text(
                        "برای این روز تسکی برنامه‌ریزی نشده است.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 24.dp),
                    )
                }
            }

            // G14: stagger by list position (top-to-bottom), not by task id.
            itemsIndexed(summary.allTasksForDay, key = { _, t -> t.id }) { index, task ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateItem()
                        .reveal(index)
                        .springClick { moveSheetTask = task },
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(task.title.toPersianTaskTitle().bidiIsolate(), style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${task.subject.toPersianSubject().bidiIsolate()} · ${task.minutes.toPersianDuration()}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        TextButton(onClick = { moveSheetTask = task }) {
                            Text("جابه‌جایی")
                        }
                    }
                }
            }
        }
    }

    moveSheetTask?.let { task ->
        MoveTaskSheet(
            task = task,
            sourceDate = state.selectedDate,
            today = state.today,
            days = state.days,
            dayLoads = state.dayLoads,
            onMove = { target ->
                viewModel.onIntent(PlanIntent.MoveTask(state.selectedDate.toString(), task, target.toString()))
                moveSheetTask = null
            },
            onDismiss = { moveSheetTask = null },
        )
    }
}
