package com.pulse.feature.calendar

import com.pulse.ui.designsystem.PulseShapes
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Cake
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pulse.domain.date.OccasionCategory
import com.pulse.domain.text.bidiIsolate
import com.pulse.domain.text.toPersianDuration
import com.pulse.ui.designsystem.JalaliMonthCalendar
import com.pulse.ui.designsystem.segmentedItemShape
import com.pulse.ui.designsystem.tabular
import java.time.LocalDate

@Composable
fun CalendarRoute(
    viewModel: CalendarViewModel,
    onOpenSettings: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    CalendarScreen(
        state = state,
        onIntent = viewModel::onIntent,
        onOpenSettings = onOpenSettings,
    )
}

@Composable
fun CalendarScreen(
    state: CalendarUiState,
    onIntent: (CalendarIntent) -> Unit,
    onOpenSettings: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(key = "header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "تقویم",
                    style = MaterialTheme.typography.headlineMedium,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    androidx.compose.animation.AnimatedVisibility(visible = state.selectedDate != state.today) {
                        Surface(
                            onClick = { onIntent(CalendarIntent.JumpToToday) },
                            shape = CircleShape,
                            color = cs.primaryContainer,
                        ) {
                            Text(
                                text = "امروز",
                                style = MaterialTheme.typography.labelLarge,
                                color = cs.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Rounded.Settings, contentDescription = "تنظیمات")
                    }
                }
            }
        }

        // Artistic Minimal Tri-Calendar Hero Card
        item(key = "tri-card") {
            Card(
                shape = PulseShapes.Card,
                colors = CardDefaults.cardColors(containerColor = cs.primaryContainer),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = state.jalaliLong,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = cs.onPrimaryContainer,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = cs.surface.copy(alpha = 0.65f),
                            modifier = Modifier.weight(1f),
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text("میلادی", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                                Text(
                                    text = state.gregorianEn.bidiIsolate(),
                                    style = MaterialTheme.typography.labelLarge.tabular,
                                    color = cs.onSurface,
                                    maxLines = 1,
                                )
                            }
                        }
                        Surface(
                            shape = CircleShape,
                            color = cs.surface.copy(alpha = 0.65f),
                            modifier = Modifier.weight(1f),
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text("قمری", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                                Text(
                                    text = state.hijriLong,
                                    style = MaterialTheme.typography.labelLarge.tabular,
                                    color = cs.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Tri-Calendar Month Grid
        item(key = "month-grid") {
            JalaliMonthCalendar(
                selectedDateKey = state.selectedDate.toString(),
                todayDateKey = state.today.toString(),
                markersByDate = state.markersByDate,
                eventDates = state.eventDates,
                showTriCalendarDigits = true,
                showFooterSummary = false,
                showTodayJumpButton = false,
                onSelectDate = { iso -> onIntent(CalendarIntent.SelectDate(LocalDate.parse(iso))) },
            )
        }

        // Toggleable Occasion Categories
        item(key = "category-toggles") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OccasionCategory.entries.forEach { cat ->
                    val active = cat in state.enabledCategories
                    FilterChip(
                        selected = active,
                        onClick = { onIntent(CalendarIntent.ToggleCategory(cat)) },
                        label = { Text(cat.labelFa) },
                    )
                }
            }
        }

        // Occasions & On-This-Day Births/Deaths
        if (state.occasions.isEmpty()) {
            item(key = "no-occasions") {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = cs.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "مناسبت یا رویداد تاریخی فعالی برای این روز ثبت نشده است.",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
        } else {
            itemsIndexed(
                items = state.occasions,
                key = { idx, occ -> "occ-$idx-${occ.title}" },
            ) { idx, occ ->
                val shape = segmentedItemShape(
                    index = idx,
                    count = state.occasions.size,
                    outer = 20.dp,
                    inner = 6.dp,
                )
                val icon = when (occ.category) {
                    OccasionCategory.WORLD_FAMOUS -> Icons.Rounded.Public
                    OccasionCategory.ON_THIS_DAY_BIO -> Icons.Rounded.Cake
                    else -> Icons.Rounded.AutoAwesome
                }
                Surface(
                    shape = shape,
                    color = if (occ.isHoliday) cs.errorContainer.copy(alpha = 0.55f) else cs.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = if (occ.isHoliday) cs.error else cs.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = occ.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            val sub = buildString {
                                append(occ.category.labelFa)
                                if (occ.subtitle.isNotBlank()) {
                                    append(" · ")
                                    append(occ.subtitle)
                                }
                            }
                            Text(
                                text = sub,
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        // Device/Google Calendar Events for Selected Day
        if (state.externalEvents.isNotEmpty()) {
            item(key = "ext-header") {
                Text(
                    text = "رویدادهای تقویم گوشی",
                    style = MaterialTheme.typography.labelLarge,
                    color = cs.primary,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            itemsIndexed(
                items = state.externalEvents,
                key = { _, ev -> "ext-${ev.eventId}-${ev.startEpochMillis}" },
            ) { idx, ev ->
                Surface(
                    shape = segmentedItemShape(
                        index = idx,
                        count = state.externalEvents.size,
                        outer = 18.dp,
                        inner = 6.dp,
                    ),
                    color = cs.secondaryContainer.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = ev.title.bidiIsolate(),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    )
                }
            }
        }

        // Tasks for Selected Day
        if (state.dayTasks.isNotEmpty()) {
            item(key = "tasks-header") {
                Text(
                    text = "برنامه مطالعه این روز",
                    style = MaterialTheme.typography.labelLarge,
                    color = cs.primary,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            itemsIndexed(
                items = state.dayTasks,
                key = { _, occ -> "caltask-${occ.item.id}:${occ.occurrenceKey}" },
            ) { idx, occ ->
                Surface(
                    onClick = { onIntent(CalendarIntent.ToggleTaskDone(occ.item.id, occ.occurrenceKey, !occ.done)) },
                    shape = segmentedItemShape(
                        index = idx,
                        count = state.dayTasks.size,
                        outer = 18.dp,
                        inner = 6.dp,
                    ),
                    color = cs.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = if (occ.done) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                            contentDescription = null,
                            tint = if (occ.done) cs.secondary else cs.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = occ.item.title.bidiIsolate(),
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    textDecoration = if (occ.done) TextDecoration.LineThrough else TextDecoration.None,
                                ),
                            )
                            Text(
                                text = "${occ.subject?.name ?: "عمومی"} · ${occ.item.estimatedMinutes.toPersianDuration()}",
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}
