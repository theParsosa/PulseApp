package com.pulse.feature.today

import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.BorderStroke
import com.pulse.ui.designsystem.PulseShapes
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.animation.ExperimentalSharedTransitionApi
import kotlinx.coroutines.delay
import androidx.compose.runtime.produceState
import com.pulse.data.sync.SyncStatus
import com.pulse.data.sync.SyncPhase
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.util.lerp
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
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
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.input.pointer.pointerInput
import com.pulse.ui.designsystem.LocalCalmMotion
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material3.ripple
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.automirrored.rounded.MenuBook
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
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.FloatingActionButton
import com.pulse.domain.engine.ResolvedStudyOccurrence
import com.pulse.domain.model.StudyItem
import com.pulse.domain.model.TaskPriority
import com.pulse.domain.text.bidiIsolate
import com.pulse.domain.text.toPersianDigits
import com.pulse.domain.text.toPersianDuration
import com.pulse.domain.text.toPersianDurationCompact
import com.pulse.feature.ai.AiAssistantSheet
import com.pulse.feature.ai.AiAssistantViewModel
import com.pulse.feature.common.SubjectManagerSheet
import com.pulse.feature.common.TaskEditorSheet
import com.pulse.feature.common.WelcomeOnboardingSheet
import com.pulse.feature.common.subjectPaletteFor
import com.pulse.ui.designsystem.BentoStatTile
import com.pulse.ui.designsystem.CalendarDayUiMarker
import com.pulse.ui.designsystem.CelebrationBurst
import com.pulse.ui.designsystem.HeroFactChip
import com.pulse.ui.designsystem.JalaliMonthCalendar
import com.pulse.ui.designsystem.MorphBlob
import com.pulse.ui.designsystem.PulseHaptics
import com.pulse.ui.designsystem.RollingCounter
import com.pulse.ui.designsystem.StatusPill
import com.pulse.ui.designsystem.StudyStoryData
import com.pulse.ui.designsystem.StudyStorySheet
import com.pulse.ui.designsystem.SwipeRow
import com.pulse.ui.designsystem.expressiveMotif
import com.pulse.ui.designsystem.rememberSegmentedItemShape
import com.pulse.ui.designsystem.reveal
import com.pulse.ui.designsystem.segmentedItemShape
import com.pulse.ui.designsystem.springClick
import com.pulse.ui.designsystem.tabular
import java.time.LocalDate
import java.time.LocalTime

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
            val needsPermission = (intent is TodayIntent.StartFocus || intent is TodayIntent.StartPomodoro) &&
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
                is TodayEffect.OpenTimer -> onOpenTimer(effect.itemId?.hashCode() ?: -1)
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
        onShowMessage = onShowMessage,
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
    onShowMessage: (String) -> Unit = {},
) {
    var sheetOccurrence by remember { mutableStateOf<ResolvedStudyOccurrence?>(null) }
    var showTaskEditor by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<StudyItem?>(null) }
    var showSubjectManager by remember { mutableStateOf(false) }
    var showBacklogSheet by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val weekExpandProgress = remember { Animatable(0f) }
    var dragRangePx by remember { mutableIntStateOf(420) }
    var showPomodoroSheet by remember { mutableStateOf(false) }
    var showStorySheet by remember { mutableStateOf(false) }
    var showAiSheet by remember { mutableStateOf(false) }
    // G10: which play button launched the timer, so only that one morphs into the ring.
    var focusOrigin by rememberSaveable { mutableStateOf(FOCUS_FROM_ROW) }

    val pendingOccurrences = remember(state.occurrences) {
        state.occurrences.filter { !it.done }
    }
    val completedOccurrences = remember(state.occurrences) {
        state.occurrences.filter { it.done }
    }

    val primaryGlowColor = MaterialTheme.colorScheme.primaryContainer
    val secondaryGlowColor = MaterialTheme.colorScheme.secondaryContainer
    val tertiaryGlowColor = MaterialTheme.colorScheme.tertiaryContainer
    val floorGlow = state.isFloorComplete

    Box(modifier = Modifier.fillMaxSize()) {
        // Seamless full-height multi-hue ambient glow weaving logo colors (teal + violet + whisper of coral)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val mainGlow = Brush.radialGradient(
                        colorStops = arrayOf(
                            0.0f to (if (floorGlow) secondaryGlowColor else primaryGlowColor).copy(alpha = 0.44f),
                            0.46f to (if (floorGlow) secondaryGlowColor else primaryGlowColor).copy(alpha = 0.16f),
                            0.9f to Color.Transparent,
                        ),
                        center = Offset(size.width * 0.22f, size.height * 0.05f),
                        radius = maxOf(size.width, size.height) * 0.85f,
                    )
                    val sideGlow = Brush.radialGradient(
                        colorStops = arrayOf(
                            0.0f to secondaryGlowColor.copy(alpha = 0.30f),
                            0.55f to secondaryGlowColor.copy(alpha = 0.08f),
                            1.0f to Color.Transparent,
                        ),
                        center = Offset(size.width * 0.88f, size.height * 0.18f),
                        radius = maxOf(size.width, size.height) * 0.65f,
                    )
                    val warmWhisper = Brush.radialGradient(
                        colorStops = arrayOf(
                            0.0f to tertiaryGlowColor.copy(alpha = 0.20f),
                            0.65f to Color.Transparent,
                        ),
                        center = Offset(size.width * 0.55f, size.height * 0.0f),
                        radius = size.width * 0.72f,
                    )
                    onDrawBehind {
                        drawRect(brush = mainGlow)
                        drawRect(brush = sideGlow)
                        drawRect(brush = warmWhisper)
                    }
                },
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            item(key = "header") {
                TodayHeaderRow(
                    state = state,
                    onIntent = onIntent,
                    onOpenPomodoro = { showPomodoroSheet = true },
                    onOpenAi = { showAiSheet = true },
                    onOpenSettings = onOpenSettings,
                    modifier = Modifier.padding(bottom = 10.dp),
                )
            }
            if (state.weekStrip.isNotEmpty()) {
                item(key = "week") {
                    val calendarMarkers = remember(state.calendarDays) {
                        state.calendarDays.mapValues { (dateKey, m) ->
                            CalendarDayUiMarker(
                                dateKey = dateKey,
                                plannedMinutes = m.plannedMinutes,
                                completedMinutes = m.completedMinutes,
                                completedCount = m.completedCount,
                                totalCount = m.totalCount,
                                isExamDay = m.examTitle != null,
                                examTitle = m.examTitle,
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp)
                            .clipToBounds()
                            .pointerInput(dragRangePx) {
                                val effectiveRange = dragRangePx.coerceAtLeast(180).toFloat()
                                detectVerticalDragGestures(
                                    onVerticalDrag = { _, dragAmount ->
                                        val next = (weekExpandProgress.value + dragAmount / effectiveRange)
                                            .coerceIn(0f, 1f)
                                        scope.launch { weekExpandProgress.snapTo(next) }
                                    },
                                    onDragEnd = {
                                        val target = if (weekExpandProgress.value >= 0.4f) 1f else 0f
                                        scope.launch {
                                            weekExpandProgress.animateTo(
                                                targetValue = target,
                                                animationSpec = spring(dampingRatio = 0.85f, stiffness = 380f),
                                            )
                                        }
                                    },
                                    onDragCancel = {
                                        val target = if (weekExpandProgress.value >= 0.4f) 1f else 0f
                                        scope.launch {
                                            weekExpandProgress.animateTo(
                                                targetValue = target,
                                                animationSpec = spring(dampingRatio = 0.85f, stiffness = 380f),
                                            )
                                        }
                                    },
                                )
                            },
                    ) {
                        val p = weekExpandProgress.value
                        Layout(
                            content = {
                                Box(
                                    modifier = Modifier.graphicsLayer {
                                        alpha = (1f - p * 1.8f).coerceIn(0f, 1f)
                                        translationY = -p * 24f
                                    },
                                ) {
                                    WeekStrip(
                                        days = state.weekStrip,
                                        onIntent = onIntent,
                                    )
                                }
                                Box(
                                    modifier = Modifier.graphicsLayer {
                                        alpha = ((p - 0.12f) / 0.88f).coerceIn(0f, 1f)
                                        translationY = (1f - p) * -18f
                                    },
                                ) {
                                    JalaliMonthCalendar(
                                        selectedDateKey = state.selectedDate.toString(),
                                        todayDateKey = state.today.toString(),
                                        markersByDate = calendarMarkers,
                                        eventDates = state.calendarEventDates,
                                        showCardContainer = false,
                                        onSelectDate = { dateKey ->
                                            onIntent(TodayIntent.SelectDate(LocalDate.parse(dateKey)))
                                            scope.launch {
                                                weekExpandProgress.animateTo(
                                                    targetValue = 0f,
                                                    animationSpec = spring(dampingRatio = 0.85f, stiffness = 380f),
                                                )
                                            }
                                        },
                                    )
                                }
                            },
                        ) { measurables, constraints ->
                            val loose = constraints.copy(minHeight = 0)
                            val weekPlaceable = measurables[0].measure(loose)
                            val monthPlaceable = measurables[1].measure(loose)
                            val delta = (monthPlaceable.height - weekPlaceable.height).coerceAtLeast(180)
                            if (dragRangePx != delta) dragRangePx = delta
                            val height = lerp(weekPlaceable.height, monthPlaceable.height, p)
                                .coerceAtLeast(1)
                            layout(constraints.maxWidth, height) {
                                if (p < 0.99f) {
                                    weekPlaceable.placeRelative(0, 0)
                                }
                                if (p > 0.01f) {
                                    monthPlaceable.placeRelative(0, 0)
                                }
                            }
                        }
                    }
                }
            }
            if (!state.isLoading) {
                item(key = "insight") {
                    TodayInsightBar(
                        state = state,
                        pendingOccurrences = pendingOccurrences,
                        modifier = Modifier.padding(bottom = 10.dp),
                    )
                }
            }
            if (state.hasTasksForDay || state.nextExamCountdown != null || state.examBanner != null || state.timer.isRunning) {
            item(key = "hero") {
                Box(modifier = Modifier.padding(bottom = 10.dp)) {
                    TodayHeroCard(
                        state = state,
                        onIntent = onIntent,
                        onOpenPomodoro = { showPomodoroSheet = true },
                        onOpenStoryCard = { showStorySheet = true },
                    )
                }
            }
            }

            if (state.overdueOccurrences.isNotEmpty()) {
                item(key = "backlog") {
                    val backlogMins = remember(state.overdueOccurrences) {
                        state.overdueOccurrences.sumOf { it.item.estimatedMinutes }
                    }
                    Surface(
                        onClick = { showBacklogSheet = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp),
                        shape = PulseShapes.Control,
                        color = Color.Transparent,
                        contentColor = MaterialTheme.colorScheme.tertiary,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "${state.overdueOccurrences.size.toPersianDigits()} وظیفه باقی‌مانده از روزهای قبل (${backlogMins.toPersianDuration()})",
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(onClick = { showBacklogSheet = true }) {
                                Icon(
                                    imageVector = Icons.Rounded.Tune,
                                    contentDescription = "مدیریت هوشمند وظایف جامانده",
                                )
                            }
                        }
                    }
                }
            }

            if (state.calendarEvents.isNotEmpty()) {
                item(key = "calendar-events") {
                    CalendarEventsTodayBanner(
                        events = state.calendarEvents,
                        modifier = Modifier.padding(bottom = 10.dp),
                    )
                }
            }

            state.upNextOccurrence?.let { nextOcc ->
                item(key = "up-next") {
                    Box(modifier = Modifier.padding(bottom = 10.dp)) {
                        UpNextCard(
                            occurrence = nextOcc,
                            canCycle = state.upNextCandidateCount > 1,
                            onCycle = { onIntent(TodayIntent.CycleNextAction) },
                            onStartFocus = {
                                focusOrigin = FOCUS_FROM_UPNEXT
                                onIntent(TodayIntent.StartFocus(nextOcc))
                            },
                            playModifier = sharedScope.focusSource(
                                taskId = nextOcc.item.legacyTaskId ?: nextOcc.item.id.hashCode(),
                                active = focusOrigin == FOCUS_FROM_UPNEXT,
                                openTimerTaskId = openTimerTaskId,
                                slot = "upnext",
                            ),
                        )
                    }
                }
            }

            if (pendingOccurrences.isEmpty() && !state.isLoading) {
                item(key = "empty-day") {
                    val allDone = state.hasTasksForDay
                    val (title, body) = when {
                        allDone && state.floorShieldOnly ->
                            "کارهای ضروری امروز کامل شد" to
                                "فیلتر «فقط ضروری‌ها» را خاموش کن تا بقیه‌ی وظایف را ببینی."
                        allDone ->
                            "آفرین! همه‌ی وظایف این روز انجام شد" to
                                "می‌توانی استراحت کنی یا وظیفه جدیدی اضافه کنی."
                        else ->
                            "برای این روز وظیفه‌ای برنامه‌ریزی نشده" to
                                "اولین وظیفه را بساز یا از نوار هفته روز دیگری را ببین."
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 36.dp)
                            .semantics(mergeDescendants = true) {},
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = if (allDone) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = if (allDone) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(64.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (allDone) Icons.Rounded.CheckCircle else Icons.Rounded.EventAvailable,
                                    contentDescription = null,
                                    modifier = Modifier.size(30.dp),
                                )
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Text(
                            title,
                            style = MaterialTheme.typography.titleMedium,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            body,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        if (!allDone) {
                            Spacer(Modifier.height(16.dp))
                            FilledTonalButton(
                                onClick = {
                                    editingItem = null
                                    showTaskEditor = true
                                },
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
                                Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                                Text("افزودن وظیفه")
                            }
                        }
                    }
                }
            }

            itemsIndexed(
                items = pendingOccurrences,
                key = { _, occ -> "${occ.item.id}:${occ.occurrenceKey}:${occ.occurrenceDate}" },
                contentType = { _, _ -> "pending-task" },
            ) { index, occ ->
                val segShape = segmentedItemShape(index, pendingOccurrences.size)
                SwipeRow(
                    modifier = Modifier
                        .animateItem()
                        .reveal(index),
                    shape = segShape,
                    onSwipeRight = { onIntent(TodayIntent.ToggleItem(occ.item.id, occ.occurrenceKey, true)) },
                    onSwipeLeft = { sheetOccurrence = occ },
                    rightActionLabel = "تکمیل وظیفه",
                    leftActionLabel = "جزئیات و ویرایش",
                ) {
                    TaskRowCard(
                        occurrence = occ,
                        index = index,
                        totalCount = pendingOccurrences.size,
                        completed = false,
                        onOpenDetails = { sheetOccurrence = occ },
                        onToggleDone = { onIntent(TodayIntent.ToggleItem(occ.item.id, occ.occurrenceKey, true)) },
                        onStartFocus = {
                            focusOrigin = FOCUS_FROM_ROW
                            onIntent(TodayIntent.StartFocus(occ))
                        },
                        playModifier = sharedScope.focusSource(
                            taskId = occ.item.legacyTaskId ?: occ.item.id.hashCode(),
                            active = focusOrigin == FOCUS_FROM_ROW,
                            openTimerTaskId = openTimerTaskId,
                            slot = "row",
                        ),
                    )
                }
            }

            if (completedOccurrences.isNotEmpty()) {
                item(key = "completed-header") {
                    Surface(
                        onClick = { onIntent(TodayIntent.ToggleShowCompleted) },
                        shape = PulseShapes.Control,
                        color = Color.Transparent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp, bottom = if (state.showCompleted) 4.dp else 10.dp)
                            .semantics {
                                role = Role.Button
                                stateDescription = if (state.showCompleted) "باز" else "بسته"
                            },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "تکمیل‌شده‌ها (${completedOccurrences.size.toPersianDigits()})",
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
                        items = completedOccurrences,
                        key = { _, occ -> "done-${occ.item.id}:${occ.occurrenceKey}:${occ.occurrenceDate}" },
                        contentType = { _, _ -> "completed-task" },
                    ) { idx, occ ->
                        TaskRowCard(
                            occurrence = occ,
                            index = idx,
                            totalCount = completedOccurrences.size,
                            completed = true,
                            onOpenDetails = { sheetOccurrence = occ },
                            onToggleDone = { onIntent(TodayIntent.ToggleItem(occ.item.id, occ.occurrenceKey, false)) },
                            onStartFocus = null,
                            modifier = Modifier.animateItem(),
                        )
                    }
                }
            }
        }
    }

    if (state.showOnboarding) {
        WelcomeOnboardingSheet(
            settings = state.settings,
            onSetDarkMode = { onIntent(TodayIntent.OnboardingSetDarkMode(it)) },
            onSetAccentPreset = { onIntent(TodayIntent.OnboardingSetAccentPreset(it)) },
            onSetReviewBoxEnabled = { onIntent(TodayIntent.OnboardingSetReviewBox(it)) },
            onSetCalendarSyncEnabled = { onIntent(TodayIntent.OnboardingSetCalendarSync(it)) },
            onStartEmpty = { onIntent(TodayIntent.CompleteOnboarding) },
            onCreateFirstTask = {
                onIntent(TodayIntent.CompleteOnboarding)
                editingItem = null
                showTaskEditor = true
            },
            onActivateDemo = { onIntent(TodayIntent.SetDemoMode(true)) },
            onDismiss = { onIntent(TodayIntent.CompleteOnboarding) },
        )
    }

    if (showTaskEditor) {
        TaskEditorSheet(
            initialItem = editingItem,
            subjects = state.subjects,
            defaultDate = state.selectedDate.toString(),
            reviewBoxEnabled = state.settings.reviewBoxEnabled,
            onDismiss = {
                showTaskEditor = false
                editingItem = null
            },
            onSave = { item -> onIntent(TodayIntent.SaveStudyItem(item)) },
            onSaveScoped = { item, scope ->
                onIntent(TodayIntent.SaveRecurringScoped(item, state.selectedDate, scope))
            },
            onDuplicate = { copy -> onIntent(TodayIntent.SaveStudyItem(copy)) },
            onDelete = { id -> onIntent(TodayIntent.DeleteStudyItem(id)) },
            onDeleteScoped = { item, scope ->
                onIntent(TodayIntent.DeleteRecurringScoped(item.id, state.selectedDate, scope))
            },
            onSkipOccurrence = { item -> onIntent(TodayIntent.SkipOccurrence(item.id, state.selectedDate)) },
            onRequestNewSubject = { showSubjectManager = true },
        )
    }

    if (showSubjectManager) {
        SubjectManagerSheet(
            initialSubject = null,
            existingCount = state.subjects.size,
            onDismiss = { showSubjectManager = false },
            onSave = { subject -> onIntent(TodayIntent.SaveSubject(subject)) },
        )
    }

    if (showBacklogSheet && state.overdueOccurrences.isNotEmpty()) {
        BacklogRecoverySheet(
            overdueOccurrences = state.overdueOccurrences,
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

    val pendingRecovery by com.pulse.system.FocusTimerService.pendingRecovery.collectAsStateWithLifecycle()
    pendingRecovery?.let { rec ->
        val ctx = androidx.compose.ui.platform.LocalContext.current
        val remainMins = (rec.remainingSecondsAtSave / 60).coerceAtLeast(1)
        AlertDialog(
            onDismissRequest = { com.pulse.system.FocusTimerService.dismissRecovery(ctx) },
            title = { Text("یه جلسه‌ی تمرکز نیمه‌کاره داری") },
            text = {
                val label = rec.taskTitle.takeIf { it.isNotBlank() }?.let { "«${it.bidiIsolate()}» · " }.orEmpty()
                Text("${label}${remainMins.toPersianDigits()} دقیقه از آخرین وضعیت مطمئن باقی مونده بود. می‌خوای ادامه‌ش بدی؟")
            },
            confirmButton = {
                Button(onClick = { com.pulse.system.FocusTimerService.resumeRecovery(ctx) }) {
                    Text("ادامه بده")
                }
            },
            dismissButton = {
                TextButton(onClick = { com.pulse.system.FocusTimerService.dismissRecovery(ctx) }) {
                    Text("نادیده بگیر")
                }
            },
        )
    }

    sheetOccurrence?.let { occ ->
        ModalBottomSheet(onDismissRequest = { sheetOccurrence = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(occ.item.title.bidiIsolate(), style = MaterialTheme.typography.titleLarge)
                val subjectTitle = occ.subject?.name ?: "عمومی"
                Text(
                    "$subjectTitle · ${occ.item.estimatedMinutes.toPersianDuration()}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                occ.item.notes.takeIf { it.isNotBlank() }?.let { note ->
                    Text(note.bidiIsolate(), style = MaterialTheme.typography.bodyMedium)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            focusOrigin = FOCUS_FROM_ROW
                            onIntent(TodayIntent.StartPomodoro(occurrence = occ))
                            sheetOccurrence = null
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.Timer, contentDescription = null)
                        Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                        Text("پومودورو")
                    }
                    OutlinedButton(
                        onClick = {
                            editingItem = occ.item
                            sheetOccurrence = null
                            showTaskEditor = true
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("ویرایش")
                    }
                    if (!occ.item.isRecurring) {
                        OutlinedButton(
                            onClick = {
                                onIntent(
                                    TodayIntent.MoveItemToDate(
                                        occ.item.id,
                                        state.selectedDate.plusDays(1).toString(),
                                    ),
                                )
                                sheetOccurrence = null
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("فردا")
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (showPomodoroSheet) {
        PomodoroLauncherSheet(
            pendingOccurrences = pendingOccurrences,
            onStartPomodoro = { occ, workMin, shortMin, longMin, rounds ->
                focusOrigin = FOCUS_FROM_UPNEXT
                onIntent(
                    TodayIntent.StartPomodoro(
                        occurrence = occ,
                        workMinutes = workMin,
                        shortBreakMinutes = shortMin,
                        longBreakMinutes = longMin,
                        totalRounds = rounds,
                    ),
                )
            },
            onDismiss = { showPomodoroSheet = false },
        )
    }

    if (showStorySheet) {
        val storyData = remember(state) {
            val doneCount = state.occurrences.count { it.done }
            val activeDays = state.calendarDays.values.count { it.completedCount > 0 }
            val overallDone = state.calendarDays.values.sumOf { it.completedMinutes }
            val overallPlanned = state.calendarDays.values.sumOf { it.plannedMinutes }
            val overallPct = if (overallPlanned > 0) ((overallDone * 100f) / overallPlanned).toInt().coerceIn(0, 100) else 0
            val topSubjs = state.occurrences
                .groupBy { it.subject?.name ?: "عمومی" }
                .mapValues { (_, list) -> list.filter { it.done }.sumOf { it.item.estimatedMinutes } }
                .filterValues { it > 0 }
                .entries
                .sortedByDescending { it.value }
                .take(3)
                .map { it.key to it.value }
            StudyStoryData(
                jalaliDateText = state.jalaliHeader,
                dayNumber = state.dayNumber,
                totalPlanDays = state.totalPlanDays.coerceAtLeast(1),
                phaseTitle = state.phaseTitle,
                completedMinutes = state.completedMinutes,
                plannedMinutes = state.totalMinutes,
                focusMinutesToday = state.completedMinutes,
                completedTasks = doneCount,
                totalTasks = state.occurrences.size,
                isFloorComplete = state.isFloorComplete,
                activeDaysCount = activeDays,
                overallProgressPercent = overallPct,
                topSubjects = topSubjs,
            )
        }
        StudyStorySheet(
            data = storyData,
            onShowMessage = onShowMessage,
            onDismiss = { showStorySheet = false },
        )
    }

    if (showAiSheet) {
        val aiVm: AiAssistantViewModel = org.koin.androidx.compose.koinViewModel()
        AiAssistantSheet(
            viewModel = aiVm,
            onOpenAiSettings = {
                showAiSheet = false
                onOpenSettings()
            },
            onShowMessage = onShowMessage,
            onDismiss = { showAiSheet = false },
        )
    }
}

@Composable
private fun TodayHeroCard(
    state: TodayUiState,
    onIntent: (TodayIntent) -> Unit,
    onOpenPomodoro: () -> Unit,
    onOpenStoryCard: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val view = LocalView.current
    var detailsExpanded by rememberSaveable(state.selectedDate) { mutableStateOf(false) }

    // Trigger particle celebration only when Floor flips from incomplete -> complete live.
    var prevFloorComplete by remember(state.selectedDate) { mutableStateOf(state.isFloorComplete) }
    var celebrateTrigger by remember { mutableIntStateOf(0) }
    LaunchedEffect(state.isFloorComplete) {
        if (state.isFloorComplete && !prevFloorComplete) {
            celebrateTrigger++
        }
        prevFloorComplete = state.isFloorComplete
    }

    val heroShape = PulseShapes.Hero
    val bgColor by animateColorAsState(
        targetValue = when {
            state.examBanner != null -> cs.tertiaryContainer
            state.isFloorComplete -> cs.secondaryContainer
            else -> cs.primaryContainer
        },
        animationSpec = MaterialTheme.motionScheme.slowEffectsSpec(),
        label = "heroBg",
    )
    val contentColor by animateColorAsState(
        targetValue = when {
            state.examBanner != null -> cs.onTertiaryContainer
            state.isFloorComplete -> cs.onSecondaryContainer
            else -> cs.onPrimaryContainer
        },
        animationSpec = MaterialTheme.motionScheme.slowEffectsSpec(),
        label = "heroInk",
    )
    val blobSize by animateDpAsState(
        targetValue = if (detailsExpanded) 44.dp else 56.dp,
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "heroBlobSize",
    )

    val subjectTotals = remember(state.occurrences) {
        state.occurrences
            .groupBy { it.subject?.name ?: "عمومی" }
            .mapValues { (_, list) ->
                val done = list.filter { it.done }.sumOf { it.item.estimatedMinutes }
                val total = list.sumOf { it.item.estimatedMinutes }
                done to total
            }
            .entries
            .sortedByDescending { it.value.second }
            .take(4)
    }

    val calmMotion = LocalCalmMotion.current
    val motifRotation = if (calmMotion) {
        18f
    } else {
        val infiniteTransition = rememberInfiniteTransition(label = "heroMotifSpin")
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(42_000, easing = LinearEasing)),
            label = "heroMotifDeg",
        ).value
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(MaterialTheme.motionScheme.defaultSpatialSpec()),
        shape = heroShape,
        color = bgColor,
        contentColor = contentColor,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .expressiveMotif(
                    shape = MaterialShapes.Cookie9Sided,
                    color = contentColor,
                    size = 184.dp,
                    rotation = 18f,
                    rotationProvider = { motifRotation },
                    alpha = 0.08f,
                    bleedX = 36.dp,
                    bleedY = 38.dp,
                )
                .padding(18.dp),
        ) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        RollingCounter(
                            text = state.completedMinutes.toPersianDuration(),
                            style = MaterialTheme.typography.headlineLarge.copy(
                                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                            ).tabular,
                            color = contentColor,
                        )
                        Text(
                            text = "از ${state.totalMinutes.toPersianDuration()}",
                            style = MaterialTheme.typography.bodyLarge.tabular,
                            color = contentColor.copy(alpha = 0.68f),
                        )
                        state.nextExamCountdown?.let { cd ->
                            Text(
                                text = cd.bidiIsolate(),
                                style = MaterialTheme.typography.labelMedium,
                                color = contentColor.copy(alpha = 0.78f),
                                modifier = Modifier.padding(top = 4.dp),
                            )
                        }
                    }

                    Box(
                        modifier = Modifier.size(60.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        val blobBrush = remember(cs.primary, cs.tertiary) {
                            Brush.linearGradient(listOf(cs.primary, cs.tertiary))
                        }
                        MorphBlob(
                            from = MaterialShapes.Gem,
                            to = if (state.isFloorComplete) MaterialShapes.Clover4Leaf else MaterialShapes.Sunny,
                            active = state.isFloorComplete || state.timer.isRunning,
                            containerColor = cs.surface.copy(alpha = 0.72f),
                            brush = if (state.isFloorComplete) blobBrush else null,
                            modifier = Modifier.size(blobSize),
                        ) {
                            val iconTint = if (state.isFloorComplete) cs.onPrimary else cs.onSurface
                            if (state.timer.isRunning) {
                                CircularWavyProgressIndicator(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .semantics { contentDescription = "تایمر در حال اجرا" },
                                    color = iconTint,
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = if (state.isFloorComplete) "کف روزانه کامل شد" else null,
                                    tint = iconTint,
                                    modifier = Modifier.size(24.dp),
                                )
                            }
                        }
                        CelebrationBurst(
                            trigger = celebrateTrigger,
                            modifier = Modifier.matchParentSize(),
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))
                val calmMotion = LocalCalmMotion.current
                LinearWavyProgressIndicator(
                    progress = { state.progressFraction },
                    modifier = Modifier.fillMaxWidth(),
                    waveSpeed = if (!calmMotion && (state.timer.isRunning || state.progressFraction > 0f)) 12.dp else 0.dp,
                )
                Spacer(Modifier.height(10.dp))

                // Interactive Pixel/Bento fact pills & Floor Shield toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FlowRow(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (state.totalFloorMinutes > 0) {
                        HeroFactChip(
                            onClick = {
                                PulseHaptics.tap(view)
                                detailsExpanded = !detailsExpanded
                            },
                            containerColor = contentColor.copy(alpha = 0.10f),
                            contentColor = contentColor,
                        ) {
                            Text(
                                text = "ضروری‌ها: ${state.completedFloorMinutes.toPersianDurationCompact()} / ${state.totalFloorMinutes.toPersianDurationCompact()}",
                                style = MaterialTheme.typography.labelLarge.tabular,
                                maxLines = 1,
                            )
                        }
                        }
                        if (subjectTotals.isNotEmpty()) {
                            HeroFactChip(
                                onClick = {
                                    PulseHaptics.tap(view)
                                    detailsExpanded = !detailsExpanded
                                },
                                containerColor = contentColor.copy(alpha = 0.10f),
                                contentColor = contentColor,
                            ) {
                                Icon(
                                    imageVector = if (detailsExpanded) Icons.Rounded.ExpandLess else Icons.AutoMirrored.Rounded.MenuBook,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = if (detailsExpanded) "بستن گروه‌ها" else "${subjectTotals.size.toPersianDigits()} گروه امروز",
                                    maxLines = 1,
                                )
                            }
                        }
                    }

                    if (state.totalFloorMinutes > 0 || state.floorShieldOnly) {
                    Spacer(Modifier.width(8.dp))
                    FilterChip(
                        selected = state.floorShieldOnly,
                        onClick = { onIntent(TodayIntent.ToggleFloorShield) },
                        label = { Text("فقط ضروری‌ها") },
                        leadingIcon = { Icon(Icons.Rounded.Shield, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    )
                    }
                }

                // Inline Expandable Bento Summary (ZedSecure PixelHeroCard expand pattern)
                AnimatedContent(
                    targetState = detailsExpanded,
                    transitionSpec = {
                        (fadeIn(tween(200, delayMillis = 40)) + scaleIn(initialScale = 0.94f)) togetherWith
                            (fadeOut(tween(120)) + scaleOut(targetScale = 0.96f)) using
                            SizeTransform(clip = false)
                    },
                    label = "hero-bento-expand",
                ) { open ->
                    if (open) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "نمای سریع امروز",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = contentColor.copy(alpha = 0.85f),
                                )
                                IconButton(
                                    onClick = { detailsExpanded = false },
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "بستن نمای سریع",
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }

                            val remainingMins = (state.totalMinutes - state.completedMinutes).coerceAtLeast(0)
                            val remainingFloor = (state.totalFloorMinutes - state.completedFloorMinutes).coerceAtLeast(0)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                BentoStatTile(
                                    label = "باقی‌مانده امروز",
                                    value = remainingMins.toPersianDurationCompact(),
                                    subValue = "${state.occurrences.count { !it.done }.toPersianDigits()} وظیفه مانده",
                                    icon = Icons.Rounded.Timer,
                                    iconContainerColor = cs.primary,
                                    iconContentColor = cs.onPrimary,
                                    containerColor = cs.surface.copy(alpha = 0.65f),
                                    contentColor = cs.onSurface,
                                    modifier = Modifier.weight(1f),
                                )
                                BentoStatTile(
                                    label = "وضعیت ضروری‌ها",
                                    value = if (state.isFloorComplete) "تکمیل" else remainingFloor.toPersianDurationCompact(),
                                    subValue = if (state.isFloorComplete) "آفرین!" else "مانده تا ضروری‌ها",
                                    icon = Icons.Rounded.Shield,
                                    iconContainerColor = cs.secondary,
                                    iconContentColor = cs.onSecondary,
                                    containerColor = cs.surface.copy(alpha = 0.65f),
                                    contentColor = cs.onSurface,
                                    onClick = { onIntent(TodayIntent.ToggleFloorShield) },
                                    modifier = Modifier.weight(1f),
                                )
                            }

                            if (subjectTotals.isNotEmpty()) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    subjectTotals.forEach { (subject, pair) ->
                                        val (done, total) = pair
                                        Surface(
                                            shape = PulseShapes.Chip,
                                            color = cs.surface.copy(alpha = 0.55f),
                                            contentColor = cs.onSurface,
                                        ) {
                                            Text(
                                                text = "${subject.bidiIsolate()} · ${done.toPersianDurationCompact()}/${total.toPersianDurationCompact()}",
                                                style = MaterialTheme.typography.labelMedium.tabular,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            )
                                        }
                                    }
                                }
                            }
                            Surface(
                                onClick = {
                                    PulseHaptics.tap(view)
                                    onOpenStoryCard()
                                },
                                shape = PulseShapes.Chip,
                                color = cs.surface.copy(alpha = 0.72f),
                                contentColor = cs.onSurface,
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoStories,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "ساخت کارت خلاصه امروز برای اشتراک‌گذاری",
                                        style = MaterialTheme.typography.labelLarge,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UpNextCard(
    occurrence: ResolvedStudyOccurrence,
    canCycle: Boolean,
    onCycle: () -> Unit,
    onStartFocus: () -> Unit,
    playModifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .springClick(onClick = onStartFocus),
        shape = PulseShapes.Card,
        color = cs.surfaceContainerHigh,
        contentColor = cs.onSurface,
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            androidx.compose.foundation.Image(
                painter = androidx.compose.ui.res.painterResource(com.pulse.R.drawable.img_walking_steps),
                contentDescription = null,
                colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(cs.primary),
                alpha = 0.14f,
                contentScale = androidx.compose.ui.layout.ContentScale.FillWidth,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
            )
            Column(
                modifier = Modifier.padding(start = 18.dp, end = 14.dp, top = 16.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "قدم بعدی",
                        style = MaterialTheme.typography.labelLarge,
                        color = cs.primary,
                    )
                    Text(
                        text = occurrence.item.title.bidiIsolate(),
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val subjectTitle = occurrence.subject?.name ?: "عمومی"
                    Text(
                        text = "$subjectTitle · ${occurrence.item.estimatedMinutes.toPersianDuration()}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = cs.onSurfaceVariant,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (canCycle) {
                        TextButton(
                            onClick = onCycle,
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text("عوض کن")
                        }
                    }
                    Button(
                        onClick = onStartFocus,
                        modifier = playModifier.heightIn(min = 48.dp),
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                        Text("شروع تمرکز")
                    }
                }
            }
        }
    }
}

@Composable
private fun TodayInsightBar(
    state: TodayUiState,
    pendingOccurrences: List<ResolvedStudyOccurrence>,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val greeting = remember {
        val h = LocalTime.now().hour
        when {
            h in 5..11 -> "صبح بخیر"
            h in 12..16 -> "ظهر بخیر"
            h in 17..19 -> "عصر بخیر"
            else -> "شب بخیر"
        }
    }
    val openFloor = remember(pendingOccurrences) { pendingOccurrences.count { it.item.priority == TaskPriority.ESSENTIAL } }
    val openOther = remember(pendingOccurrences, openFloor) { (pendingOccurrences.size - openFloor).coerceAtLeast(0) }
    val backlogCount = state.overdueOccurrences.size

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = PulseShapes.Control,
        color = Color.Transparent,
    ) {
        FlowRow(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            if (pendingOccurrences.isEmpty() && backlogCount == 0) {
                val msg = when {
                    state.hasTasksForDay && state.isToday -> "عالی پیش رفتی؛ تمام وظایف امروز تیک خورد."
                    state.hasTasksForDay -> "تمام وظایف این روز انجام شده است."
                    else -> null
                }
                val line = listOfNotNull(greeting.takeIf { state.isToday }, msg).joinToString(" · ")
                if (line.isNotEmpty()) {
                    Text(
                        text = line,
                        style = MaterialTheme.typography.bodyMedium,
                        color = cs.onSurfaceVariant,
                    )
                }
            } else {
                Text(
                    text = if (state.isToday) "$greeting، امروز" else "در این روز",
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.onSurface,
                )
                if (openFloor > 0) {
                    InsightCountPill(
                        count = openFloor,
                        label = "ضروری",
                        containerColor = cs.primaryContainer,
                        contentColor = cs.onPrimaryContainer,
                    )
                }
                if (openOther > 0) {
                    InsightCountPill(
                        count = openOther,
                        label = "وظیفه دیگر",
                        containerColor = cs.secondaryContainer,
                        contentColor = cs.onSecondaryContainer,
                    )
                }
                if (backlogCount > 0) {
                    InsightCountPill(
                        count = backlogCount,
                        label = "جامانده",
                        containerColor = cs.tertiaryContainer,
                        contentColor = cs.onTertiaryContainer,
                    )
                }
                Text(
                    text = "داری.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun InsightCountPill(
    count: Int,
    label: String,
    containerColor: Color,
    contentColor: Color,
) {
    Surface(
        shape = CircleShape,
        color = containerColor,
        contentColor = contentColor,
    ) {
        Text(
            text = "${count.toPersianDigits()} $label",
            style = MaterialTheme.typography.labelMedium.tabular,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}

@Composable
private fun TaskRowCard(
    occurrence: ResolvedStudyOccurrence,
    index: Int,
    totalCount: Int,
    completed: Boolean,
    onOpenDetails: () -> Unit,
    onToggleDone: () -> Unit,
    onStartFocus: (() -> Unit)?,
    modifier: Modifier = Modifier,
    playModifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.985f else 1f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "taskRowScale",
    )
    val dynamicShape = rememberSegmentedItemShape(
        index = index,
        count = totalCount,
        interactionSource = interactionSource,
        outer = 24.dp,
        inner = 6.dp,
        pressedRadius = 20.dp,
    )
    val priorityLabel = when (occurrence.item.priority) {
        TaskPriority.P1 -> "P1 فوری"
        TaskPriority.P2 -> "P2 بالا"
        TaskPriority.P3 -> "P3 متوسط"
        TaskPriority.P4 -> "عادی"
    }
    val priorityColor = when (occurrence.item.priority) {
        TaskPriority.P1 -> MaterialTheme.colorScheme.error
        TaskPriority.P2 -> MaterialTheme.colorScheme.tertiary
        TaskPriority.P3 -> MaterialTheme.colorScheme.primary
        TaskPriority.P4 -> MaterialTheme.colorScheme.outlineVariant
    }
    val subjectPalette = subjectPaletteFor(occurrence.subject?.colorTokenIndex ?: 0)
    val tierColor = if (occurrence.item.priority == TaskPriority.P4) {
        subjectPalette.accent.copy(alpha = 0.45f)
    } else {
        priorityColor
    }
    val barColor = if (completed) tierColor.copy(alpha = 0.38f) else tierColor
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(dynamicShape)
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                role = Role.Button,
                onClickLabel = "نمایش جزئیات",
            ) {
                PulseHaptics.tap(view)
                onOpenDetails()
            }
            .swipeRowActionsSemantics(),
        shape = dynamicShape,
        color = if (completed) {
            MaterialTheme.colorScheme.surfaceContainerLow
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(androidx.compose.foundation.layout.IntrinsicSize.Min)
                .padding(start = 8.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            // Detached full-height vertical accent bar with true concentric circular arc(s) matching 24dp card corner
            val curveTop = index == 0
            val curveBottom = index == totalCount - 1
            Box(
                modifier = Modifier
                    .width(8.dp)
                    .fillMaxHeight()
                    .padding(vertical = 2.dp)
                    .drawWithCache {
                        onDrawBehind {
                            val sw = 3.5.dp.toPx()
                            val isRtl = layoutDirection == androidx.compose.ui.unit.LayoutDirection.Rtl
                            val outerX = if (isRtl) size.width - sw * 0.5f else sw * 0.5f
                            val arcR = 16.dp.toPx() // 24dp outer corner - 8dp inset
                            val topY = sw * 0.5f
                            val bottomY = size.height - sw * 0.5f
                            val path = androidx.compose.ui.graphics.Path().apply {
                                if (curveTop) {
                                    // True circular arc centered concentric with the outer rounded corner
                                    val arcLeft = if (isRtl) outerX - arcR * 2f else outerX
                                    val startDeg = if (isRtl) -28f else -152f
                                    val sweepDeg = if (isRtl) 28f else -28f
                                    arcTo(
                                        rect = androidx.compose.ui.geometry.Rect(
                                            left = arcLeft,
                                            top = topY,
                                            right = arcLeft + arcR * 2f,
                                            bottom = topY + arcR * 2f,
                                        ),
                                        startAngleDegrees = startDeg,
                                        sweepAngleDegrees = sweepDeg,
                                        forceMoveTo = true,
                                    )
                                } else {
                                    moveTo(outerX, topY)
                                }
                                if (curveBottom) {
                                    val arcLeft = if (isRtl) outerX - arcR * 2f else outerX
                                    val startDeg = if (isRtl) 0f else 180f
                                    val sweepDeg = if (isRtl) 28f else -28f
                                    lineTo(outerX, bottomY - arcR)
                                    arcTo(
                                        rect = androidx.compose.ui.geometry.Rect(
                                            left = arcLeft,
                                            top = bottomY - arcR * 2f,
                                            right = arcLeft + arcR * 2f,
                                            bottom = bottomY,
                                        ),
                                        startAngleDegrees = startDeg,
                                        sweepAngleDegrees = sweepDeg,
                                        forceMoveTo = false,
                                    )
                                } else {
                                    lineTo(outerX, bottomY)
                                }
                            }
                            drawPath(
                                path = path,
                                color = barColor,
                                style = androidx.compose.ui.graphics.drawscope.Stroke(
                                    width = sw,
                                    cap = androidx.compose.ui.graphics.StrokeCap.Round,
                                ),
                            )
                        }
                    },
            )
            IconButton(onClick = onToggleDone) {
                Icon(
                    imageVector = if (completed) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                    contentDescription = if (completed) {
                        "بازگرداندن به انجام‌نشده"
                    } else {
                        "علامت‌زدن به‌عنوان انجام‌شده"
                    },
                    tint = if (completed) {
                        MaterialTheme.colorScheme.secondary
                    } else if (occurrence.item.priority == TaskPriority.P4) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        priorityColor
                    },
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = occurrence.item.title.bidiIsolate(),
                    style = MaterialTheme.typography.titleMedium.copy(
                        textDecoration = if (completed) TextDecoration.LineThrough else TextDecoration.None,
                    ),
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val subjectTitle = occurrence.subject?.name ?: "عمومی"
                    val timePrefix = occurrence.item.scheduledTime?.let { "${it.toPersianDigits()} · " }.orEmpty()
                    val hourlySuffix = occurrence.item.recurrence?.intervalHours?.let { " · هر ${it.toPersianDigits()} ساعت" }.orEmpty()
                    if (occurrence.item.priority != TaskPriority.P4) {
                        Icon(
                            imageVector = Icons.Rounded.Flag,
                            contentDescription = priorityLabel,
                            modifier = Modifier.size(13.dp),
                            tint = priorityColor,
                        )
                    }
                    Text(
                        text = "$timePrefix$subjectTitle · ${occurrence.item.estimatedMinutes.toPersianDuration()}$hourlySuffix",
                        style = MaterialTheme.typography.bodyMedium.tabular,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (occurrence.item.isRecurring) {
                        Icon(
                            imageVector = Icons.Rounded.Repeat,
                            contentDescription = "تکرارشونده",
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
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
    onOpenPomodoro: () -> Unit,
    onOpenAi: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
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
                    append(state.phaseTitle.toPersianDigits().bidiIsolate())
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
        if (state.isDemoMode) {
            AssistChip(
                onClick = { onIntent(TodayIntent.SetDemoMode(false)) },
                label = { Text("حالت دمو") },
            )
        }
        if (!state.isToday) {
            AssistChip(
                onClick = { onIntent(TodayIntent.JumpToToday) },
                label = { Text("امروز") },
            )
        }
        if (state.enablePrivateSync) {
            SyncStatusChip(
                status = state.sync,
                onSync = { onIntent(TodayIntent.SyncNow) },
                onOpenSettings = onOpenSettings,
            )
        }
        IconButton(onClick = onOpenPomodoro) {
            Icon(Icons.Rounded.Timer, contentDescription = "پومودورو")
        }
        IconButton(onClick = onOpenAi) {
            Icon(Icons.Rounded.AutoAwesome, contentDescription = "دستیار هوش مصنوعی")
        }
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
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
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
    val shape = PulseShapes.Chip
    val fg = when {
        chip.isSelected -> scheme.onPrimary
        chip.isRedDay -> scheme.error
        else -> scheme.onSurface
    }
    val accent = if (chip.isSelected) scheme.onPrimary else scheme.primary
    val dot = when {
        !chip.hasTasks -> Color.Transparent
        chip.completion >= 1f -> accent
        chip.completion > 0f -> accent.copy(alpha = 0.45f)
        else -> (if (chip.isSelected) scheme.onPrimary else scheme.outline).copy(alpha = 0.4f)
    }
    val status = when {
        !chip.hasTasks -> "بدون وظیفه"
        chip.completion >= 1f -> "کامل"
        chip.completion > 0f -> "${(chip.completion * 100).toInt().toPersianDigits()}٪ انجام‌شده"
        else -> "شروع‌نشده"
    }
    val desc = buildString {
        append(chip.dayOfMonth)
        append("، ")
        append(status)
        if (chip.isToday) append("، امروز")
        chip.holidayTitle?.let { append("، "); append(it) }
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

/** G6: ZedSecure-style StatusPill showing sync state with pulsing indicator dot. */
@Composable
private fun SyncStatusChip(
    status: SyncStatus,
    onSync: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val now by produceState(System.currentTimeMillis(), status.lastSyncAt) {
        while (true) {
            value = System.currentTimeMillis()
            delay(30_000L)
        }
    }
    val phase = status.phase
    val ago = if (status.lastSyncAt > 0L) relativeSyncLabel(status.lastSyncAt, now) else null
    val (label, desc, dotColor) = when {
        !status.isLoggedIn ->
            Triple("آفلاین", "به سرور متصل نیست؛ برای ورود به تنظیمات برو", cs.outline)
        phase is SyncPhase.Syncing ->
            Triple("همگام‌سازی", "در حال همگام‌سازی", cs.tertiary)
        phase is SyncPhase.Failed ->
            Triple("خطا", "همگام‌سازی ناموفق بود؛ برای تلاش دوباره بزن", cs.error)
        ago != null ->
            Triple(ago, "آخرین همگام‌سازی: $ago؛ برای همگام‌سازی دوباره بزن", cs.primary)
        else ->
            Triple("همگام‌سازی", "هنوز همگام‌سازی نشده؛ برای همگام‌سازی بزن", cs.secondary)
    }
    StatusPill(
        label = label,
        dotColor = dotColor,
        pulsing = phase is SyncPhase.Syncing,
        accessibilityLabel = desc,
        enabled = phase !is SyncPhase.Syncing,
        onClick = if (status.isLoggedIn) onSync else onOpenSettings,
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

@Composable
private fun CalendarEventsTodayBanner(
    events: List<com.pulse.domain.model.ExternalCalendarEvent>,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    val zone = remember { java.time.ZoneId.systemDefault() }
    val timeFmt = remember { java.time.format.DateTimeFormatter.ofPattern("HH:mm") }

    Surface(
        onClick = { expanded = !expanded },
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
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
                        imageVector = Icons.Rounded.CalendarMonth,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                    Text(
                        text = "رویدادهای تقویم • ${events.size.toPersianDigits()} رویداد",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                )
            }
            if (expanded) {
                events.forEach { ev ->
                    val timeLabel = if (ev.isAllDay) {
                        "تمام روز"
                    } else {
                        val s = java.time.Instant.ofEpochMilli(ev.startEpochMillis).atZone(zone).toLocalTime().format(timeFmt)
                        val e = java.time.Instant.ofEpochMilli(ev.endEpochMillis).atZone(zone).toLocalTime().format(timeFmt)
                        "${s.toPersianDigits()} – ${e.toPersianDigits()}"
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = ev.title.bidiIsolate(),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = timeLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f),
                        )
                    }
                }
            }
        }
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
): Modifier = Modifier
