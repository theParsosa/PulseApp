package com.pulse.feature.today

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pulse.domain.date.JalaliCalendar
import com.pulse.domain.engine.ResolvedStudyOccurrence
import com.pulse.domain.engine.SmartBacklogPlanner
import com.pulse.domain.text.bidiIsolate
import com.pulse.domain.text.toPersianDigits
import com.pulse.domain.text.toPersianDurationCompact
import com.pulse.ui.designsystem.PulseDatePickerDialog
import com.pulse.ui.designsystem.segmentedItemShape
import java.time.LocalDate
import java.time.temporal.ChronoUnit

private sealed interface UniversalTaskChoice {
    data class MoveTo(val date: String) : UniversalTaskChoice
    data object MarkDone : UniversalTaskChoice
    data object Keep : UniversalTaskChoice
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BacklogRecoverySheet(
    overdueOccurrences: List<ResolvedStudyOccurrence>,
    today: LocalDate,
    onDismiss: () -> Unit,
    onApply: (List<UniversalBacklogDecision>) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val todayIso = today.toString()
    val tomorrowIso = today.plusDays(1).toString()
    val candidateDates = remember(today) {
        (0L..6L).map { today.plusDays(it) }
    }
    val choices = remember(overdueOccurrences, todayIso) {
        mutableStateMapOf<String, UniversalTaskChoice>().apply {
            overdueOccurrences.forEach {
                put(it.item.id, UniversalTaskChoice.MoveTo(todayIso))
            }
        }
    }
    val totalMinutes = overdueOccurrences.sumOf { it.item.estimatedMinutes }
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
                    text = "مدیریت وظایف جامانده",
                    style = MaterialTheme.typography.titleLarge,
                )
                Surface(
                    shape = CircleShape,
                    color = scheme.primaryContainer,
                    contentColor = scheme.onPrimaryContainer,
                ) {
                    Text(
                        text = "${overdueOccurrences.size.toPersianDigits()} وظیفه · ${totalMinutes.toPersianDurationCompact()}",
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }

            if (overdueOccurrences.size > 1) {
                var selectedCap by remember { mutableStateOf<Int?>(null) }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "برای امروز چقدر وقت داری؟",
                        style = MaterialTheme.typography.labelMedium,
                        color = scheme.onSurfaceVariant,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(60 to "۱ ساعت", 120 to "۲ ساعت", 240 to "۴ ساعت").forEach { (mins, label) ->
                            FilterChip(
                                selected = selectedCap == mins,
                                onClick = {
                                    selectedCap = mins
                                    val plan = SmartBacklogPlanner.distributeUniversal(
                                        items = overdueOccurrences,
                                        todayDate = today,
                                        todayCapacityMinutes = mins,
                                    )
                                    plan.forEach { (id, targetIso) ->
                                        choices[id] = UniversalTaskChoice.MoveTo(targetIso)
                                    }
                                },
                                label = { Text(label) },
                            )
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
                contentPadding = PaddingValues(vertical = 2.dp),
            ) {
                itemsIndexed(overdueOccurrences, key = { _, it -> it.item.id }) { idx, occ ->
                    val overdueDays = runCatching {
                        ChronoUnit.DAYS.between(LocalDate.parse(occ.occurrenceDate), today).toInt().coerceAtLeast(1)
                    }.getOrDefault(1)
                    BacklogOccurrenceCard(
                        occurrence = occ,
                        overdueDays = overdueDays,
                        shape = segmentedItemShape(idx, overdueOccurrences.size, 18.dp, 6.dp),
                        choice = choices[occ.item.id] ?: UniversalTaskChoice.MoveTo(todayIso),
                        candidateDates = candidateDates,
                        todayIso = todayIso,
                        tomorrowIso = tomorrowIso,
                        onSelect = { choices[occ.item.id] = it },
                    )
                }
            }

            val actionCount = choices.values.count { it !is UniversalTaskChoice.Keep }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                ) {
                    Text("انصراف")
                }
                Button(
                    onClick = {
                        val decisions = overdueOccurrences.mapNotNull { occ ->
                            when (val c = choices[occ.item.id]) {
                                is UniversalTaskChoice.MoveTo -> UniversalBacklogDecision.Move(occ, c.date)
                                UniversalTaskChoice.MarkDone -> UniversalBacklogDecision.MarkDone(occ)
                                UniversalTaskChoice.Keep, null -> null
                            }
                        }
                        onApply(decisions)
                    },
                    enabled = actionCount > 0,
                    modifier = Modifier.weight(1.4f),
                ) {
                    Text(
                        if (actionCount > 0) "اعمال (${actionCount.toPersianDigits()})"
                        else "اعمال تغییرات",
                    )
                }
            }
        }
    }
}

