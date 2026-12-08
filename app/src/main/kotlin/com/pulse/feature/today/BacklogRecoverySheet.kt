package com.pulse.feature.today

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pulse.domain.engine.BacklogFit
import com.pulse.domain.engine.BacklogRecommendation
import com.pulse.domain.model.PlanDay
import com.pulse.domain.text.bidiIsolate
import com.pulse.domain.text.toPersianDigits
import com.pulse.domain.text.toPersianDurationCompact
import com.pulse.domain.text.toPersianSubject
import com.pulse.domain.text.toPersianTaskTitle
import java.time.LocalDate

private sealed interface TaskChoice {
    data class MoveTo(val date: String, val dayNumber: Int) : TaskChoice
    data object MarkDone : TaskChoice
    data object Keep : TaskChoice
}

@OptIn(ExperimentalMaterial3Api::class)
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
        mutableStateMapOf<Int, TaskChoice>().apply {
            recommendations.forEach {
                put(it.task.id, TaskChoice.MoveTo(it.recommendedDate, it.recommendedDayNumber))
            }
        }
    }
    val todayIso = today.toString()
    val todayDay = candidateDays.firstOrNull { it.localDate == todayIso }
    val totalMinutes = recommendations.sumOf { it.task.minutes }
    val scheme = MaterialTheme.colorScheme

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "مدیریت تسک‌های جامانده",
                    style = MaterialTheme.typography.titleLarge,
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = scheme.tertiaryContainer,
                    contentColor = scheme.onTertiaryContainer,
                ) {
                    Text(
                        text = "${recommendations.size.toPersianDigits()} تسک · ${totalMinutes.toPersianDurationCompact()}",
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
            Text(
                text = "توزیع خودکار روی روزهای دارای ظرفیت خالی؛ برای هر تسک قابل تغییر است.",
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(recommendations, key = { it.task.id }) { rec ->
                    val choice = choices[rec.task.id] ?: TaskChoice.MoveTo(rec.recommendedDate, rec.recommendedDayNumber)
                    BacklogTaskCard(
                        rec = rec,
                        choice = choice,
                        candidateDays = candidateDays,
                        todayDay = todayDay,
                        onSelect = { choices[rec.task.id] = it },
                    )
                }
            }

            val activeCount = recommendations.count {
                (choices[it.task.id] ?: TaskChoice.MoveTo(it.recommendedDate, it.recommendedDayNumber)) !is TaskChoice.Keep
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    enabled = activeCount > 0,
                    onClick = {
                        val decisions = recommendations.mapNotNull { rec ->
                            when (val c = choices[rec.task.id] ?: TaskChoice.MoveTo(rec.recommendedDate, rec.recommendedDayNumber)) {
                                is TaskChoice.MoveTo -> BacklogDecision.Move(rec.task, rec.sourceDate, c.date)
                                TaskChoice.MarkDone -> BacklogDecision.MarkDone(rec.task)
                                TaskChoice.Keep -> null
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

@Composable
private fun BacklogTaskCard(
    rec: BacklogRecommendation,
    choice: TaskChoice,
    candidateDays: List<PlanDay>,
    todayDay: PlanDay?,
    onSelect: (TaskChoice) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val isStretch = rec.fit == BacklogFit.STRETCH
    var dayMenuExpanded by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = scheme.surfaceContainerLow,
        border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.28f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = rec.task.title.toPersianTaskTitle().bidiIsolate(),
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${rec.task.subject.toPersianSubject().bidiIsolate()} · روز ${rec.task.dayNumber.toPersianDigits()} (${rec.task.minutes.toPersianDurationCompact()})",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (isStretch) scheme.errorContainer else scheme.secondaryContainer,
                    contentColor = if (isStretch) scheme.onErrorContainer else scheme.onSecondaryContainer,
                ) {
                    Text(
                        text = if (isStretch) "سرریز +${rec.overMinutes.toPersianDurationCompact()}" else "جای امن",
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val moveChoice = choice as? TaskChoice.MoveTo
                val isTodaySelected = todayDay != null && moveChoice?.date == todayDay.localDate
                val isOtherDaySelected = moveChoice != null && !isTodaySelected
                val displayDayNum = moveChoice?.dayNumber ?: rec.recommendedDayNumber

                Box(modifier = Modifier.weight(1.35f)) {
                    CompactSegmentPill(
                        label = if (displayDayNum == rec.recommendedDayNumber) {
                            "روز ${displayDayNum.toPersianDigits()} ★"
                        } else {
                            "روز ${displayDayNum.toPersianDigits()}"
                        },
                        selected = isOtherDaySelected,
                        trailingDropdown = true,
                        onClick = { dayMenuExpanded = true },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    DropdownMenu(
                        expanded = dayMenuExpanded,
                        onDismissRequest = { dayMenuExpanded = false },
                    ) {
                        candidateDays.forEach { day ->
                            val isRec = day.dayNumber == rec.recommendedDayNumber
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = if (isRec) {
                                            "روز ${day.dayNumber.toPersianDigits()} (پیشنهاد هوشمند ★)"
                                        } else {
                                            "روز ${day.dayNumber.toPersianDigits()}"
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                },
                                onClick = {
                                    dayMenuExpanded = false
                                    onSelect(TaskChoice.MoveTo(day.localDate, day.dayNumber))
                                },
                            )
                        }
                    }
                }

                if (todayDay != null) {
                    CompactSegmentPill(
                        label = "امروز",
                        selected = isTodaySelected,
                        onClick = { onSelect(TaskChoice.MoveTo(todayDay.localDate, todayDay.dayNumber)) },
                        modifier = Modifier.weight(0.9f),
                    )
                }

                CompactSegmentPill(
                    label = "انجام شد",
                    selected = choice is TaskChoice.MarkDone,
                    leadingCheck = choice is TaskChoice.MarkDone,
                    onClick = { onSelect(TaskChoice.MarkDone) },
                    modifier = Modifier.weight(1f),
                )

                CompactSegmentPill(
                    label = "بماند",
                    selected = choice is TaskChoice.Keep,
                    onClick = { onSelect(TaskChoice.Keep) },
                    modifier = Modifier.weight(0.85f),
                )
            }
        }
    }
}

@Composable
private fun CompactSegmentPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingCheck: Boolean = false,
    trailingDropdown: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (selected) scheme.primaryContainer else scheme.surfaceContainerHigh,
        contentColor = if (selected) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
        border = if (selected) BorderStroke(1.dp, scheme.primary.copy(alpha = 0.45f)) else null,
        modifier = modifier.height(34.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (leadingCheck) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp).padding(end = 2.dp),
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (trailingDropdown) {
                Icon(
                    imageVector = Icons.Rounded.ArrowDropDown,
                    contentDescription = "انتخاب روز",
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}
