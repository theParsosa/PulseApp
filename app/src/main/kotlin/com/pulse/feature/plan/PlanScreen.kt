package com.pulse.feature.plan

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pulse.domain.date.JalaliCalendar
import com.pulse.domain.model.StudyTask
import com.pulse.domain.text.bidiIsolate
import com.pulse.domain.text.toPersianDigits
import com.pulse.ui.designsystem.reveal
import com.pulse.ui.designsystem.springClick
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlanRoute(
    viewModel: PlanViewModel,
    onOpenSettings: () -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var moveSheetTask by remember { mutableStateOf<StudyTask?>(null) }

    LaunchedEffect(Unit) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is PlanEffect.ShowMessage -> onShowMessage(effect.text)
                is PlanEffect.ShowError -> onShowMessage(effect.error.userMessageFa)
            }
        }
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
                Text("نقشه راه ۷۰ روزه", style = MaterialTheme.typography.headlineSmall)
                IconButton(onClick = onOpenSettings) {
                    Icon(Icons.Rounded.Settings, contentDescription = "تنظیمات")
                }
            }
        }

        item(key = "burnup") {
            BurnupChart(points = state.burnup)
        }

        item(key = "timeline") {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(state.days, key = { it.dayNumber }) { day ->
                    val date = LocalDate.parse(day.localDate)
                    val selected = date == state.selectedDate
                    val label = "D${day.dayNumber} · ${JalaliCalendar.formatShort(date)}" +
                        if (day.isExamDay) " ★" else ""
                    FilterChip(
                        selected = selected,
                        onClick = { viewModel.onIntent(PlanIntent.SelectDate(date)) },
                        label = { Text(label.bidiIsolate()) },
                    )
                }
            }
        }

        val summary = state.daySummary
        if (summary != null) {
            item(key = "cap-row") {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "ظرفیت: ${summary.effectiveCapMinutes.toPersianDigits()} د · بار: ${summary.totalMinutes.toPersianDigits()} د",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Row {
                            TextButton(onClick = {
                                viewModel.onIntent(
                                    PlanIntent.UpdateDayCap(
                                        state.selectedDate.toString(),
                                        (summary.effectiveCapMinutes - 15).coerceAtLeast(0),
                                    )
                                )
                            }) { Text("-۱۵") }
                            TextButton(onClick = {
                                viewModel.onIntent(
                                    PlanIntent.UpdateDayCap(
                                        state.selectedDate.toString(),
                                        (summary.effectiveCapMinutes + 15).coerceAtMost(600),
                                    )
                                )
                            }) { Text("+۱۵") }
                        }
                    }
                }
            }

            items(summary.allTasksForDay, key = { it.id }) { task ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateItem()
                        .reveal(task.id % 8)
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
                            Text(task.title.bidiIsolate(), style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${task.subject.bidiIsolate()} · ${task.minutes.toPersianDigits()} دقیقه",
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
        ModalBottomSheet(onDismissRequest = { moveSheetTask = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("انتقال تسک به روز دیگر", style = MaterialTheme.typography.titleLarge)
                Text(task.title.bidiIsolate(), style = MaterialTheme.typography.bodyMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items((1..6).toList()) { offset ->
                        val target = state.selectedDate.plusDays(offset.toLong())
                        OutlinedButton(onClick = {
                            viewModel.onIntent(PlanIntent.MoveTask(state.selectedDate.toString(), task, target.toString()))
                            moveSheetTask = null
                        }) {
                            Text(JalaliCalendar.formatShort(target))
                        }
                    }
                }
                Button(
                    onClick = {
                        viewModel.onIntent(
                            PlanIntent.MoveTask(
                                state.selectedDate.toString(),
                                task,
                                state.selectedDate.plusDays(1).toString(),
                            )
                        )
                        moveSheetTask = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("انتقال سریع به فردا") }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}
