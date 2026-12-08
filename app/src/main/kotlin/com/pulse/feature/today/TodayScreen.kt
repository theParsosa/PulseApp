package com.pulse.feature.today

import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.rememberLauncherForActivityResult
import android.os.Build
import android.content.pm.PackageManager
import android.Manifest
import com.pulse.ui.designsystem.swipeRowActionsSemantics
import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.background
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pulse.domain.model.StudyTask
import com.pulse.domain.model.StudyTier
import com.pulse.domain.text.bidiIsolate
import com.pulse.domain.text.toPersianDigits
import com.pulse.ui.designsystem.MorphBlob
import com.pulse.ui.designsystem.PulseHaptics
import com.pulse.ui.designsystem.RollingCounter
import com.pulse.ui.designsystem.SwipeRow
import com.pulse.ui.designsystem.reveal
import com.pulse.ui.designsystem.springClick
import java.time.LocalDate

@Composable
fun TodayRoute(
    viewModel: TodayViewModel,
    sharedScope: SharedTransitionScope,
    animatedScope: AnimatedContentScope?,
    onOpenTimer: (Int) -> Unit,
    onOpenSettings: () -> Unit,
    onShowMessage: (String) -> Unit,
    onShowUndo: (String, () -> Unit) -> Unit = { text, _ -> onShowMessage(text) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val view = LocalView.current
    val context = LocalContext.current

    // G8: ask for POST_NOTIFICATIONS (Android 13+) before the first focus timer, at most once
    // per screen lifetime. The timer starts either way; denial only loses lockscreen controls.
    val pendingFocus = remember { arrayOfNulls<TodayIntent>(1) }
    val askedNotif = remember { BooleanArray(1) }
    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        pendingFocus[0]?.let { viewModel.onIntent(it) }
        pendingFocus[0] = null
        if (!granted) onShowMessage("بدون اجازه اعلان، کنترل تایمر روی صفحه قفل نمایش داده نمی‌شود")
    }
    val dispatch: (TodayIntent) -> Unit = remember(viewModel, notifPermission) {
        { intent ->
            val needsPermission = intent is TodayIntent.StartFocus &&
                !askedNotif[0] &&
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED
            if (needsPermission) {
                askedNotif[0] = true
                pendingFocus[0] = intent
                notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                viewModel.onIntent(intent)
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.effects.collect { effect ->
            when (effect) {
                TodayEffect.PlayFloorCelebrationHaptic -> PulseHaptics.floorCelebration(view)
                is TodayEffect.OpenTimer -> onOpenTimer(effect.taskId)
                is TodayEffect.ShowMessage -> onShowMessage(effect.text)
                is TodayEffect.ShowUndo -> onShowUndo(effect.text) { viewModel.onIntent(effect.undo) }
                is TodayEffect.ShowError -> onShowMessage(effect.error.userMessageFa)
            }
        }
    }

    TodayScreen(
        state = state,
        sharedScope = sharedScope,
        animatedScope = animatedScope,
        onIntent = dispatch,
        onOpenSettings = onOpenSettings,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodayScreen(
    state: TodayUiState,
    sharedScope: SharedTransitionScope,
    animatedScope: AnimatedContentScope?,
    onIntent: (TodayIntent) -> Unit,
    onOpenSettings: () -> Unit,
) {
    var sheetTask by remember { mutableStateOf<StudyTask?>(null) }

    val pendingTasks = remember(state.tasks, state.progressMap) {
        state.tasks.filter { state.progressMap[it.id]?.completed != true }
    }
    val completedTasks = remember(state.tasks, state.progressMap) {
        state.tasks.filter { state.progressMap[it.id]?.completed == true }
    }

    val glowColor = if (state.isFloorComplete) {
        MaterialTheme.colorScheme.secondaryContainer
    } else {
        MaterialTheme.colorScheme.primaryContainer
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Ambient pastel top glow (Orion-Store style)
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(280.dp),
        ) {
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(glowColor.copy(alpha = 0.55f), glowColor.copy(alpha = 0f)),
                    center = Offset(size.width * 0.25f, 0f),
                    radius = size.width * 0.9f,
                )
            )
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "hero") {
                TodayHeroCard(
                    state = state,
                    onIntent = onIntent,
                    onOpenSettings = onOpenSettings,
                )
            }

            if (state.backlogTasks.isNotEmpty()) {
                item(key = "backlog") {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.72f),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "${state.backlogTasks.size.toPersianDigits()} تسک باقی‌مانده از روزهای قبل",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = { onIntent(TodayIntent.PullBacklogToToday) }) {
                                Text("انتقال به امروز")
                            }
                        }
                    }
                }
            }

            state.upNextTask?.let { nextTask ->
                item(key = "up-next") {
                    UpNextCard(
                        task = nextTask,
                        onStartFocus = { onIntent(TodayIntent.StartFocus(nextTask)) },
                    )
                }
            }

            if (pendingTasks.isEmpty() && !state.isLoading) {
                item(key = "empty-day") {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text("همه تسک‌های این روز انجام شده یا خالی است!", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "می‌توانی با دکمه‌های بالا روز بعد را ببینی یا با کشش اختیاری جلو بیفتی.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            itemsIndexed(
                items = pendingTasks,
                key = { _, task -> task.id },
            ) { index, task ->
                SwipeRow(
                    modifier = Modifier
                        .animateItem()
                        .reveal(index),
                    onSwipeRight = { onIntent(TodayIntent.ToggleTask(task.id, true)) },
                    onSwipeLeft = { sheetTask = task },
                    rightActionLabel = "تکمیل تسک",
                    leftActionLabel = "جزئیات و انتقال",
                ) {
                    TaskRowCard(
                        task = task,
                        completed = false,
                        onOpenDetails = { sheetTask = task },
                        onToggleDone = { onIntent(TodayIntent.ToggleTask(task.id, true)) },
                        onStartFocus = { onIntent(TodayIntent.StartFocus(task)) },
                    )
                }
            }

            if (completedTasks.isNotEmpty()) {
                item(key = "completed-header") {
                    Surface(
                        onClick = { onIntent(TodayIntent.ToggleShowCompleted) },
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "تکمیل‌شده‌ها (${completedTasks.size.toPersianDigits()})",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Icon(
                                imageVector = if (state.showCompleted) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = null,
                            )
                        }
                    }
                }

                if (state.showCompleted) {
                    itemsIndexed(
                        items = completedTasks,
                        key = { _, task -> "done-${task.id}" },
                    ) { _, task ->
                        TaskRowCard(
                            task = task,
                            completed = true,
                            onOpenDetails = { sheetTask = task },
                            onToggleDone = { onIntent(TodayIntent.ToggleTask(task.id, false)) },
                            onStartFocus = null,
                            modifier = Modifier.animateItem(),
                        )
                    }
                }
            }
        }
    }

    sheetTask?.let { task ->
        ModalBottomSheet(onDismissRequest = { sheetTask = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(task.title.bidiIsolate(), style = MaterialTheme.typography.titleLarge)
                Text(
                    "${task.subject.bidiIsolate()} · ${task.minutes.toPersianDigits()} دقیقه",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                task.sourceNote?.takeIf { it.isNotBlank() }?.let { note ->
                    Text(note.bidiIsolate(), style = MaterialTheme.typography.bodyMedium)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            onIntent(TodayIntent.StartFocus(task, 25))
                            sheetTask = null
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.Timer, contentDescription = null)
                        Text(" ۲۵د پومودورو")
                    }
                    OutlinedButton(
                        onClick = {
                            onIntent(
                                TodayIntent.MoveTaskToDate(
                                    task,
                                    state.selectedDate.plusDays(1).toString(),
                                )
                            )
                            sheetTask = null
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("انتقال به فردا")
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun TodayHeroCard(
    state: TodayUiState,
    onIntent: (TodayIntent) -> Unit,
    onOpenSettings: () -> Unit,
) {
    val bgColor by animateColorAsState(
        targetValue = when {
            state.examBanner != null -> MaterialTheme.colorScheme.tertiaryContainer
            state.isFloorComplete -> MaterialTheme.colorScheme.secondaryContainer
            else -> MaterialTheme.colorScheme.primaryContainer
        },
        animationSpec = MaterialTheme.motionScheme.slowEffectsSpec(),
        label = "heroBg",
    )

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(MaterialTheme.motionScheme.defaultSpatialSpec()),
        shape = RoundedCornerShape(30.dp),
        colors = CardDefaults.cardColors(containerColor = bgColor),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(onClick = { onIntent(TodayIntent.ShiftDay(-1)) }) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "روز قبل")
                    }
                    Column(
                        modifier = Modifier.springClick { onIntent(TodayIntent.JumpToToday) }
                    ) {
                        Text(state.jalaliHeader, style = MaterialTheme.typography.titleLarge)
                        val isToday = state.selectedDate == LocalDate.now()
                        val sub = buildString {
                            if (isToday) append("امروز · ")
                            state.dayNumber?.let { append("روز ${it.toPersianDigits()}") }
                            if (state.phaseTitle.isNotBlank()) append(" · ${state.phaseTitle.bidiIsolate()}")
                        }
                        if (sub.isNotBlank()) {
                            Text(sub, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    IconButton(onClick = { onIntent(TodayIntent.ShiftDay(1)) }) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "روز بعد")
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { onIntent(TodayIntent.SyncNow) }) {
                        Icon(Icons.Rounded.Sync, contentDescription = "همگام‌سازی")
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Rounded.Settings, contentDescription = "تنظیمات")
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    RollingCounter(
                        text = "${state.completedMinutes.toPersianDigits()} از ${state.totalMinutes.toPersianDigits()} دقیقه",
                        style = MaterialTheme.typography.headlineSmall,
                    )
                    state.nextExamCountdown?.let { cd ->
                        Text(
                            text = cd.bidiIsolate(),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                        )
                    }
                }

                MorphBlob(
                    from = MaterialShapes.Gem,
                    to = if (state.isFloorComplete) MaterialShapes.Clover4Leaf else MaterialShapes.Sunny,
                    active = state.isFloorComplete,
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                    modifier = Modifier.size(50.dp),
                ) {
                    if (state.timer.isRunning) {
                        CircularWavyProgressIndicator(modifier = Modifier.size(28.dp))
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            LinearWavyProgressIndicator(
                progress = { state.progressFraction },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "کف: ${state.completedFloorMinutes.toPersianDigits()}/${state.totalFloorMinutes.toPersianDigits()} دقیقه",
                    style = MaterialTheme.typography.labelLarge,
                )
                FilterChip(
                    selected = state.floorShieldOnly,
                    onClick = { onIntent(TodayIntent.ToggleFloorShield) },
                    label = { Text(if (state.floorShieldOnly) "سپر کف فعال" else "حالت بدون عذاب وجدان") },
                    leadingIcon = { Icon(Icons.Rounded.Shield, contentDescription = null, modifier = Modifier.size(16.dp)) },
                )
            }
        }
    }
}

@Composable
private fun UpNextCard(
    task: StudyTask,
    onStartFocus: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .springClick(onClick = onStartFocus),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "قدم بعدی پیشنهادی",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(task.title.bidiIsolate(), style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "${task.subject.bidiIsolate()} · ${task.minutes.toPersianDigits()} دقیقه",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Button(onClick = onStartFocus) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                Text(" شروع")
            }
        }
    }
}

