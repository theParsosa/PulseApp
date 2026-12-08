package com.pulse.feature.today

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.foundation.layout.width
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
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
import com.pulse.ui.designsystem.RollingCounter

/** Shared-element key linking a Today play button to the focus ring. */
internal fun focusSharedKey(taskId: Int): String = "focus-$taskId"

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
    val timer = state.timer
    var showFinishConfirm by remember { mutableStateOf(false) }
    val progress = if (timer.totalSeconds <= 0) 0f
    else ((timer.totalSeconds - timer.remainingSeconds).toFloat() / timer.totalSeconds).coerceIn(0f, 1f)
    val mins = timer.remainingSeconds / 60
    val secs = timer.remainingSeconds % 60
    val timeText = "${mins.toString().padStart(2, '0').toPersianDigits()}:${secs.toString().padStart(2, '0').toPersianDigits()}"
    val ringDesc = "زمان باقی‌مانده ${mins.toPersianDigits()} دقیقه و ${secs.toPersianDigits()} ثانیه" +
        if (timer.isPaused) "، متوقف" else ""

    ImmersiveFocusWindow()
    BackHandler(onBack = onBack)

    val scheme = MaterialTheme.colorScheme
    val ringStroke = with(LocalDensity.current) { Stroke(width = 12.dp.toPx(), cap = StrokeCap.Round) }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = scheme.background,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(scheme.primaryContainer.copy(alpha = 0.45f), scheme.surface, scheme.surface),
                    ),
                )
                .safeDrawingPadding(),
        ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(8.dp),
        ) {
            Icon(Icons.Rounded.Close, contentDescription = "بستن تایمر")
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

            Spacer(Modifier.height(40.dp))
            with(sharedScope) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .sharedElement(
                            rememberSharedContentState(key = focusSharedKey(taskId)),
                            animatedVisibilityScope = animatedScope,
                        )
                        .fillMaxWidth(0.78f)
                        .widthIn(max = 340.dp)
                        .aspectRatio(1f)
                        .semantics(mergeDescendants = true) {
                            contentDescription = ringDesc
                            progressBarRangeInfo = ProgressBarRangeInfo(progress, 0f..1f)
                        },
                ) {
                    CircularWavyProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.fillMaxSize(),
                        stroke = ringStroke,
                        trackStroke = ringStroke,
                        wavelength = 38.dp,
                        waveSpeed = if (timer.isPaused) 0.dp else 16.dp,
                    )
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        RollingCounter(
                            text = timeText,
                            style = MaterialTheme.typography.displayLarge,
                        )
                        if (timer.isPaused) {
                            Text(
                                text = "متوقف شده",
                                style = MaterialTheme.typography.labelLarge,
                                color = scheme.tertiary,
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(48.dp))
            val actionPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilledTonalButton(
                    onClick = { viewModel.onIntent(TodayIntent.Add5MinTimer) },
                    contentPadding = actionPadding,
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                    Text("۵ دقیقه", maxLines = 1, softWrap = false)
                }
                FilledIconButton(
                    onClick = { viewModel.onIntent(TodayIntent.TogglePauseTimer) },
                    modifier = Modifier.size(72.dp),
                ) {
                    Icon(
                        imageVector = if (timer.isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                        contentDescription = if (timer.isPaused) "ادامه" else "توقف",
                        modifier = Modifier.size(36.dp),
                    )
                }
                Button(
                    onClick = {
                        if (timer.isRunning && timer.remainingSeconds > 60) {
                            showFinishConfirm = true
                        } else {
                            viewModel.onIntent(TodayIntent.FinishTimer)
                            onBack()
                        }
                    },
                    contentPadding = actionPadding,
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null)
                    Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                    Text("پایان و ثبت", maxLines = 1, softWrap = false)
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
