package com.pulse.feature.plan

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.pulse.domain.date.JalaliCalendar
import com.pulse.domain.model.PlanDay
import com.pulse.domain.model.StudyTask
import com.pulse.domain.text.bidiIsolate
import com.pulse.domain.text.toPersianDigits
import com.pulse.domain.text.toPersianDuration
import com.pulse.domain.text.toPersianDurationCompact
import com.pulse.domain.text.toPersianTaskTitle
import java.time.LocalDate

/** G11: timeline chip with completion bar, done/overload marker and exam star. */
@Composable
internal fun PlanDayChip(day: PlanDay, load: DayLoad?, selected: Boolean, isToday: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val date = LocalDate.parse(day.localDate)
    val overloaded = load?.isOverloaded == true
    val desc = buildString {
        append("روز ${day.dayNumber.toPersianDigits()}، ${JalaliCalendar.formatShort(date)}")
        if (isToday) append("، امروز")
        if (day.isExamDay) append("، روز آزمون")
        if (load != null && load.plannedMinutes > 0) {
            append("، ${load.completedMinutes.toPersianDuration()} از ${load.plannedMinutes.toPersianDuration()} انجام شده")
        }
        if (overloaded) append("، بیش از ظرفیت")
    }
    Surface(
        selected = selected,
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) scheme.secondaryContainer else scheme.surfaceContainerLow,
        contentColor = if (selected) scheme.onSecondaryContainer else scheme.onSurface,
        border = when {
            overloaded -> BorderStroke(1.dp, scheme.error)
            isToday && !selected -> BorderStroke(1.dp, scheme.primary)
            else -> null
        },
        modifier = Modifier.semantics { contentDescription = desc; role = Role.Tab },
    ) {
        Column(
            modifier = Modifier
                .clearAndSetSemantics {}
                .padding(horizontal = 10.dp, vertical = 8.dp)
                .width(76.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("روز ${day.dayNumber.toPersianDigits()}", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                if (day.isExamDay) Icon(Icons.Rounded.Star, null, tint = scheme.tertiary, modifier = Modifier.size(14.dp))
                when {
                    overloaded -> Icon(Icons.Rounded.Warning, null, tint = scheme.error, modifier = Modifier.size(14.dp))
                    load?.isDone == true -> Icon(Icons.Rounded.CheckCircle, null, tint = scheme.primary, modifier = Modifier.size(14.dp))
                }
            }
            Text(JalaliCalendar.formatShort(date), style = MaterialTheme.typography.labelSmall, maxLines = 1)
            LinearProgressIndicator(
                progress = { load?.progress ?: 0f },
                modifier = Modifier.fillMaxWidth().height(4.dp),
                color = if (overloaded) scheme.error else scheme.primary,
                trackColor = scheme.surfaceVariant,
                drawStopIndicator = {},
            )
        }
    }
}

/** G12: real stepper with load bar and a visible over-capacity warning. */
@Composable
internal fun CapStepperCard(capMinutes: Int, loadMinutes: Int, completedMinutes: Int, onCapChange: (Int) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val over = loadMinutes - capMinutes
    val ratio = when {
        capMinutes <= 0 -> if (loadMinutes > 0) 1f else 0f
        else -> (loadMinutes.toFloat() / capMinutes).coerceIn(0f, 1f)
    }
    Surface(shape = RoundedCornerShape(20.dp), color = scheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("ظرفیت روز", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "بار: ${loadMinutes.toPersianDurationCompact()} · انجام‌شده: ${completedMinutes.toPersianDurationCompact()}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant,
                    )
                }
                FilledTonalIconButton(
                    onClick = { onCapChange((capMinutes - CAP_STEP_MINUTES).coerceAtLeast(0)) },
                    enabled = capMinutes > 0,
                ) { Icon(Icons.Rounded.Remove, contentDescription = "کاهش ظرفیت ۱۵ دقیقه") }
                Text(
                    text = capMinutes.toPersianDurationCompact(),
                    style = MaterialTheme.typography.titleLarge,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .widthIn(min = 64.dp)
                        .semantics {
                            liveRegion = LiveRegionMode.Polite
                            contentDescription = "ظرفیت ${capMinutes.toPersianDuration()}"
                        },
                )
                FilledTonalIconButton(
                    onClick = { onCapChange((capMinutes + CAP_STEP_MINUTES).coerceAtMost(CAP_MAX_MINUTES)) },
                    enabled = capMinutes < CAP_MAX_MINUTES,
                ) { Icon(Icons.Rounded.Add, contentDescription = "افزایش ظرفیت ۱۵ دقیقه") }
            }
            LinearProgressIndicator(
                progress = { ratio },
                modifier = Modifier.fillMaxWidth().height(8.dp),
                color = if (over > 0) scheme.error else scheme.primary,
                trackColor = scheme.surfaceVariant,
            )
            AnimatedVisibility(visible = over > 0) {
                Surface(shape = RoundedCornerShape(14.dp), color = scheme.errorContainer, contentColor = scheme.onErrorContainer) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.Warning, contentDescription = null)
                        Text(
                            "${over.coerceAtLeast(0).toPersianDuration()} بیش از ظرفیت؛ ظرفیت را بالا ببرید یا تسکی را جابه‌جا کنید.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        }
    }
}

