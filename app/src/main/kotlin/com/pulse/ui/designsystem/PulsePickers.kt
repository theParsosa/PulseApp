package com.pulse.ui.designsystem

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.pulse.domain.date.JalaliCalendar
import com.pulse.domain.text.bidiIsolate
import com.pulse.domain.text.toPersianDigits
import com.pulse.domain.text.toPersianDuration
import com.pulse.domain.text.toPersianDurationCompact
import java.time.DayOfWeek
import java.time.LocalDate
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private enum class ClockDialMode { HOUR, MINUTE }

/**
 * Animated circular Material 3 Expressive time picker dialog.
 * Supports smooth drag/tap dial selection for hours (1..12 + صبح/عصر) and exact minutes (0..59),
 * plus 1-minute fine steppers and quick time presets.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PulseTimePickerDialog(
    initialHour: Int,
    initialMinute: Int,
    onDismiss: () -> Unit,
    onConfirm: (hour: Int, minute: Int) -> Unit,
    onClear: (() -> Unit)? = null,
    title: String = "انتخاب ساعت دقیق",
) {
    val view = LocalView.current
    val cs = MaterialTheme.colorScheme
    val safeInitHour = initialHour.coerceIn(0, 23)
    val safeInitMin = initialMinute.coerceIn(0, 59)

    var hour24 by remember { mutableIntStateOf(safeInitHour) }
    var minute by remember { mutableIntStateOf(safeInitMin) }
    var dialMode by remember { mutableStateOf(ClockDialMode.HOUR) }

    val isPm = hour24 >= 12
    val hour12Display = when (val h = hour24 % 12) {
        0 -> 12
        else -> h
    }

    fun setFrom12Hour(h12: Int, pm: Boolean) {
        val base = h12 % 12
        hour24 = if (pm) base + 12 else base
    }

    val targetAngleDeg = if (dialMode == ClockDialMode.HOUR) {
        ((hour12Display % 12) * 30f) - 90f
    } else {
        (minute * 6f) - 90f
    }

    val animatedAngleDeg by animateFloatAsState(
        targetValue = targetAngleDeg,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f),
        label = "clockHandAngle",
    )

    val hourTileColor by animateColorAsState(
        targetValue = if (dialMode == ClockDialMode.HOUR) cs.primaryContainer else cs.surfaceContainerHigh,
        animationSpec = tween(180),
        label = "hourTileColor",
    )
    val minuteTileColor by animateColorAsState(
        targetValue = if (dialMode == ClockDialMode.MINUTE) cs.primaryContainer else cs.surfaceContainerHigh,
        animationSpec = tween(180),
        label = "minuteTileColor",
    )
    val hourTileScale by animateFloatAsState(
        targetValue = if (dialMode == ClockDialMode.HOUR) 1.04f else 1f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 500f),
        label = "hourTileScale",
    )
    val minuteTileScale by animateFloatAsState(
        targetValue = if (dialMode == ClockDialMode.MINUTE) 1.04f else 1f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 500f),
        label = "minuteTileScale",
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .widthIn(max = 380.dp),
            shape = RoundedCornerShape(28.dp),
            color = cs.surfaceContainerLow,
            tonalElevation = 6.dp,
        ) {
            Column(
                modifier = Modifier
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            Icons.Rounded.AccessTime,
                            contentDescription = null,
                            tint = cs.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = cs.secondaryContainer.copy(alpha = 0.6f),
                    ) {
                        Text(
                            text = "${hour24.toString().padStart(2, '0').toPersianDigits()}:${minute.toString().padStart(2, '0').toPersianDigits()}",
                            style = MaterialTheme.typography.labelLarge.tabular,
                            color = cs.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }

                // Big interactive HH : MM tiles + AM/PM toggle (LTR digits)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Surface(
                                onClick = {
                                    PulseHaptics.tap(view)
                                    dialMode = ClockDialMode.HOUR
                                },
                                shape = PulseShapes.Control,
                                color = hourTileColor,
                                modifier = Modifier
                                    .width(78.dp)
                                    .height(66.dp)
                                    .graphicsLayer {
                                        scaleX = hourTileScale
                                        scaleY = hourTileScale
                                    },
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = hour12Display.toString().padStart(2, '0').toPersianDigits(),
                                        style = MaterialTheme.typography.displaySmall,
                                        color = if (dialMode == ClockDialMode.HOUR) cs.onPrimaryContainer else cs.onSurface,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                            Text(
                                text = ":",
                                style = MaterialTheme.typography.headlineLarge,
                                color = cs.onSurfaceVariant,
                            )
                            Surface(
                                onClick = {
                                    PulseHaptics.tap(view)
                                    dialMode = ClockDialMode.MINUTE
                                },
                                shape = PulseShapes.Control,
                                color = minuteTileColor,
                                modifier = Modifier
                                    .width(78.dp)
                                    .height(66.dp)
                                    .graphicsLayer {
                                        scaleX = minuteTileScale
                                        scaleY = minuteTileScale
                                    },
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = minute.toString().padStart(2, '0').toPersianDigits(),
                                        style = MaterialTheme.typography.displaySmall,
                                        color = if (dialMode == ClockDialMode.MINUTE) cs.onPrimaryContainer else cs.onSurface,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.width(14.dp))

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(false to "ق.ظ (صبح)", true to "ب.ظ (عصر/شب)").forEach { (pmFlag, label) ->
                            val selected = isPm == pmFlag
                            Surface(
                                onClick = {
                                    PulseHaptics.tap(view)
                                    setFrom12Hour(hour12Display, pmFlag)
                                },
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) cs.primaryContainer else cs.surfaceContainerHigh,
                                border = if (selected) BorderStroke(1.dp, cs.primary.copy(alpha = 0.5f)) else null,
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) cs.onPrimaryContainer else cs.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                )
                            }
                        }
                    }
                }

                // Circular interactive Clock Dial (LTR geometry so 12 is top, 3 right, 6 bottom, 9 left)
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    val dialSize = 236.dp
                    Box(
                        modifier = Modifier.size(dialSize),
                        contentAlignment = Alignment.Center,
                    ) {
                        fun handleDialPointer(pos: Offset, sizePx: Float, autoAdvance: Boolean) {
                            val cx = sizePx / 2f
                            val cy = sizePx / 2f
                            val dx = pos.x - cx
                            val dy = pos.y - cy
                            if (dx == 0f && dy == 0f) return
                            // 0 deg at top (12 o'clock), increasing clockwise
                            var deg = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat() + 90f
                            if (deg < 0f) deg += 360f
                            if (dialMode == ClockDialMode.HOUR) {
                                val step = ((deg / 30f).roundToInt() % 12).let { if (it == 0) 12 else it }
                                setFrom12Hour(step, isPm)
                                if (autoAdvance) {
                                    PulseHaptics.tap(view)
                                    dialMode = ClockDialMode.MINUTE
                                }
                            } else {
                                val minVal = (deg / 6f).roundToInt() % 60
                                minute = minVal
                            }
                        }

                        Surface(
                            shape = CircleShape,
                            color = cs.surfaceContainerHigh,
                            modifier = Modifier.fillMaxSize(),
                        ) {}

                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(dialMode, isPm) {
                                    detectTapGestures { offset ->
                                        handleDialPointer(offset, size.width.toFloat(), autoAdvance = dialMode == ClockDialMode.HOUR)
                                    }
                                }
                                .pointerInput(dialMode, isPm) {
                                    detectDragGestures(
                                        onDrag = { change, _ ->
                                            change.consume()
                                            handleDialPointer(change.position, size.width.toFloat(), autoAdvance = false)
                                        },
                                        onDragEnd = {
                                            if (dialMode == ClockDialMode.HOUR) {
                                                PulseHaptics.tap(view)
                                                dialMode = ClockDialMode.MINUTE
                                            }
                                        },
                                    )
                                },
                        ) {
                            val center = Offset(size.width / 2f, size.height / 2f)
                            val radius = (size.minDimension / 2f) - 26.dp.toPx()

                            // Subtle tick marks for all 60 minutes in MINUTE mode
                            if (dialMode == ClockDialMode.MINUTE) {
                                for (i in 0 until 60) {
                                    val rad = Math.toRadians((i * 6.0) - 90.0)
                                    val isMajor = i % 5 == 0
                                    val outerR = size.minDimension / 2f - 6.dp.toPx()
                                    val innerR = outerR - (if (isMajor) 8.dp.toPx() else 4.dp.toPx())
                                    drawLine(
                                        color = if (isMajor) cs.outline else cs.outlineVariant.copy(alpha = 0.5f),
                                        start = Offset(
                                            center.x + (innerR * cos(rad)).toFloat(),
                                            center.y + (innerR * sin(rad)).toFloat(),
                                        ),
                                        end = Offset(
                                            center.x + (outerR * cos(rad)).toFloat(),
                                            center.y + (outerR * sin(rad)).toFloat(),
                                        ),
                                        strokeWidth = if (isMajor) 2.dp.toPx() else 1.dp.toPx(),
                                    )
                                }
                            }

                            // Sweeping clock hand
                            val handRad = Math.toRadians(animatedAngleDeg.toDouble())
                            val tip = Offset(
                                center.x + (radius * cos(handRad)).toFloat(),
                                center.y + (radius * sin(handRad)).toFloat(),
                            )
                            drawLine(
                                color = cs.primary,
                                start = center,
                                end = tip,
                                strokeWidth = 2.5.dp.toPx(),
                                cap = StrokeCap.Round,
                            )
                            drawCircle(color = cs.primary, radius = 4.5.dp.toPx(), center = center)
                            drawCircle(color = cs.primary, radius = 19.dp.toPx(), center = tip)
                            drawCircle(
                                color = cs.primary.copy(alpha = 0.2f),
                                radius = 25.dp.toPx(),
                                center = tip,
                                style = Stroke(width = 1.5.dp.toPx()),
                            )
                        }

                        // Dial number labels (12 positions)
                        val labelRadiusDp = 92.dp
                        for (idx in 0 until 12) {
                            val angleDeg = idx * 30.0 - 90.0
                            val angleRad = angleDeg * (PI / 180.0)
                            val value = if (dialMode == ClockDialMode.HOUR) {
                                if (idx == 0) 12 else idx
                            } else {
                                idx * 5
                            }
                            val isSelected = if (dialMode == ClockDialMode.HOUR) {
                                value == hour12Display
                            } else {
                                value == minute
                            }
                            val labelText = if (dialMode == ClockDialMode.HOUR) {
                                value.toPersianDigits()
                            } else {
                                value.toString().padStart(2, '0').toPersianDigits()
                            }
                            Box(
                                modifier = Modifier
                                    .graphicsLayer {
                                        val rPx = labelRadiusDp.toPx()
                                        translationX = (rPx * cos(angleRad)).toFloat()
                                        translationY = (rPx * sin(angleRad)).toFloat()
                                    }
                                    .size(34.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = labelText,
                                    style = MaterialTheme.typography.labelLarge.tabular,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) cs.onPrimary else cs.onSurface,
                                )
                            }
                        }
                    }
                }

                // Precision +/- 1 minute stepper + fast preset chips
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        onClick = {
                            PulseHaptics.tap(view)
                            minute = (minute + 59) % 60
                        },
                        shape = CircleShape,
                        color = cs.surfaceContainerHigh,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(Icons.Rounded.Remove, contentDescription = null, modifier = Modifier.size(14.dp))
                            Text("۱ دقیقه", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = if (dialMode == ClockDialMode.HOUR) "ساعت را انتخاب کن" else "دقیقه دقیق (۰ تا ۵۹)",
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onSurfaceVariant,
                    )
                    Spacer(Modifier.width(12.dp))
                    Surface(
                        onClick = {
                            PulseHaptics.tap(view)
                            minute = (minute + 1) % 60
                        },
                        shape = CircleShape,
                        color = cs.surfaceContainerHigh,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(14.dp))
                            Text("۱ دقیقه", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    maxItemsInEachRow = 3,
                ) {
                    listOf(
                        8 to 0,
                        12 to 0,
                        16 to 0,
                        19 to 30,
                        21 to 0,
                    ).forEach { (ph, pm) ->
                        val active = hour24 == ph && minute == pm
                        FilterChip(
                            selected = active,
                            onClick = {
                                PulseHaptics.tap(view)
                                hour24 = ph
                                minute = pm
                            },
                            label = {
                                Text(
                                    "${ph.toString().padStart(2, '0').toPersianDigits()}:${pm.toString().padStart(2, '0').toPersianDigits()}",
                                    style = MaterialTheme.typography.labelSmall.tabular,
                                )
                            },
                        )
                    }
                }

                // Dialog Actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (onClear != null) {
                        TextButton(onClick = {
                            onClear()
                            onDismiss()
                        }) {
                            Text("حذف ساعت", color = cs.error)
                        }
                    } else {
                        Spacer(Modifier.width(1.dp))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = onDismiss) {
                            Text("انصراف")
                        }
                        Button(
                            onClick = {
                                PulseHaptics.tap(view)
                                onConfirm(hour24, minute)
                                onDismiss()
                            },
                            shape = CircleShape,
                        ) {
                            Text("تایید")
                        }
                    }
                }
            }
        }
    }
}

/**
 * Ultra-fast Jalali date picker dialog with 1-tap instant chips (Today, Tomorrow, After Tomorrow,
 * Next Week, Optional Inbox/Clear) + interactive JalaliMonthCalendar where any day tap picks immediately.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PulseDatePickerDialog(
    initialDate: LocalDate?,
    today: LocalDate = LocalDate.now(),
    allowClear: Boolean = false,
    clearLabel: String = "بدون تاریخ (صندوق)",
    title: String = "انتخاب سریع تاریخ",
    onDismiss: () -> Unit,
    onSelectDate: (LocalDate?) -> Unit,
) {
    val view = LocalView.current
    val cs = MaterialTheme.colorScheme
    val selectedOrToday = initialDate ?: today

    // Compute next Saturday for quick Iranian weekend-end planning
    val nextSaturday = remember(today) {
        var c = today.plusDays(1)
        while (c.dayOfWeek != DayOfWeek.SATURDAY) c = c.plusDays(1)
        c
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .widthIn(max = 400.dp),
            shape = RoundedCornerShape(28.dp),
            color = cs.surfaceContainerLow,
            tonalElevation = 6.dp,
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            Icons.Rounded.CalendarMonth,
                            contentDescription = null,
                            tint = cs.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Column {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = initialDate?.let { JalaliCalendar.fromLocalDate(it).formatLongPersian() }
                                    ?: "فعلی: بدون تاریخ",
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant,
                            )
                        }
                    }
                    Surface(
                        onClick = onDismiss,
                        shape = CircleShape,
                        color = cs.surfaceContainerHigh,
                        modifier = Modifier.size(32.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Close, contentDescription = "بستن", modifier = Modifier.size(16.dp))
                        }
                    }
                }

                // 1-tap instant chips row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val quickOptions = buildList {
                        add(today to "امروز")
                        add(today.plusDays(1) to "فردا")
                        add(today.plusDays(2) to "پس‌فردا")
                        add(nextSaturday to "شنبه آینده")
                        add(today.plusDays(7) to "۱ هفته بعد")
                    }
                    quickOptions.forEach { (date, label) ->
                        FilterChip(
                            selected = initialDate == date,
                            onClick = {
                                PulseHaptics.tap(view)
                                onSelectDate(date)
                                onDismiss()
                            },
                            label = { Text(label, maxLines = 1) },
                        )
                    }
                    if (allowClear) {
                        FilterChip(
                            selected = initialDate == null,
                            onClick = {
                                PulseHaptics.tap(view)
                                onSelectDate(null)
                                onDismiss()
                            },
                            label = { Text(clearLabel, maxLines = 1) },
                        )
                    }
                }

                // Full Jalali Calendar Grid (1-tap selects date and closes immediately)
                JalaliMonthCalendar(
                    selectedDateKey = selectedOrToday.toString(),
                    todayDateKey = today.toString(),
                    markersByDate = emptyMap(),
                    showFooterSummary = false,
                    showCardContainer = false,
                    onSelectDate = { iso ->
                        runCatching { LocalDate.parse(iso) }.getOrNull()?.let { picked ->
                            PulseHaptics.tap(view)
                            onSelectDate(picked)
                            onDismiss()
                        }
                    },
                )
            }
        }
    }
}

/**
 * Minimal, sleek duration picker dialog with smooth Slider scrubbing, 1-minute & 5-minute fine
 * steppers (1..360 min), and 1-tap quick preset pills.
 */
