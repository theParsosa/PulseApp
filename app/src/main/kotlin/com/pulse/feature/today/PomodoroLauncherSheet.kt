package com.pulse.feature.today

import androidx.compose.foundation.layout.heightIn
import com.pulse.ui.designsystem.PulseShapes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pulse.domain.engine.ResolvedStudyOccurrence
import com.pulse.domain.text.bidiIsolate
import com.pulse.domain.text.toPersianDigits
import com.pulse.domain.text.toPersianTaskTitle
import com.pulse.ui.designsystem.PulseHaptics
import com.pulse.ui.designsystem.tabular

data class PomodoroPresetOption(
    val id: String,
    val title: String,
    val workMinutes: Int,
    val shortBreakMinutes: Int,
    val longBreakMinutes: Int,
    val rounds: Int = 4,
    val badge: String,
)

private val POMODORO_PRESETS = listOf(
    PomodoroPresetOption(
        id = "classic",
        title = "کلاسیک",
        workMinutes = 25,
        shortBreakMinutes = 5,
        longBreakMinutes = 15,
        rounds = 4,
        badge = "\u2066\u200E۲۵ / ۵ / ۱۵\u2069",
    ),
    PomodoroPresetOption(
        id = "deep",
        title = "عمیق",
        workMinutes = 50,
        shortBreakMinutes = 10,
        longBreakMinutes = 20,
        rounds = 4,
        badge = "\u2066\u200E۵۰ / ۱۰ / ۲۰\u2069",
    ),
    PomodoroPresetOption(
        id = "sprint",
        title = "شروع سریع",
        workMinutes = 15,
        shortBreakMinutes = 3,
        longBreakMinutes = 10,
        rounds = 4,
        badge = "\u2066\u200E۱۵ / ۳ / ۱۰\u2069",
    ),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PomodoroLauncherSheet(
    pendingOccurrences: List<ResolvedStudyOccurrence>,
    initialOccurrence: ResolvedStudyOccurrence? = null,
    onStartPomodoro: (
        occurrence: ResolvedStudyOccurrence?,
        workMinutes: Int,
        shortBreakMinutes: Int,
        longBreakMinutes: Int,
        totalRounds: Int,
    ) -> Unit,
    onDismiss: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val view = LocalView.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var selectedPresetIndex by remember { mutableIntStateOf(0) }
    var customExpanded by remember { mutableStateOf(false) }
    var workMinutes by remember { mutableIntStateOf(POMODORO_PRESETS[0].workMinutes) }
    var shortBreakMinutes by remember { mutableIntStateOf(POMODORO_PRESETS[0].shortBreakMinutes) }
    var longBreakMinutes by remember { mutableIntStateOf(POMODORO_PRESETS[0].longBreakMinutes) }
    var roundsCount by remember { mutableIntStateOf(POMODORO_PRESETS[0].rounds) }
    var selectedItemId by remember(initialOccurrence) { mutableStateOf(initialOccurrence?.item?.id) }

    val selectedOccurrence = remember(selectedItemId, pendingOccurrences, initialOccurrence) {
        pendingOccurrences.firstOrNull { it.item.id == selectedItemId }
            ?: initialOccurrence?.takeIf { it.item.id == selectedItemId }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = cs.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Timer,
                    contentDescription = null,
                    tint = cs.primary,
                    modifier = Modifier.size(28.dp),
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "تایمر پومودورو",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = cs.onSurface,
                    )
                    Text(
                        text = "چرخه ${roundsCount.toPersianDigits()} مرحله‌ای تمرکز همراه با استراحت کوتاه و بلند",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                    )
                }
            }

            // Preset Segmented Cards + Compact Custom Toggle
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "ریتم تمرکز",
                        style = MaterialTheme.typography.labelLarge,
                        color = cs.onSurfaceVariant,
                    )
                    TextButton(
                        onClick = {
                            PulseHaptics.tap(view)
                            customExpanded = !customExpanded
                            if (customExpanded) selectedPresetIndex = -1
                        },
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.size(4.dp))
                        Text(
                            text = if (customExpanded) "بستن سفارشی" else "تنظیم دلخواه",
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
                Surface(
                    shape = PulseShapes.Card,
                    color = cs.surfaceContainerLow,
                    border = BorderStroke(1.dp, cs.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Max)
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        POMODORO_PRESETS.forEachIndexed { index, item ->
                            val selected = !customExpanded && index == selectedPresetIndex
                            val cardBg by animateColorAsState(
                                targetValue = if (selected) cs.primaryContainer else Color.Transparent,
                                animationSpec = tween(200),
                                label = "pomoPresetBg_$index",
                            )
                            Surface(
                                onClick = {
                                    PulseHaptics.tap(view)
                                    customExpanded = false
                                    selectedPresetIndex = index
                                    workMinutes = item.workMinutes
                                    shortBreakMinutes = item.shortBreakMinutes
                                    longBreakMinutes = item.longBreakMinutes
                                    roundsCount = item.rounds
                                },
                                shape = PulseShapes.Control,
                                color = cardBg,
                                border = if (selected) BorderStroke(1.dp, cs.primary.copy(alpha = 0.5f)) else null,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        ),
                                        color = if (selected) cs.onPrimaryContainer else cs.onSurface,
                                        maxLines = 1,
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = item.badge,
                                        style = MaterialTheme.typography.labelMedium.tabular,
                                        color = if (selected) cs.primary else cs.onSurfaceVariant,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }

                AnimatedVisibility(visible = customExpanded) {
                    Surface(
                        shape = PulseShapes.Control,
                        color = cs.surfaceContainerLow,
                        border = BorderStroke(1.dp, cs.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                CompactStepperTile(
                                    label = "تمرکز",
                                    valueText = "${workMinutes.toPersianDigits()}د",
                                    onDecrement = { workMinutes = (workMinutes - 5).coerceAtLeast(10) },
                                    onIncrement = { workMinutes = (workMinutes + 5).coerceAtMost(90) },
                                    modifier = Modifier.weight(1f),
                                )
                                CompactStepperTile(
                                    label = "استراحت کوتاه",
                                    valueText = "${shortBreakMinutes.toPersianDigits()}د",
                                    onDecrement = { shortBreakMinutes = (shortBreakMinutes - 1).coerceAtLeast(2) },
                                    onIncrement = { shortBreakMinutes = (shortBreakMinutes + 1).coerceAtMost(20) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                CompactStepperTile(
                                    label = "استراحت بلند",
                                    valueText = "${longBreakMinutes.toPersianDigits()}د",
                                    onDecrement = { longBreakMinutes = (longBreakMinutes - 5).coerceAtLeast(10) },
                                    onIncrement = { longBreakMinutes = (longBreakMinutes + 5).coerceAtMost(40) },
                                    modifier = Modifier.weight(1f),
                                )
                                CompactStepperTile(
                                    label = "تعداد دور",
                                    valueText = "${roundsCount.toPersianDigits()} دور",
                                    onDecrement = { roundsCount = (roundsCount - 1).coerceAtLeast(2) },
                                    onIncrement = { roundsCount = (roundsCount + 1).coerceAtMost(6) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }

            // Optional Task Linker
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "اتصال به وظیفه (اختیاری)",
                    style = MaterialTheme.typography.labelLarge,
                    color = cs.onSurfaceVariant,
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(end = 4.dp),
                ) {
                    item(key = "free_study") {
                        FilterChip(
                            selected = selectedItemId == null,
                            onClick = {
                                PulseHaptics.tap(view)
                                selectedItemId = null
                            },
                            label = { Text("مطالعه آزاد پومودورو") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = cs.secondaryContainer,
                                selectedLabelColor = cs.onSecondaryContainer,
                            ),
                        )
                    }
                    items(pendingOccurrences, key = { it.item.id }) { occ ->
                        FilterChip(
                            selected = selectedItemId == occ.item.id,
                            onClick = {
                                PulseHaptics.tap(view)
                                selectedItemId = occ.item.id
                            },
                            label = {
                                Text(
                                    text = occ.item.title.bidiIsolate(),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = cs.secondaryContainer,
                                selectedLabelColor = cs.onSecondaryContainer,
                            ),
                        )
                    }
                }
            }

            // 4-Round Visual Cycle Summary
            Surface(
                shape = PulseShapes.Control,
                color = cs.surfaceContainerLow,
                border = BorderStroke(1.dp, cs.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "ساختار ${roundsCount.toPersianDigits()} دور متوالی",
                            style = MaterialTheme.typography.labelLarge,
                            color = cs.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        val totalWork = workMinutes * roundsCount
                        Text(
                            text = "${totalWork.toPersianDigits()} دقیقه مطالعه خالص",
                            style = MaterialTheme.typography.labelMedium.tabular,
                            color = cs.primary,
                            maxLines = 1,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        repeat(roundsCount) { idx ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = cs.primary,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(8.dp),
                            ) {}
                            val breakIsLong = idx == roundsCount - 1
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = cs.secondaryContainer,
                                modifier = Modifier
                                    .weight(if (breakIsLong) 0.7f else 0.38f)
                                    .height(8.dp),
                            ) {}
                        }
                    }
                    Text(
                        text = "${workMinutes.toPersianDigits()} دقیقه تمرکز ← ${shortBreakMinutes.toPersianDigits()} دقیقه استراحت کوتاه ← بعد از دور آخر ${longBreakMinutes.toPersianDigits()} دقیقه استراحت بلند",
                        style = MaterialTheme.typography.bodySmall.tabular,
                        color = cs.onSurfaceVariant,
                    )
                }
            }

            Button(
                onClick = {
                    PulseHaptics.floorCelebration(view)
                    onStartPomodoro(
                        selectedOccurrence,
                        workMinutes,
                        shortBreakMinutes,
                        longBreakMinutes,
                        roundsCount,
                    )
                    onDismiss()
                },
                shape = PulseShapes.Control,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.size(8.dp))
                Text(
                    text = if (selectedOccurrence == null) "شروع پومودورو آزاد" else "شروع پومودورو روی این وظیفه",
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }
    }
}

@Composable
private fun CompactStepperTile(
    label: String,
    valueText: String,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val view = LocalView.current
    Surface(
        shape = PulseShapes.Chip,
        color = cs.surfaceContainer,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = cs.onSurfaceVariant,
                maxLines = 1,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilledTonalIconButton(
                    onClick = {
                        PulseHaptics.tap(view)
                        onDecrement()
                    },
                    shape = CircleShape,
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = cs.surfaceContainerHigh,
                    ),
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(Icons.Rounded.Remove, contentDescription = "کاهش", modifier = Modifier.size(18.dp))
                }
                Text(
                    text = valueText,
                    style = MaterialTheme.typography.labelLarge.tabular.copy(fontWeight = FontWeight.Bold),
                    color = cs.onSurface,
                )
                FilledTonalIconButton(
                    onClick = {
                        PulseHaptics.tap(view)
                        onIncrement()
                    },
                    shape = CircleShape,
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = cs.surfaceContainerHigh,
                    ),
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "افزایش", modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}
