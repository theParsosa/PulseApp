package com.pulse.ui.designsystem

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pulse.domain.date.HijriCalendar
import com.pulse.domain.date.IranianHolidays
import com.pulse.domain.date.JalaliCalendar
import com.pulse.domain.date.JalaliDate
import com.pulse.domain.text.toPersianDigits
import com.pulse.domain.text.toPersianDuration
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Immutable
data class CalendarDayUiMarker(
    val dateKey: String,
    val plannedMinutes: Int = 0,
    val completedMinutes: Int = 0,
    val completedCount: Int = 0,
    val totalCount: Int = 0,
    val isOverCap: Boolean = false,
    val isExamDay: Boolean = false,
    val examTitle: String? = null,
)

private val WEEKDAY_HEADERS_FA = listOf("ش", "ی", "د", "س", "چ", "پ", "ج")

@Composable
fun JalaliMonthCalendar(
    selectedDateKey: String,
    todayDateKey: String,
    markersByDate: Map<String, CalendarDayUiMarker>,
    onSelectDate: (String) -> Unit,
    modifier: Modifier = Modifier,
    showFooterSummary: Boolean = true,
    eventDates: Set<String> = emptySet(),
    showTriCalendarDigits: Boolean = false,
    showCardContainer: Boolean = true,
    showTodayJumpButton: Boolean = true,
) {
    val cs = MaterialTheme.colorScheme
    val view = LocalView.current

    val selectedLocal = remember(selectedDateKey) {
        runCatching { LocalDate.parse(selectedDateKey) }.getOrElse { LocalDate.now() }
    }
    val todayLocal = remember(todayDateKey) {
        runCatching { LocalDate.parse(todayDateKey) }.getOrElse { LocalDate.now() }
    }
    val initialJalali = remember(selectedLocal) { JalaliCalendar.fromLocalDate(selectedLocal) }
    val todayJalali = remember(todayLocal) { JalaliCalendar.fromLocalDate(todayLocal) }

    var displayedYear by remember { mutableIntStateOf(initialJalali.year) }
    var displayedMonth by remember { mutableIntStateOf(initialJalali.month) }
    var slideDirection by remember { mutableIntStateOf(1) }

    LaunchedEffect(selectedDateKey) {
        val j = JalaliCalendar.fromLocalDate(selectedLocal)
        val oldKey = displayedYear * 12 + displayedMonth
        val newKey = j.year * 12 + j.month
        if (oldKey != newKey) {
            slideDirection = if (newKey > oldKey) 1 else -1
            displayedYear = j.year
            displayedMonth = j.month
        }
    }

    fun stepMonth(delta: Int) {
        PulseHaptics.tap(view)
        slideDirection = if (delta >= 0) 1 else -1
        var m = displayedMonth + delta
        var y = displayedYear
        while (m > 12) {
            m -= 12
            y += 1
        }
        while (m < 1) {
            m += 12
            y -= 1
        }
        displayedYear = y
        displayedMonth = m
    }

    val isViewingTodayMonth = displayedYear == todayJalali.year && displayedMonth == todayJalali.month
    val showTodayJump = !isViewingTodayMonth || selectedDateKey != todayDateKey

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = if (showCardContainer) cs.surfaceContainerLow else Color.Transparent,
        tonalElevation = if (showCardContainer) 1.dp else 0.dp,
        border = if (showCardContainer) BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.4f)) else null,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = if (showCardContainer) 14.dp else 4.dp,
                    vertical = if (showCardContainer) 14.dp else 6.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Month & Year Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 40.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    FilledTonalIconButton(
                        onClick = { stepMonth(-1) },
                        modifier = Modifier.size(34.dp),
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = cs.surfaceContainerHigh,
                            contentColor = cs.onSurface,
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                            contentDescription = "ماه قبل",
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Text(
                        text = "${JalaliDate.monthName(displayedMonth)} ${displayedYear.toPersianDigits()}",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = cs.onSurface,
                    )
                    FilledTonalIconButton(
                        onClick = { stepMonth(1) },
                        modifier = Modifier.size(34.dp),
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = cs.surfaceContainerHigh,
                            contentColor = cs.onSurface,
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = "ماه بعد",
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                if (showTodayJumpButton && showTodayJump) {
                    TextButton(
                        onClick = {
                            PulseHaptics.tap(view)
                            val oldKey = displayedYear * 12 + displayedMonth
                            val newKey = todayJalali.year * 12 + todayJalali.month
                            slideDirection = if (newKey >= oldKey) 1 else -1
                            displayedYear = todayJalali.year
                            displayedMonth = todayJalali.month
                            onSelectDate(todayDateKey)
                        },
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Today,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.size(4.dp))
                        Text("امروز", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            // Weekday Header Row (Saturday first)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                WEEKDAY_HEADERS_FA.forEachIndexed { index, label ->
                    val isFriday = index == 6
                    Text(
                        text = label,
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isFriday) cs.error.copy(alpha = 0.85f) else cs.onSurfaceVariant,
                    )
                }
            }

            // Animated Month Grid
            val monthKey = displayedYear * 100 + displayedMonth
            AnimatedContent(
                targetState = monthKey,
                transitionSpec = {
                    val dir = slideDirection
                    (slideInHorizontally(tween(220)) { w -> -dir * (w / 4) } + fadeIn(tween(180)))
                        .togetherWith(
                            slideOutHorizontally(tween(200)) { w -> dir * (w / 4) } + fadeOut(tween(140)),
                        )
                        .using(SizeTransform(clip = false))
                },
                label = "jalali_month_grid",
            ) { key ->
                val y = key / 100
                val m = key % 100
                val daysInMonth = remember(y, m) { JalaliCalendar.monthLength(y, m) }
                val startOffset = remember(y, m) {
                    val firstLocal = JalaliCalendar.toLocalDate(y, m, 1)
                    (firstLocal.dayOfWeek.value + 1) % 7
                }
                val totalCells = startOffset + daysInMonth
                val rowCount = (totalCells + 6) / 7

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    for (rowIdx in 0 until rowCount) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            for (colIdx in 0 until 7) {
                                val cellIndex = rowIdx * 7 + colIdx
                                val dayNum = cellIndex - startOffset + 1
                                if (dayNum !in 1..daysInMonth) {
                                    Spacer(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(44.dp),
                                    )
                                } else {
                                    val cellLocal = remember(y, m, dayNum) {
                                        JalaliCalendar.toLocalDate(y, m, dayNum)
                                    }
                                    val cellDateKey = remember(cellLocal) {
                                        cellLocal.format(DateTimeFormatter.ISO_LOCAL_DATE)
                                    }
                                    val isSelected = cellDateKey == selectedDateKey
                                    val isToday = cellDateKey == todayDateKey
                                    val isRedDay = remember(cellLocal) { IranianHolidays.isRedDay(cellLocal) }
                                    val marker = markersByDate[cellDateKey]

                                    CalendarDayCell(
                                        dayNumber = dayNum,
                                        gregorianDay = cellLocal.dayOfMonth,
                                        hijriDay = if (showTriCalendarDigits) HijriCalendar.fromLocalDate(cellLocal).day else null,
                                        isSelected = isSelected,
                                        isToday = isToday,
                                        isRedDay = isRedDay,
                                        marker = marker,
                                        hasExternalEvent = cellDateKey in eventDates,
                                        showTriCalendarDigits = showTriCalendarDigits,
                                        onClick = {
                                            PulseHaptics.tap(view)
                                            onSelectDate(cellDateKey)
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (showFooterSummary) {
                val selectedJalali = remember(selectedLocal) { JalaliCalendar.fromLocalDate(selectedLocal) }
                val selectedMarker = markersByDate[selectedDateKey]
                val holidayTitle = remember(selectedLocal) { IranianHolidays.officialHolidayTitle(selectedLocal) }
                val isFriday = remember(selectedLocal) { selectedLocal.dayOfWeek == DayOfWeek.FRIDAY }

                Surface(
                    shape = PulseShapes.Control,
                    color = cs.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = selectedJalali.formatLongPersian(),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = cs.onSurface,
                            )
                            val rightBadgeText = when {
                                selectedMarker?.examTitle != null -> selectedMarker.examTitle
                                selectedMarker != null && selectedMarker.totalCount > 0 ->
                                    "${selectedMarker.completedCount.toPersianDigits()} از ${selectedMarker.totalCount.toPersianDigits()} وظیفه · ${selectedMarker.plannedMinutes.toPersianDuration()}"
                                selectedMarker != null && selectedMarker.plannedMinutes > 0 ->
                                    "${selectedMarker.completedMinutes.toPersianDuration()} از ${selectedMarker.plannedMinutes.toPersianDuration()}"
                                holidayTitle != null -> holidayTitle
                                isFriday -> "جمعه"
                                else -> "بدون برنامه ثبت‌شده"
                            }
                            Text(
                                text = rightBadgeText,
                                style = MaterialTheme.typography.labelMedium,
                                color = when {
                                    selectedMarker?.examTitle != null -> cs.tertiary
                                    holidayTitle != null || isFriday -> cs.error
                                    else -> cs.onSurfaceVariant
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (selectedMarker?.examTitle != null && holidayTitle != null) {
                            Text(
                                text = holidayTitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.error,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarDayCell(
    dayNumber: Int,
    gregorianDay: Int = 0,
    hijriDay: Int? = null,
    isSelected: Boolean,
    isToday: Boolean,
    isRedDay: Boolean,
    marker: CalendarDayUiMarker?,
    hasExternalEvent: Boolean = false,
    showTriCalendarDigits: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val isExam = marker?.isExamDay == true
    val hasTasks = (marker?.totalCount ?: 0) > 0 || (marker?.plannedMinutes ?: 0) > 0
    val allDone = hasTasks && if ((marker?.totalCount ?: 0) > 0) {
        marker!!.completedCount >= marker.totalCount
    } else {
        (marker?.plannedMinutes ?: 0) > 0 && marker!!.completedMinutes >= marker.plannedMinutes
    }

    val containerColor = when {
        isSelected -> cs.primary
        isToday -> cs.primaryContainer.copy(alpha = 0.72f)
        isExam -> cs.tertiaryContainer.copy(alpha = 0.55f)
        else -> cs.surface.copy(alpha = 0f)
    }
    val contentColor = when {
        isSelected -> cs.onPrimary
        isRedDay -> cs.error
        isToday -> cs.onPrimaryContainer
        isExam -> cs.onTertiaryContainer
        else -> cs.onSurface
    }
    val borderStroke = when {
        isToday && !isSelected -> BorderStroke(1.25.dp, cs.primary.copy(alpha = 0.75f))
        else -> null
    }

    val shape = PulseShapes.Chip
    val a11yLabel = buildString {
        append(dayNumber.toPersianDigits())
        if (isToday) append(" امروز")
        if (isExam) append(" روز آزمون")
        if (marker != null && marker.totalCount > 0) {
            append(" ${marker.totalCount.toPersianDigits()} وظیفه")
        }
    }

    Surface(
        shape = shape,
        color = containerColor,
        border = borderStroke,
        modifier = modifier
            .height(if (showTriCalendarDigits) 54.dp else 44.dp)
            .clip(shape)
            .semantics { contentDescription = a11yLabel }
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = 3.dp, horizontal = 4.dp),
        ) {
            if (showTriCalendarDigits && hijriDay != null) {
                // Corner placement mirrors the header strip: Gregorian at start (under «میلادی»), Hijri at end (under «قمری»).
                val subStyle = MaterialTheme.typography.labelSmall.copy(
                    fontSize = androidx.compose.ui.unit.TextUnit(9f, androidx.compose.ui.unit.TextUnitType.Sp),
                )
                Text(
                    text = gregorianDay.toString(),
                    style = subStyle.copy(fontFamily = FontFamily.SansSerif),
                    color = contentColor.copy(alpha = 0.6f),
                    maxLines = 1,
                    modifier = Modifier.align(Alignment.TopStart),
                )
                Text(
                    text = hijriDay.toPersianDigits(),
                    style = subStyle,
                    color = contentColor.copy(alpha = 0.6f),
                    maxLines = 1,
                    modifier = Modifier.align(Alignment.TopEnd),
                )
            }
            Column(
                modifier = Modifier.padding(top = if (showTriCalendarDigits) 8.dp else 0.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = dayNumber.toPersianDigits(),
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = if (isSelected || isToday || isExam) FontWeight.Bold else FontWeight.Medium,
                    ),
                    color = contentColor,
                )

                // Status indicator dots row
                Row(
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.height(6.dp),
                ) {
                    if (isExam) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = if (isSelected) cs.onPrimary else cs.tertiary,
                            modifier = Modifier.size(7.dp),
                        )
                    }
                    if (hasExternalEvent) {
                        Box(
                            modifier = Modifier
                                .size(4.dp)
                                .clip(CircleShape)
                                .background(if (isSelected) cs.onPrimary.copy(alpha = 0.85f) else cs.tertiary),
                        )
                    }
                    if (hasTasks) {
                        val dotColor = when {
                            isSelected -> cs.onPrimary
                            marker?.isOverCap == true -> cs.error
                            allDone -> cs.secondary
                            else -> cs.primary
                        }
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(dotColor),
                        )
                    }
                }
            }
        }
    }
}
