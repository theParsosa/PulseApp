package com.pulse.feature.plan

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pulse.domain.date.JalaliCalendar
import com.pulse.domain.text.bidiIsolate
import com.pulse.domain.text.toPersianDigits
import com.pulse.ui.designsystem.reveal
import java.time.LocalDate

@Composable
fun PlanRoute(
    viewModel: PlanViewModel,
    onShowMessage: (String) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is PlanEffect.ShowMessage -> onShowMessage(effect.text)
                is PlanEffect.ShowError -> onShowMessage(effect.error.userMessageFa)
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "ظرفیت روز: ${summary.effectiveCapMinutes.toPersianDigits()} دقیقه (بار فعلی: ${summary.totalMinutes.toPersianDigits()})",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    TextButton(onClick = {
                        viewModel.onIntent(
                            PlanIntent.UpdateDayCap(
                                state.selectedDate.toString(),
                                (summary.effectiveCapMinutes + 30).coerceAtMost(600),
                            )
                        )
                    }) {
                        Text("+۳۰ دقیقه")
                    }
                }
            }

            items(summary.allTasksForDay, key = { it.id }) { task ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .reveal(task.id % 8),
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
                        TextButton(onClick = {
                            viewModel.onIntent(
                                PlanIntent.MoveTask(
                                    state.selectedDate.toString(),
                                    task,
                                    state.selectedDate.plusDays(1).toString(),
                                )
                            )
                        }) {
                            Text("انتقال به فردا")
                        }
                    }
                }
            }
        }
    }
}
