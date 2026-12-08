package com.pulse.feature.today

import androidx.compose.material3.ButtonDefaults
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.animation.ExperimentalSharedTransitionApi
import kotlinx.coroutines.delay
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.runtime.produceState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material.icons.rounded.SyncProblem
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudDone
import com.pulse.data.sync.SyncStatus
import com.pulse.data.sync.SyncPhase
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material3.AssistChip
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.rememberLauncherForActivityResult
import android.os.Build
import android.content.pm.PackageManager
import android.Manifest
import com.pulse.ui.designsystem.swipeRowActionsSemantics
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
import androidx.compose.material.icons.rounded.Tune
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
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.semantics.stateDescription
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
import com.pulse.domain.text.toPersianDuration
import com.pulse.domain.text.toPersianDurationCompact
import com.pulse.domain.text.toPersianPhaseTitle
import com.pulse.domain.text.toPersianSubject
import com.pulse.domain.text.toPersianTaskTitle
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
    openTimerTaskId: Int?,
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
        openTimerTaskId = openTimerTaskId,
        onIntent = dispatch,
        onOpenSettings = onOpenSettings,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodayScreen(
    state: TodayUiState,
    sharedScope: SharedTransitionScope,
    openTimerTaskId: Int?,
    onIntent: (TodayIntent) -> Unit,
    onOpenSettings: () -> Unit,
) {
    var sheetTask by remember { mutableStateOf<StudyTask?>(null) }
    var showBacklogSheet by remember { mutableStateOf(false) }
    // G10: which play button launched the timer, so only that one morphs into the ring.
    var focusOrigin by rememberSaveable { mutableStateOf(FOCUS_FROM_ROW) }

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
        // Ambient pastel top glow (cached across frames)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(280.dp)
                .drawWithCache {
                    val brush = Brush.radialGradient(
                        colors = listOf(glowColor.copy(alpha = 0.55f), glowColor.copy(alpha = 0f)),
                        center = Offset(size.width * 0.25f, 0f),
                        radius = size.width * 0.9f,
                    )
                    onDrawBehind { drawRect(brush = brush) }
                },
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "header") {
                TodayHeaderRow(state = state, onIntent = onIntent, onOpenSettings = onOpenSettings)
            }
            if (state.weekStrip.isNotEmpty()) {
                item(key = "week") {
                    WeekStrip(days = state.weekStrip, onIntent = onIntent)
                }
            }
            item(key = "hero") {
                TodayHeroCard(state = state, onIntent = onIntent)
            }

            if (state.backlogTasks.isNotEmpty()) {
                item(key = "backlog") {
                    val backlogMins = remember(state.backlogTasks) { state.backlogTasks.sumOf { it.minutes } }
                    Surface(
                        onClick = { showBacklogSheet = true },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.72f),
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "${state.backlogTasks.size.toPersianDigits()} تسک باقی‌مانده از روزهای قبل (${backlogMins.toPersianDuration()})",
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(onClick = { showBacklogSheet = true }) {
                                Icon(
                                    imageVector = Icons.Rounded.Tune,
                                    contentDescription = "مدیریت هوشمند تسک‌های جامانده",
                                )
                            }
                        }
                    }
                }
            }

            state.upNextTask?.let { nextTask ->
                item(key = "up-next") {
                    UpNextCard(
                        task = nextTask,
                        onStartFocus = {
                            focusOrigin = FOCUS_FROM_UPNEXT
                            onIntent(TodayIntent.StartFocus(nextTask))
                        },
                        playModifier = sharedScope.focusSource(
                            taskId = nextTask.id,
                            active = focusOrigin == FOCUS_FROM_UPNEXT,
                            openTimerTaskId = openTimerTaskId,
                            slot = "upnext",
                        ),
                    )
                }
            }

            if (pendingTasks.isEmpty() && !state.isLoading) {
                item(key = "empty-day") {
                    val allDone = state.hasTasksForDay
                    val (title, body) = when {
                        allDone && state.floorShieldOnly ->
                            "کف این روز کامل شد" to
                                "سپر کف را خاموش کن تا بقیه‌ی تسک‌ها را ببینی."
                        allDone ->
                            "آفرین! همه‌ی تسک‌های این روز انجام شد" to
                                "می‌توانی استراحت کنی یا از نوار هفته تسک‌های روز بعد را ببینی."
                        else ->
                            "برای این روز تسکی برنامه‌ریزی نشده" to
                                "روز استراحت است. از نوار هفته روز دیگری را انتخاب کن."
                    }
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (allDone) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainer
                            },
                        ),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp)
                                .semantics(mergeDescendants = true) {},
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            if (allDone) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(36.dp),
                                )
                                Spacer(Modifier.height(8.dp))
                            }
                            Text(title, style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                body,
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
                        onStartFocus = {
                            focusOrigin = FOCUS_FROM_ROW
                            onIntent(TodayIntent.StartFocus(task))
                        },
                        playModifier = sharedScope.focusSource(
                            taskId = task.id,
                            active = focusOrigin == FOCUS_FROM_ROW,
                            openTimerTaskId = openTimerTaskId,
                            slot = "row",
                        ),
                    )
                }
            }

            if (completedTasks.isNotEmpty()) {
                item(key = "completed-header") {
                    Surface(
                        onClick = { onIntent(TodayIntent.ToggleShowCompleted) },
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics {
                                role = Role.Button
                                stateDescription = if (state.showCompleted) "باز" else "بسته"
                            },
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

    if (showBacklogSheet && state.backlogRecommendations.isNotEmpty()) {
        BacklogRecoverySheet(
            recommendations = state.backlogRecommendations,
            candidateDays = state.backlogCandidateDays,
            today = state.today,
            onDismiss = { showBacklogSheet = false },
            onApply = { decisions ->
                showBacklogSheet = false
                if (decisions.isNotEmpty()) {
                    onIntent(TodayIntent.ApplyBacklogDecisions(decisions))
                }
            },
        )
    }

    sheetTask?.let { task ->
        ModalBottomSheet(onDismissRequest = { sheetTask = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(task.title.toPersianTaskTitle().bidiIsolate(), style = MaterialTheme.typography.titleLarge)
                Text(
                    "${task.subject.toPersianSubject().bidiIsolate()} · ${task.minutes.toPersianDuration()}",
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
                        Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                        Text("۲۵د پومودورو")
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
                Column(modifier = Modifier.weight(1f)) {
                    RollingCounter(
                        text = "${state.completedMinutes.toPersianDuration()} از ${state.totalMinutes.toPersianDuration()}",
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
                        CircularWavyProgressIndicator(
                            modifier = Modifier
                                .size(28.dp)
                                .semantics { contentDescription = "تایمر در حال اجرا" },
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = if (state.isFloorComplete) "کف روزانه کامل شد" else null,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            LinearWavyProgressIndicator(
                progress = { state.progressFraction },
                modifier = Modifier.fillMaxWidth(),
                waveSpeed = if (state.timer.isRunning) 10.dp else 0.dp,
            )
            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "کف: ${state.completedFloorMinutes.toPersianDurationCompact()} / ${state.totalFloorMinutes.toPersianDurationCompact()}",
                    style = MaterialTheme.typography.labelLarge,
                )
                FilterChip(
                    selected = state.floorShieldOnly,
                    onClick = { onIntent(TodayIntent.ToggleFloorShield) },
                    label = { Text("سپر کف") },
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
    playModifier: Modifier = Modifier,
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
                Text(task.title.toPersianTaskTitle().bidiIsolate(), style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "${task.subject.toPersianSubject().bidiIsolate()} · ${task.minutes.toPersianDuration()}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Button(onClick = onStartFocus, modifier = playModifier) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                Text("شروع")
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
    playModifier: Modifier = Modifier,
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
                    text = task.title.toPersianTaskTitle().bidiIsolate(),
                    style = MaterialTheme.typography.titleMedium.copy(
                        textDecoration = if (completed) TextDecoration.LineThrough else TextDecoration.None,
                    ),
                )
                Text(
                    text = "${task.subject.toPersianSubject().bidiIsolate()} · ${task.minutes.toPersianDuration()} · $tierLabel",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (onStartFocus != null) {
                IconButton(onClick = onStartFocus, modifier = playModifier) {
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

/** G2: date + phase on the start side, «امروز» return chip when away, sync and settings at the end. */
@Composable
private fun TodayHeaderRow(
    state: TodayUiState,
    onIntent: (TodayIntent) -> Unit,
    onOpenSettings: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .semantics(mergeDescendants = true) { heading() },
        ) {
            Text(
                text = state.jalaliHeader,
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val sub = buildString {
                state.dayNumber?.let { append("روز ${it.toPersianDigits()}") }
                if (state.phaseTitle.isNotBlank()) {
                    if (isNotEmpty()) append(" · ")
                    append(state.phaseTitle.toPersianPhaseTitle().toPersianDigits().bidiIsolate())
                }
            }
            if (sub.isNotBlank()) {
                Text(
                    text = sub,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (!state.isToday) {
            AssistChip(
                onClick = { onIntent(TodayIntent.JumpToToday) },
                label = { Text("امروز") },
            )
        }
        SyncStatusChip(
            status = state.sync,
            onSync = { onIntent(TodayIntent.SyncNow) },
            onOpenSettings = onOpenSettings,
        )
        IconButton(onClick = onOpenSettings) {
            Icon(Icons.Rounded.Settings, contentDescription = "تنظیمات")
        }
    }
}

/** G3: Saturday-first week strip with per-day completion dots; arrows page by week. */
@Composable
private fun WeekStrip(
    days: List<WeekDayChip>,
    onIntent: (TodayIntent) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Auto-mirrored "back" arrow: points to the start edge in both LTR and RTL.
        IconButton(onClick = { onIntent(TodayIntent.ShiftDay(-7)) }) {
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "هفته قبل")
        }
        days.forEach { d ->
            WeekDayCell(
                chip = d,
                onSelect = { onIntent(TodayIntent.SelectDate(d.date)) },
                modifier = Modifier.weight(1f),
            )
        }
        IconButton(onClick = { onIntent(TodayIntent.ShiftDay(7)) }) {
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "هفته بعد")
        }
    }
}

@Composable
private fun WeekDayCell(
    chip: WeekDayChip,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(14.dp)
    val fg = if (chip.isSelected) scheme.onPrimary else scheme.onSurface
    val accent = if (chip.isSelected) scheme.onPrimary else scheme.primary
    val dot = when {
        !chip.hasTasks -> Color.Transparent
        chip.completion >= 1f -> accent
        chip.completion > 0f -> accent.copy(alpha = 0.45f)
        else -> (if (chip.isSelected) scheme.onPrimary else scheme.outline).copy(alpha = 0.4f)
    }
    val status = when {
        !chip.hasTasks -> "بدون تسک"
        chip.completion >= 1f -> "کامل"
        chip.completion > 0f -> "${(chip.completion * 100).toInt().toPersianDigits()}٪ انجام‌شده"
        else -> "شروع‌نشده"
    }
    val desc = buildString {
        append(chip.dayOfMonth)
        append("، ")
        append(status)
        if (chip.isToday) append("، امروز")
    }
    Column(
        modifier = modifier
            .padding(horizontal = 2.dp)
            .clip(shape)
            .background(if (chip.isSelected) scheme.primary else Color.Transparent)
            .then(
                if (chip.isToday && !chip.isSelected) Modifier.border(1.5.dp, scheme.primary, shape) else Modifier
            )
            .clickable(role = Role.Tab, onClickLabel = "نمایش این روز", onClick = onSelect)
            .clearAndSetSemantics {
                contentDescription = desc
                selected = chip.isSelected
                role = Role.Tab
                onClick(label = "نمایش این روز") { onSelect(); true }
            }
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(chip.weekdayLabel, style = MaterialTheme.typography.labelSmall, color = fg.copy(alpha = 0.75f))
        Text(chip.dayOfMonth, style = MaterialTheme.typography.titleSmall, color = fg)
        Spacer(Modifier.height(3.dp))
        Box(
            Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(dot)
        )
    }
}

/** G6: idle / syncing / synced Xm ago / error, tappable to retry (or to log in). */
@Composable
private fun SyncStatusChip(
    status: SyncStatus,
    onSync: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val now by produceState(System.currentTimeMillis(), status.lastSyncAt) {
        while (true) {
            value = System.currentTimeMillis()
            delay(30_000L)
        }
    }
    val phase = status.phase
    val ago = if (status.lastSyncAt > 0L) relativeSyncLabel(status.lastSyncAt, now) else null
    val (label, desc) = when {
        !status.isLoggedIn ->
            "آفلاین" to "به سرور متصل نیست؛ برای ورود به تنظیمات برو"
        phase is SyncPhase.Syncing ->
            "همگام‌سازی…" to "در حال همگام‌سازی"
        phase is SyncPhase.Failed ->
            "خطا" to "همگام‌سازی ناموفق بود؛ برای تلاش دوباره بزن"
        ago != null ->
            ago to "آخرین همگام‌سازی: $ago؛ برای همگام‌سازی دوباره بزن"
        else ->
            "همگام‌سازی" to "هنوز همگام‌سازی نشده؛ برای همگام‌سازی بزن"
    }
    val iconMod = Modifier.size(AssistChipDefaults.IconSize)
    AssistChip(
        onClick = if (status.isLoggedIn) onSync else onOpenSettings,
        enabled = phase !is SyncPhase.Syncing,
        label = { Text(label, maxLines = 1, modifier = Modifier.clearAndSetSemantics {}) },
        leadingIcon = {
            when {
                !status.isLoggedIn -> Icon(Icons.Rounded.CloudOff, contentDescription = null, modifier = iconMod)
                phase is SyncPhase.Syncing -> CircularProgressIndicator(modifier = iconMod, strokeWidth = 2.dp)
                phase is SyncPhase.Failed -> Icon(
                    Icons.Rounded.SyncProblem,
                    contentDescription = null,
                    modifier = iconMod,
                    tint = MaterialTheme.colorScheme.error,
                )
                ago != null -> Icon(Icons.Rounded.CloudDone, contentDescription = null, modifier = iconMod)
                else -> Icon(Icons.Rounded.Sync, contentDescription = null, modifier = iconMod)
            }
        },
        modifier = Modifier.semantics {
            contentDescription = desc
            liveRegion = LiveRegionMode.Polite
        },
    )
}

private fun relativeSyncLabel(atMs: Long, nowMs: Long): String {
    val mins = (nowMs - atMs).coerceAtLeast(0L) / 60_000L
    return when {
        mins < 1L -> "همین الان"
        mins < 60L -> "${mins.toInt().toPersianDigits()} دقیقه پیش"
        mins < 24L * 60L -> "${(mins / 60L).toInt().toPersianDigits()} ساعت پیش"
        else -> "${(mins / (24L * 60L)).toInt().toPersianDigits()} روز پیش"
    }
}

private const val FOCUS_FROM_ROW = "row"
private const val FOCUS_FROM_UPNEXT = "upnext"

/**
 * G10: shared-element source for the focus ring. Today isn't inside an AnimatedVisibility, so
 * visibility is caller-managed: the active button hides while its task's timer overlay is open.
 * Inactive slots get a unique key so the same task never has two visible sources.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun SharedTransitionScope.focusSource(
    taskId: Int,
    active: Boolean,
    openTimerTaskId: Int?,
    slot: String,
): Modifier {
    val key = if (active) focusSharedKey(taskId) else "$slot-$taskId"
    return Modifier.sharedElementWithCallerManagedVisibility(
        rememberSharedContentState(key),
        !(active && openTimerTaskId == taskId),
    )
}
