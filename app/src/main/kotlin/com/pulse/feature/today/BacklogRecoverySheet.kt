package com.pulse.feature.today

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pulse.domain.engine.BacklogFit
import com.pulse.domain.engine.BacklogRecommendation
import com.pulse.domain.model.PlanDay
import com.pulse.domain.text.bidiIsolate
import com.pulse.domain.text.toPersianDigits
import com.pulse.domain.text.toPersianDuration
import com.pulse.domain.text.toPersianSubject
import com.pulse.domain.text.toPersianTaskTitle
import java.time.LocalDate

private enum class RowChoiceKind { SMART, TODAY, TOMORROW, DONE, KEEP }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BacklogRecoverySheet(
    recommendations: List<BacklogRecommendation>,
    candidateDays: List<PlanDay>,
    today: LocalDate,
    onDismiss: () -> Unit,
    onApply: (List<BacklogDecision>) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val choices = remember(recommendations) {
        mutableStateMapOf<Int, RowChoiceKind>().apply {
            recommendations.forEach { put(it.task.id, RowChoiceKind.SMART) }
        }
    }
    val todayIso = today.toString()
    val tomorrowIso = today.plusDays(1).toString()
    val todayAvailable = candidateDays.any { it.localDate == todayIso }
    val tomorrowDay = candidateDays.firstOrNull { it.localDate == tomorrowIso }
    val totalMinutes = recommendations.sumOf { it.task.minutes }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "برنامه‌ریزی هوشمند تسک‌های جامانده",
                style = MaterialTheme.typography.titleLarge,
            )
            Text(
                text = "${recommendations.size.toPersianDigits()} تسک (${totalMinutes.toPersianDuration()}) · پیشنهاد خودکار آماده است؛ برای هر تسک می‌توانی جداگانه تصمیم بگیری.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(recommendations, key = { it.task.id }) { rec ->
                    val choice = choices[rec.task.id] ?: RowChoiceKind.SMART
                    val scheme = MaterialTheme.colorScheme
                    val isStretch = rec.fit == BacklogFit.STRETCH
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = scheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "${rec.task.subject.toPersianSubject().bidiIsolate()} · روز ${rec.task.dayNumber.toPersianDigits()} · ${rec.task.minutes.toPersianDuration()}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = scheme.onSurfaceVariant,
                                )
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isStretch) scheme.errorContainer else scheme.secondaryContainer,
                                    contentColor = if (isStretch) scheme.onErrorContainer else scheme.onSecondaryContainer,
                                ) {
                                    Text(
                                        text = rec.reasonFa,
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    )
                                }
                            }

                            Text(
                                text = rec.task.title.toPersianTaskTitle().bidiIsolate(),
                                style = MaterialTheme.typography.titleMedium,
                            )

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                FilterChip(
                                    selected = choice == RowChoiceKind.SMART,
                                    onClick = { choices[rec.task.id] = RowChoiceKind.SMART },
                                    label = { Text("پیشنهاد: روز ${rec.recommendedDayNumber.toPersianDigits()} ★") },
                                )
                                if (todayAvailable && rec.recommendedDate != todayIso) {
                                    FilterChip(
                                        selected = choice == RowChoiceKind.TODAY,
                                        onClick = { choices[rec.task.id] = RowChoiceKind.TODAY },
                                        label = { Text("امروز") },
                                    )
                                }
                                if (tomorrowDay != null && rec.recommendedDate != tomorrowIso) {
                                    FilterChip(
                                        selected = choice == RowChoiceKind.TOMORROW,
                                        onClick = { choices[rec.task.id] = RowChoiceKind.TOMORROW },
                                        label = { Text("فردا (روز ${tomorrowDay.dayNumber.toPersianDigits()})") },
                                    )
                                }
                                FilterChip(
                                    selected = choice == RowChoiceKind.DONE,
                                    onClick = { choices[rec.task.id] = RowChoiceKind.DONE },
                                    label = { Text("انجام شد") },
                                )
                                FilterChip(
                                    selected = choice == RowChoiceKind.KEEP,
                                    onClick = { choices[rec.task.id] = RowChoiceKind.KEEP },
                                    label = { Text("بماند") },
                                )
                            }
                        }
                    }
                }
            }

            val activeCount = recommendations.count { (choices[it.task.id] ?: RowChoiceKind.SMART) != RowChoiceKind.KEEP }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    enabled = activeCount > 0,
                    onClick = {
                        val decisions = recommendations.mapNotNull { rec ->
                            when (choices[rec.task.id] ?: RowChoiceKind.SMART) {
                                RowChoiceKind.SMART -> BacklogDecision.Move(rec.task, rec.sourceDate, rec.recommendedDate)
                                RowChoiceKind.TODAY -> BacklogDecision.Move(rec.task, rec.sourceDate, todayIso)
                                RowChoiceKind.TOMORROW -> tomorrowDay?.let {
                                    BacklogDecision.Move(rec.task, rec.sourceDate, it.localDate)
                                }
                                RowChoiceKind.DONE -> BacklogDecision.MarkDone(rec.task)
                                RowChoiceKind.KEEP -> null
                            }
                        }
                        onApply(decisions)
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Text("اعمال برنامه (${activeCount.toPersianDigits()} تسک)")
                }
                TextButton(onClick = onDismiss) {
                    Text("انصراف")
                }
            }
        }
    }
}