@Composable
fun PulseDurationPickerDialog(
    initialMinutes: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit,
    title: String = "مدت زمان تخمینی",
) {
    val view = LocalView.current
    val cs = MaterialTheme.colorScheme
    var minutes by remember { mutableIntStateOf(initialMinutes.coerceIn(1, 360)) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .widthIn(max = 380.dp),
            shape = RoundedCornerShape(28.dp),
            color = cs.surfaceContainerLow,
            tonalElevation = 6.dp,
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            Icons.Rounded.Schedule,
                            contentDescription = null,
                            tint = cs.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Surface(
                        onClick = onDismiss,
                        shape = CircleShape,
                        color = cs.surfaceContainerHigh,
                        modifier = Modifier.size(30.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Close, contentDescription = "بستن", modifier = Modifier.size(16.dp))
                        }
                    }
                }

                // Minimal centered readout with +/- steppers
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = cs.primaryContainer.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            DurationStepChip("-۵") { minutes = (minutes - 5).coerceAtLeast(1) }
                            DurationStepChip("-۱") { minutes = (minutes - 1).coerceAtLeast(1) }
                        }
                        Text(
                            text = minutes.toPersianDuration(),
                            style = MaterialTheme.typography.headlineSmall.tabular,
                            fontWeight = FontWeight.Bold,
                            color = cs.onPrimaryContainer,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            DurationStepChip("+۱") { minutes = (minutes + 1).coerceAtMost(360) }
                            DurationStepChip("+۵") { minutes = (minutes + 5).coerceAtMost(360) }
                        }
                    }
                }

                // Smooth slider (5..240 minutes in 5m increments)
                Column(modifier = Modifier.fillMaxWidth()) {
                    Slider(
                        value = minutes.coerceIn(5, 240).toFloat(),
                        onValueChange = { raw ->
                            val snapped = ((raw / 5f).roundToInt() * 5).coerceIn(5, 240)
                            if (snapped != minutes) {
                                minutes = snapped
                            }
                        },
                        valueRange = 5f..240f,
                    )
                    // Labels sit at their true positions on the linear 5..240 track
                    Box(modifier = Modifier.fillMaxWidth()) {
                        listOf(
                            "۵ د" to 5,
                            "۱ ساعت" to 60,
                            "۲ ساعت" to 120,
                            "۴ ساعت" to 240,
                        ).forEach { (label, mark) ->
                            val bias = (mark - 5) / 235f * 2f - 1f
                            Text(
                                label,
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.onSurfaceVariant,
                                maxLines = 1,
                                modifier = Modifier.align(BiasAlignment(bias, 0f)),
                            )
                        }
                    }
                }

                // Quick 1-tap preset pills
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf(10, 15, 25, 45, 60, 90, 120).forEach { preset ->
                        FilterChip(
                            selected = minutes == preset,
                            onClick = {
                                PulseHaptics.tap(view)
                                minutes = preset
                            },
                            label = { Text(if (preset >= 60 && preset % 60 == 0) preset.toPersianDuration() else preset.toPersianDurationCompact(), maxLines = 1) },
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("انصراف")
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            PulseHaptics.tap(view)
                            onConfirm(minutes)
                            onDismiss()
                        },
                        shape = CircleShape,
                    ) {
                        Text("تایید")
                    }
                }
            }
        }
    }
}

@Composable
private fun DurationStepChip(
    label: String,
    onClick: () -> Unit,
) {
    val view = LocalView.current
    Surface(
        onClick = {
            PulseHaptics.tap(view)
            onClick()
        },
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Text(
            text = label.bidiIsolate(),
            style = MaterialTheme.typography.labelMedium.tabular,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
        )
    }
}