@Composable
private fun BacklogOccurrenceCard(
    occurrence: ResolvedStudyOccurrence,
    overdueDays: Int,
    shape: Shape,
    choice: UniversalTaskChoice,
    candidateDates: List<LocalDate>,
    todayIso: String,
    tomorrowIso: String,
    onSelect: (UniversalTaskChoice) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    var dayMenuExpanded by remember { mutableStateOf(false) }

    Surface(
        shape = shape,
        color = scheme.surfaceContainerLow,
        border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.22f)),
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
                        text = occurrence.item.title.bidiIsolate(),
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val subjectTitle = occurrence.subject?.name ?: "عمومی"
                    Text(
                        text = "$subjectTitle · ${occurrence.item.estimatedMinutes.toPersianDurationCompact()}",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
                if (overdueDays > 1) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (overdueDays > 7) scheme.errorContainer else scheme.secondaryContainer,
                        contentColor = if (overdueDays > 7) scheme.onErrorContainer else scheme.onSecondaryContainer,
                    ) {
                        Text(
                            text = "${overdueDays.toPersianDigits()} روز تاخیر",
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box {
                    val moveTarget = (choice as? UniversalTaskChoice.MoveTo)?.date
                    val dayLabel = when (moveTarget) {
                        todayIso -> "امروز"
                        tomorrowIso -> "فردا"
                        null -> "انتقال به..."
                        else -> runCatching {
                            JalaliCalendar.formatShort(LocalDate.parse(moveTarget))
                        }.getOrDefault(moveTarget)
                    }
                    FilterChip(
                        selected = choice is UniversalTaskChoice.MoveTo,
                        onClick = { dayMenuExpanded = true },
                        label = { Text(dayLabel, maxLines = 1) },
                        leadingIcon = {
                            Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        trailingIcon = {
                            Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                    )
                    if (dayMenuExpanded) {
                        val todayDate = runCatching { LocalDate.parse(todayIso) }.getOrDefault(LocalDate.now())
                        val pickedDate = moveTarget?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: todayDate
                        PulseDatePickerDialog(
                            initialDate = pickedDate,
                            today = todayDate,
                            allowClear = false,
                            title = "انتقال به تاریخ",
                            onDismiss = { dayMenuExpanded = false },
                            onSelectDate = { d ->
                                if (d != null) {
                                    onSelect(UniversalTaskChoice.MoveTo(d.toString()))
                                }
                            },
                        )
                    }
                }

                FilterChip(
                    selected = choice is UniversalTaskChoice.MarkDone,
                    onClick = {
                        onSelect(
                            if (choice is UniversalTaskChoice.MarkDone) {
                                UniversalTaskChoice.MoveTo(todayIso)
                            } else {
                                UniversalTaskChoice.MarkDone
                            },
                        )
                    },
                    label = { Text("انجام شد", maxLines = 1) },
                    leadingIcon = {
                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                )

                Spacer(Modifier.width(2.dp))
                FilterChip(
                    selected = choice is UniversalTaskChoice.Keep,
                    onClick = { onSelect(UniversalTaskChoice.Keep) },
                    label = { Text("نگه‌دار", maxLines = 1) },
                )
            }
        }
    }
}
