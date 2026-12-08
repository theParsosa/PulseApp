package com.pulse.feature.today

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pulse.domain.text.bidiIsolate
import com.pulse.domain.text.toPersianDigits
import com.pulse.ui.designsystem.RollingCounter
import com.pulse.ui.designsystem.springClick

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
    val progress = if (timer.totalSeconds <= 0) 0f
    else ((timer.totalSeconds - timer.remainingSeconds).toFloat() / timer.totalSeconds).coerceIn(0f, 1f)
    val mins = timer.remainingSeconds / 60
    val secs = timer.remainingSeconds % 60
    val timeText = "${mins.toString().padStart(2, '0').toPersianDigits()}:${secs.toString().padStart(2, '0').toPersianDigits()}"

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("تایمر تمرکز") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "بازگشت")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = timer.taskTitle.ifBlank { "جلسه مطالعه" }.bidiIsolate(),
                style = MaterialTheme.typography.headlineSmall,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = timer.subject.bidiIsolate(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(Modifier.height(32.dp))
            with(sharedScope) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.sharedElement(
                        rememberSharedContentState(key = "task-icon-$taskId"),
                        animatedVisibilityScope = animatedScope,
                    ),
                ) {
                    CircularWavyProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.size(220.dp),
                    )
                    RollingCounter(
                        text = timeText,
                        style = MaterialTheme.typography.displaySmall,
                    )
                }
            }

            Spacer(Modifier.height(36.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                FilledTonalButton(
                    onClick = { viewModel.onIntent(TodayIntent.TogglePauseTimer) },
                    modifier = Modifier.springClick { viewModel.onIntent(TodayIntent.TogglePauseTimer) },
                ) {
                    Icon(if (timer.isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause, contentDescription = null)
                    Text(if (timer.isPaused) " ادامه" else " توقف")
                }

                FilledTonalButton(
                    onClick = { viewModel.onIntent(TodayIntent.Add5MinTimer) },
                    modifier = Modifier.springClick { viewModel.onIntent(TodayIntent.Add5MinTimer) },
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Text(" ۵ دقیقه")
                }

                Button(
                    onClick = {
                        viewModel.onIntent(TodayIntent.FinishTimer)
                        onBack()
                    },
                    modifier = Modifier.springClick {
                        viewModel.onIntent(TodayIntent.FinishTimer)
                        onBack()
                    },
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null)
                    Text(" پایان و ثبت")
                }
            }
        }
    }
}
