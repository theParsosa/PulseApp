package com.pulse.feature.calendar

import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.HorizontalDivider
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pulse.domain.date.OccasionCategory
import com.pulse.domain.text.bidiIsolate
import com.pulse.domain.text.toPersianDuration
import com.pulse.feature.common.TaskEditorSheet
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
    var showAddTask by remember { mutableStateOf(false) }
    Box(modifier = Modifier.fillMaxSize()) {
        // Warm seamless ambient backdrop matching Today's atmosphere
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val primaryGlow = Brush.radialGradient(
                        colorStops = arrayOf(
                            0.0f to cs.primaryContainer.copy(alpha = 0.48f),
                            0.5f to cs.primaryContainer.copy(alpha = 0.14f),
                            1.0f to cs.primaryContainer.copy(alpha = 0f),
                        ),
                        center = Offset(size.width * 0.8f, size.height * 0.08f),
                        radius = maxOf(size.width, size.height) * 0.82f,
                    )
                    val secondaryGlow = Brush.radialGradient(
                        colorStops = arrayOf(
                            0.0f to cs.tertiaryContainer.copy(alpha = 0.28f),
                            0.6f to cs.tertiaryContainer.copy(alpha = 0.06f),
                            1.0f to cs.tertiaryContainer.copy(alpha = 0f),
                        ),
                        center = Offset(size.width * 0.12f, size.height * 0.62f),
                        radius = maxOf(size.width, size.height) * 0.72f,
                    )
                    onDrawBehind {
                        drawRect(primaryGlow)
                        drawRect(secondaryGlow)
                    }
                },
        )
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

        // Warm editorial tri-calendar masthead
        item(key = "tri-card") {
            Surface(
                shape = PulseShapes.Hero,
                color = cs.surfaceContainerLow.copy(alpha = 0.74f),
                border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = state.jalaliLong,
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Bold,
                        color = cs.primary,
                    )
                    HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.6f))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        AlmanacColumn(
                            label = "میلادی",
                            value = "\u2066${state.gregorianEn}\u2069",
                            isLatin = true,
                            modifier = Modifier.weight(1f),
                        )
                        VerticalDivider(color = cs.outlineVariant.copy(alpha = 0.6f))
                        AlmanacColumn(
                            label = "قمری",
                            value = state.hijriLong,
                            modifier = Modifier.weight(1f),
                        )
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

        // Occasions & On-This-Day Births/Deaths (category toggles live in Settings)
        item(key = "occ-header") {
            Text(
                text = "مناسبت‌های این روز",
                style = MaterialTheme.typography.labelLarge,
                color = cs.primary,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        if (state.occasions.isEmpty()) {
            item(key = "no-occasions") {
                Surface(
                    shape = PulseShapes.Control,
                    color = Color.Transparent,
                    border = BorderStroke(1.dp, cs.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "برای این روز مناسبتی ثبت نشده.",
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
                val isLast = idx == state.occasions.lastIndex
                val categoryColor = when {
                    occ.isHoliday -> cs.error
                    occ.category == OccasionCategory.IRAN_NATIONAL_ANCIENT -> cs.primary
                    occ.category == OccasionCategory.RELIGIOUS -> cs.tertiary
                    occ.category == OccasionCategory.WORLD_FAMOUS -> cs.secondary
                    else -> cs.onSurfaceVariant
                }
                val dotColor = categoryColor
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    // Timeline rail: dot + connector
                    Column(
                        modifier = Modifier
                            .width(12.dp)
                            .fillMaxHeight(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Spacer(Modifier.height(6.dp))
                        Box(
                            Modifier
                                .size(10.dp)
                                .background(dotColor, CircleShape),
                        )
                        if (!isLast) {
                            Box(
                                Modifier
                                    .padding(top = 4.dp)
                                    .width(2.dp)
                                    .weight(1f)
                                    .background(cs.outlineVariant),
                            )
                        }
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(bottom = if (isLast) 4.dp else 18.dp),
                    ) {
                        Text(
                            text = occ.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (occ.isHoliday) cs.error else cs.onSurface,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Surface(
                                shape = PulseShapes.Chip,
                                color = categoryColor.copy(alpha = 0.14f),
                            ) {
                                Text(
                                    text = if (occ.isHoliday) "تعطیل رسمی · ${occ.category.labelFa}" else occ.category.labelFa,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = categoryColor,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                )
                            }
                            if (occ.subtitle.isNotBlank()) {
                                Text(
                                    text = occ.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSurfaceVariant,
                                )
                            }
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
        item(key = "tasks-header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "برنامه‌های این روز",
                    style = MaterialTheme.typography.labelLarge,
                    color = cs.primary,
                )
                IconButton(
                    onClick = { showAddTask = true },
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "افزودن وظیفه به این روز",
                        tint = cs.primary,
                    )
                }
            }
        }
        if (state.dayTasks.isNotEmpty()) {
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

    if (showAddTask) {
        TaskEditorSheet(
            initialItem = null,
            subjects = state.subjects,
            defaultDate = state.selectedDate.toString(),
            onDismiss = { showAddTask = false },
            onSave = { item ->
                onIntent(CalendarIntent.SaveTask(item))
                showAddTask = false
            },
            onRequestNewSubject = {},
        )
    }
}

@Composable
private fun AlmanacColumn(
    label: String,
    value: String,
    isLatin: Boolean = false,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = if (isLatin) {
                MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.SansSerif)
            } else {
                MaterialTheme.typography.titleMedium
            },
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