/** G13: move sheet with a Jalali plan-day picker showing each target's load after the move. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MoveTaskSheet(
    task: StudyTask,
    sourceDate: LocalDate,
    today: LocalDate,
    days: List<PlanDay>,
    dayLoads: Map<String, DayLoad>,
    onMove: (LocalDate) -> Unit,
    onDismiss: () -> Unit,
) {
    val targets = remember(days, sourceDate, today) {
        days.map { LocalDate.parse(it.localDate) to it }
            .filter { (d, _) -> d != sourceDate && !d.isBefore(today) }
    }
    val tomorrow = sourceDate.plusDays(1)
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("انتقال تسک به روز دیگر", style = MaterialTheme.typography.titleLarge)
            Text(
                "${task.title.toPersianTaskTitle().bidiIsolate()} · ${task.minutes.toPersianDuration()}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (targets.any { it.first == tomorrow }) {
                Button(onClick = { onMove(tomorrow) }, modifier = Modifier.fillMaxWidth()) { Text("انتقال سریع به فردا") }
            }
            if (targets.isEmpty()) {
                Text("روز دیگری در برنامه باقی نمانده است.", style = MaterialTheme.typography.bodyMedium)
            } else {
                Text("یا یک روز از برنامه را انتخاب کنید", style = MaterialTheme.typography.labelLarge)
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(96.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(targets, key = { it.second.dayNumber }) { (date, day) ->
                        val load = dayLoads[day.localDate]
                        MoveTargetCell(
                            date = date,
                            day = day,
                            loadAfter = (load?.plannedMinutes ?: 0) + task.minutes,
                            cap = load?.capMinutes ?: day.capMinutes,
                            isToday = date == today,
                            onClick = { onMove(date) },
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun MoveTargetCell(date: LocalDate, day: PlanDay, loadAfter: Int, cap: Int, isToday: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val over = loadAfter > cap
    val desc = "${JalaliCalendar.formatShort(date)}، روز ${day.dayNumber.toPersianDigits()}" +
        (if (isToday) "، امروز" else "") +
        "، بار پس از انتقال ${loadAfter.toPersianDuration()} از ${cap.toPersianDuration()}" +
        (if (over) "، بیش از ظرفیت" else "")
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (over) scheme.errorContainer else scheme.surfaceContainerHigh,
        contentColor = if (over) scheme.onErrorContainer else scheme.onSurface,
        border = if (isToday) BorderStroke(1.dp, scheme.primary) else null,
        modifier = Modifier.semantics { contentDescription = desc; role = Role.Button },
    ) {
        Column(
            modifier = Modifier.clearAndSetSemantics {}.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(JalaliCalendar.formatShort(date), style = MaterialTheme.typography.labelLarge, maxLines = 1)
            Text(
                if (isToday) "امروز" else "روز ${day.dayNumber.toPersianDigits()}",
                style = MaterialTheme.typography.labelSmall,
            )
            Text(
                "${loadAfter.toPersianDigits()} از ${cap.toPersianDigits()} د",
                style = MaterialTheme.typography.labelSmall,
                color = if (over) scheme.error else scheme.onSurfaceVariant,
            )
        }
    }
}