@Composable
private fun TaskRowCard(
    task: StudyTask,
    completed: Boolean,
    onOpenDetails: () -> Unit,
    onToggleDone: () -> Unit,
    onStartFocus: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val tierLabel = when (task.tier) {
        StudyTier.FLOOR -> "کف ضروری"
        StudyTier.TARGET -> "هدف"
        StudyTier.STRETCH -> "کششی"
    }
    val tierColor = when (task.tier) {
        StudyTier.FLOOR -> MaterialTheme.colorScheme.primary
        StudyTier.TARGET -> MaterialTheme.colorScheme.tertiary
        StudyTier.STRETCH -> MaterialTheme.colorScheme.outlineVariant
    }
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .springClick(onClickLabel = "نمایش جزئیات", onClick = onOpenDetails)
            .swipeRowActionsSemantics(),
        shape = RoundedCornerShape(20.dp),
        color = if (completed) {
            MaterialTheme.colorScheme.surfaceContainerLow
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        tonalElevation = if (completed) 0.dp else 2.dp,
    ) {
        Row(
            modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            // Tier stripe: floor = primary, target = tertiary, stretch = muted
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(36.dp)
                    .background(
                        color = if (completed) tierColor.copy(alpha = 0.38f) else tierColor,
                        shape = RoundedCornerShape(2.dp),
                    ),
            )
            IconButton(onClick = onToggleDone) {
                Icon(
                    imageVector = if (completed) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                    contentDescription = if (completed) {
                        "بازگرداندن به انجام‌نشده"
                    } else {
                        "علامت‌زدن به‌عنوان انجام‌شده"
                    },
                    tint = if (completed) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = task.title.bidiIsolate(),
                    style = MaterialTheme.typography.titleMedium.copy(
                        textDecoration = if (completed) TextDecoration.LineThrough else TextDecoration.None,
                    ),
                )
                Text(
                    text = "${task.subject.bidiIsolate()} · ${task.minutes.toPersianDigits()} دقیقه · $tierLabel",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (onStartFocus != null) {
                IconButton(onClick = onStartFocus) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "شروع تمرکز",
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}
