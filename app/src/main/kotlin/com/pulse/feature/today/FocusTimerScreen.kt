package com.pulse.feature.today

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.BackHandler
import com.pulse.system.FocusTimerService
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pulse.domain.text.bidiIsolate
import com.pulse.domain.text.toPersianDigits
import com.pulse.domain.text.toPersianSubject
import com.pulse.domain.text.toPersianTaskTitle
import com.pulse.system.PomodoroPhase
import com.pulse.ui.designsystem.CelebrationBurst
import com.pulse.ui.designsystem.MorphBlob
import com.pulse.ui.designsystem.PulseHaptics
import com.pulse.ui.designsystem.RollingCounter
import com.pulse.ui.designsystem.rememberExpressiveClock
import com.pulse.ui.designsystem.tabular
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/** Shared-element container key linking FocusTimerScreen to FocusMiniBar. */
internal fun focusSharedKey(taskId: Int): String = "focus-container-$taskId"

/** G10: immersive, full-bleed focus screen (no app bar, bars hidden, screen kept on). */
@Composable
fun FocusTimerScreen(
    taskId: Int,
    viewModel: TodayViewModel,
    sharedScope: SharedTransitionScope,
    animatedScope: AnimatedVisibilityScope,
    onBack: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val timer by FocusTimerService.timerState.collectAsStateWithLifecycle()
    var showFinishConfirm by remember { mutableStateOf(false) }
    var showCancelConfirm by remember { mutableStateOf(false) }
    var showCompletedSheet by remember { mutableStateOf(false) }
    var celebrateCount by remember { mutableIntStateOf(0) }
    var prevRemaining by remember(taskId) { mutableIntStateOf(timer.remainingSeconds) }
    LaunchedEffect(timer.remainingSeconds) {
        if (timer.remainingSeconds == 0 && prevRemaining > 0) {
            celebrateCount++
            showCompletedSheet = true
        }
        prevRemaining = timer.remainingSeconds
    }
    val clock = rememberExpressiveClock(timer.isRunning && !timer.isPaused)
    val playPauseCorner by animateDpAsState(
        targetValue = if (timer.isPaused) 36.dp else 22.dp,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "timerPlayPauseCorner",
    )
    val progress = if (timer.totalSeconds <= 0) 0f
    else ((timer.totalSeconds - timer.remainingSeconds).toFloat() / timer.totalSeconds).coerceIn(0f, 1f)
    val mins = timer.remainingSeconds / 60
    val secs = timer.remainingSeconds % 60
    val timeText = "${mins.toString().padStart(2, '0').toPersianDigits()}:${secs.toString().padStart(2, '0').toPersianDigits()}"
    val ringDesc = "زمان باقی‌مانده ${mins.toPersianDigits()} دقیقه و ${secs.toPersianDigits()} ثانیه" +
        if (timer.isPaused) "، متوقف" else ""

    ImmersiveFocusWindow()
    BackHandler(onBack = onBack)

    val view = LocalView.current
    val scheme = MaterialTheme.colorScheme
    val isBreakPhase = timer.isPomodoroMode && timer.pomodoroPhase != PomodoroPhase.WORK
    val accentColor by animateColorAsState(
        targetValue = if (isBreakPhase) scheme.secondary else scheme.primary,
        animationSpec = tween(420),
        label = "timerAccent",
    )
    val accentContainer by animateColorAsState(
        targetValue = if (isBreakPhase) scheme.secondaryContainer else scheme.primaryContainer,
        animationSpec = tween(420),
        label = "timerAccentContainer",
    )
    val onAccentContainer by animateColorAsState(
        targetValue = if (isBreakPhase) scheme.onSecondaryContainer else scheme.onPrimaryContainer,
        animationSpec = tween(420),
        label = "timerOnAccentContainer",
    )
    val auraSecondary by animateColorAsState(
        targetValue = if (isBreakPhase) scheme.primaryContainer else scheme.tertiaryContainer,
        animationSpec = tween(420),
        label = "timerAuraSecondary",
    )
    val ringStroke = with(LocalDensity.current) { Stroke(width = 12.dp.toPx(), cap = StrokeCap.Round) }

    // Modern vertical swipe-down gesture to morph cleanly into FocusMiniBar
    val dismissThresholdPx = with(LocalDensity.current) { 104.dp.toPx() }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    val crossedHaptic = remember { BooleanArray(1) }
    val dragSpring = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    val dragState = rememberDraggableState { delta ->
        val next = (dragOffsetY + delta * 0.85f).coerceIn(0f, dismissThresholdPx * 2.2f)
        dragOffsetY = next
        val crossed = next >= dismissThresholdPx
        if (crossed && !crossedHaptic[0]) PulseHaptics.swipeThreshold(view)
        crossedHaptic[0] = crossed
    }

    val dragFraction = (dragOffsetY / dismissThresholdPx).coerceIn(0f, 1f)
    val transitionExitProgress by animatedScope.transition.animateFloat(
        label = "timerCornerExit",
    ) { target ->
        if (target == EnterExitState.Visible) 0f else 1f
    }
    val visualRoundProgress = maxOf(dragFraction, transitionExitProgress)
    val surfaceCorner = (visualRoundProgress * 44f).dp
    val surfaceShape = RoundedCornerShape(surfaceCorner)

    val containerSharedMod = with(sharedScope) {
        Modifier.sharedBounds(
            sharedContentState = rememberSharedContentState(key = focusSharedKey(taskId)),
            animatedVisibilityScope = animatedScope,
            enter = fadeIn(),
            exit = fadeOut(),
            boundsTransform = { _, _ -> spring(dampingRatio = 0.86f, stiffness = 380f) },
            resizeMode = SharedTransitionScope.ResizeMode.scaleToBounds(ContentScale.Crop, Alignment.Center),
            clipInOverlayDuringTransition = OverlayClip(RoundedCornerShape(36.dp)),
        )
    }

    Surface(
        modifier = Modifier
            .then(containerSharedMod)
            .fillMaxSize()
            .graphicsLayer {
                translationY = dragOffsetY
                val s = 1f - dragFraction * 0.08f
                scaleX = s
                scaleY = s
                alpha = 1f - dragFraction * 0.16f
            }
            .clip(surfaceShape)
            .draggable(
                state = dragState,
                orientation = Orientation.Vertical,
                onDragStopped = { velocity ->
                    val shouldMinimize = dragOffsetY >= dismissThresholdPx || velocity > 700f
                    crossedHaptic[0] = false
                    if (shouldMinimize) {
                        PulseHaptics.tap(view)
                        onBack()
                    } else {
                        dragState.drag(MutatePriority.Default) {
                            animate(dragOffsetY, 0f, animationSpec = dragSpring) { value, _ ->
                                dragOffsetY = value
                            }
                        }
                    }
                },
            ),
        shape = surfaceShape,
        tonalElevation = (visualRoundProgress * 6f).dp,
        shadowElevation = (visualRoundProgress * 10f).dp,
        color = scheme.background,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(accentContainer.copy(alpha = 0.45f), scheme.surface, scheme.surface),
                    ),
                )
                .safeDrawingPadding(),
        ) {
        // Dynamic morphing pill handle: straight bar at rest -> bends downward into a chevron while pulled down
        val handleColor = lerp(scheme.onSurfaceVariant.copy(alpha = 0.34f), scheme.primary, dragFraction)
        val handlePath = remember { Path() }
        Canvas(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 12.dp)
                .size(width = 56.dp, height = 22.dp),
        ) {
            val bend = dragFraction * 7.5.dp.toPx()
            val inset = dragFraction * 5.dp.toPx()
            val startX = 6.dp.toPx() + inset
            val endX = size.width - 6.dp.toPx() - inset
            val centerX = size.width / 2f
            val baseY = size.height * 0.42f - bend * 0.4f
            handlePath.rewind()
            handlePath.moveTo(startX, baseY)
            handlePath.lineTo(centerX, baseY + bend)
            handlePath.lineTo(endX, baseY)
            drawPath(
                path = handlePath,
                color = handleColor,
                style = Stroke(
                    width = 4.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                ),
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = timer.taskTitle.ifBlank { "جلسه مطالعه" }.toPersianTaskTitle().bidiIsolate(),
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (timer.subject.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = timer.subject.toPersianSubject().bidiIsolate(),
                    style = MaterialTheme.typography.bodyLarge,
                    color = scheme.onSurfaceVariant,
                )
            }

            if (timer.isPomodoroMode) {
                Spacer(Modifier.height(14.dp))
                val phaseLabel = when (timer.pomodoroPhase) {
                    PomodoroPhase.WORK -> "تمرکز"
                    PomodoroPhase.SHORT_BREAK -> "استراحت کوتاه"
                    PomodoroPhase.LONG_BREAK -> "استراحت بلند"
                }
                Surface(
                    shape = CircleShape,
                    color = accentContainer,
                    contentColor = onAccentContainer,
                ) {
                    Text(
                        text = "دور ${timer.pomodoroRound.toPersianDigits()} از ${timer.pomodoroTotalRounds.toPersianDigits()} · $phaseLabel",
                        style = MaterialTheme.typography.labelLarge.tabular,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val totalRounds = timer.pomodoroTotalRounds.coerceAtLeast(1)
                    repeat(totalRounds) { idx ->
                        val roundNum = idx + 1
                        val isDone = roundNum < timer.pomodoroRound || (roundNum == timer.pomodoroRound && isBreakPhase)
                        val isCurrent = roundNum == timer.pomodoroRound && !isBreakPhase
                        val pillWidth by animateDpAsState(
                            targetValue = if (roundNum == timer.pomodoroRound) 28.dp else 16.dp,
                            animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                            label = "pomoRoundWidth_$roundNum",
                        )
                        val pillColor = when {
                            isCurrent || isDone -> accentColor
                            else -> scheme.outlineVariant.copy(alpha = 0.55f)
                        }
                        Box(
                            modifier = Modifier
                                .size(width = pillWidth, height = 7.dp)
                                .clip(CircleShape)
                                .background(pillColor),
                        )
                    }
                }
            }

            Spacer(Modifier.height(if (timer.isPomodoroMode) 26.dp else 40.dp))
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth(0.78f)
                    .widthIn(max = 340.dp)
                    .aspectRatio(1f)
                    .semantics(mergeDescendants = true) {
                        contentDescription = ringDesc
                        progressBarRangeInfo = ProgressBarRangeInfo(progress, 0f..1f)
                    },
            ) {
                    // Ambient gradient MorphBlob behind the wavy timer ring (rotates on GPU layer)
                    val auraBrush = remember(accentContainer, auraSecondary) {
                        Brush.linearGradient(
                            listOf(
                                accentContainer.copy(alpha = 0.55f),
                                auraSecondary.copy(alpha = 0.45f),
                            ),
                        )
                    }
                    MorphBlob(
                        from = MaterialShapes.Cookie12Sided,
                        to = MaterialShapes.SoftBurst,
                        active = !timer.isPaused,
                        containerColor = accentContainer.copy(alpha = 0.45f),
                        brush = auraBrush,
                        rotationDegrees = 18f,
                        modifier = Modifier
                            .fillMaxSize(0.84f)
                            .graphicsLayer { rotationZ = clock.value * 8f },
                    )
                    CircularWavyProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.fillMaxSize(),
                        color = accentColor,
                        trackColor = scheme.surfaceContainerHighest,
                        stroke = ringStroke,
                        trackStroke = ringStroke,
                        wavelength = 38.dp,
                        waveSpeed = if (timer.isPaused) 0.dp else 16.dp,
                    )
                    CelebrationBurst(
                        trigger = celebrateCount,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        RollingCounter(
                            text = timeText,
                            style = MaterialTheme.typography.displayLarge,
                        )
                        Spacer(Modifier.height(6.dp))
                        val endClockText = remember(timer.remainingSeconds / 15) {
                            val finishAt = LocalTime.now().plusSeconds(timer.remainingSeconds.toLong())
                            finishAt.format(DateTimeFormatter.ofPattern("HH:mm")).toPersianDigits()
                        }
                        if (timer.isPaused) {
                            Text(
                                text = "متوقف شده",
                                style = MaterialTheme.typography.labelLarge,
                                color = scheme.tertiary,
                            )
                        } else {
                            Surface(
                                shape = CircleShape,
                                color = scheme.surfaceContainerHigh.copy(alpha = 0.78f),
                            ) {
                                Text(
                                    text = "پایان در $endClockText",
                                    style = MaterialTheme.typography.labelMedium.tabular,
                                    color = scheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }
                }

            Spacer(Modifier.height(44.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (isBreakPhase) {
                    FilledTonalButton(
                        onClick = {
                            PulseHaptics.tap(view)
                            viewModel.onIntent(TodayIntent.SkipBreak)
                        },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        Icon(Icons.Rounded.SkipNext, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("رد کردن", maxLines = 1, softWrap = false)
                    }
                } else {
                    FilledTonalButton(
                        onClick = { viewModel.onIntent(TodayIntent.Add5MinTimer) },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("۵د", maxLines = 1, softWrap = false)
                    }
                }
                FilledIconButton(
                    onClick = { viewModel.onIntent(TodayIntent.TogglePauseTimer) },
                    shape = RoundedCornerShape(playPauseCorner),
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = accentColor,
                        contentColor = if (isBreakPhase) scheme.onSecondary else scheme.onPrimary,
                    ),
                    modifier = Modifier.size(72.dp),
                ) {
                    Icon(
                        imageVector = if (timer.isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                        contentDescription = if (timer.isPaused) "ادامه" else "توقف",
                        modifier = Modifier.size(36.dp),
                    )
                }
                FilledIconButton(
                    onClick = {
                        if (timer.isRunning && timer.remainingSeconds > 60) {
                            showFinishConfirm = true
                        } else {
                            viewModel.onIntent(TodayIntent.FinishTimer)
                            onBack()
                        }
                    },
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "پایان و ثبت",
                    )
                }
                FilledTonalIconButton(
                    onClick = {
                        PulseHaptics.tap(view)
                        showCancelConfirm = true
                    },
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = scheme.errorContainer.copy(alpha = 0.85f),
                        contentColor = scheme.onErrorContainer,
                    ),
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "لغو تایمر",
                    )
                }
            }

            Spacer(Modifier.height(20.dp))
            val noiseOptions = listOf(
                Triple("off", "بی‌صدا", Icons.AutoMirrored.Rounded.VolumeOff),
                Triple("rain", "باران", Icons.Rounded.WaterDrop),
                Triple("wind", "باد", Icons.Rounded.Air),
                Triple("brown", "قهوه‌ای", Icons.Rounded.GraphicEq),
                Triple("white", "سفید", Icons.Rounded.GraphicEq),
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                noiseOptions.forEach { (mode, label, icon) ->
                    val selected = state.ambientNoiseMode == mode
                    FilterChip(
                        selected = selected,
                        onClick = {
                            PulseHaptics.tap(view)
                            viewModel.onIntent(TodayIntent.SetAmbientNoise(mode))
                        },
                        leadingIcon = {
                            Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = {
                            Text(label, maxLines = 1, softWrap = false, style = MaterialTheme.typography.labelMedium)
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = accentContainer,
                            selectedLabelColor = onAccentContainer,
                            selectedLeadingIconColor = onAccentContainer,
                        ),
                    )
                }
            }
        }
        }
    }

    if (showFinishConfirm) {
        AlertDialog(
            onDismissRequest = { showFinishConfirm = false },
            title = { Text("پایان زودهنگام جلسه؟") },
            text = { Text("هنوز ${mins.toPersianDigits()} دقیقه از تایمر باقی مانده؛ مطمئنی می‌خواهی جلسه را پایان و ثبت کنی؟") },
            confirmButton = {
                Button(
                    onClick = {
                        showFinishConfirm = false
                        viewModel.onIntent(TodayIntent.FinishTimer)
                        onBack()
                    },
                ) { Text("پایان و ثبت") }
            },
            dismissButton = {
                TextButton(onClick = { showFinishConfirm = false }) { Text("ادامه جلسه") }
            },
        )
    }

    if (showCompletedSheet) {
        val completedMins = (timer.totalSeconds / 60).coerceAtLeast(1)
        AlertDialog(
            onDismissRequest = {
                showCompletedSheet = false
                onBack()
            },
            title = { Text("تمرکزت تموم شد") },
            text = {
                val titlePart = if (timer.taskTitle.isNotBlank()) " · ${timer.taskTitle.bidiIsolate()}" else ""
                Text("${completedMins.toPersianDigits()} دقیقه$titlePart\n\nاین جلسه در تاریخت ثبت شد.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showCompletedSheet = false
                        onBack()
                    },
                ) { Text("بستن") }
            },
        )
    }

    if (showCancelConfirm) {
        CancelFocusConfirmDialog(
            onDismiss = { showCancelConfirm = false },
            onConfirmCancel = {
                showCancelConfirm = false
                viewModel.onIntent(TodayIntent.CancelTimer)
                onBack()
            },
        )
    }
}

@Composable
fun CancelFocusConfirmDialog(
    onDismiss: () -> Unit,
    onConfirmCancel: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("لغو جلسه تمرکز؟") },
        text = { Text("با لغو تایمر، این جلسه ثبت نمی‌شود و طوری پاک می‌شود که انگار اصلاً شروع نشده است.") },
        confirmButton = {
            Button(
                onClick = onConfirmCancel,
                colors = ButtonDefaults.buttonColors(
                    containerColor = cs.error,
                    contentColor = cs.onError,
                ),
            ) {
                Text("لغو تایمر")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("ادامه") }
        },
    )
}

/** Hides system bars (swipe to peek) and keeps the screen on while the focus screen is shown. */
@Composable
private fun ImmersiveFocusWindow() {
    val view = LocalView.current
    DisposableEffect(view) {
        val window = view.context.findActivity()?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        view.keepScreenOn = true
        controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(WindowInsetsCompat.Type.systemBars())
        onDispose {
            view.keepScreenOn = false
            controller?.show(WindowInsetsCompat.Type.systemBars())
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
