package com.pulse.feature.today

import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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

@Composable
fun TodayRoute(
    viewModel: TodayViewModel,
    sharedScope: SharedTransitionScope,
    animatedScope: AnimatedContentScope,
    onOpenTimer: (Int) -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val view = LocalView.current

    LaunchedEffect(Unit) {
        viewModel.effects.collect { effect ->
            when (effect) {
                TodayEffect.PlayFloorCelebrationHaptic -> PulseHaptics.floorCelebration(view)
                is TodayEffect.OpenTimer -> onOpenTimer(effect.taskId)
                is TodayEffect.ShowMessage -> onShowMessage(effect.text)
                is TodayEffect.ShowError -> onShowMessage(effect.error.userMessageFa)
            }
        }
    }

    TodayScreen(
        state = state,
        sharedScope = sharedScope,
        animatedScope = animatedScope,
        onIntent = viewModel::onIntent,
    )
}

@Composable
fun TodayScreen(
    state: TodayUiState,
    sharedScope: SharedTransitionScope,
    animatedScope: AnimatedContentScope,
    onIntent: (TodayIntent) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "hero") {
            TodayHeroCard(state = state, onIntent = onIntent)
        }

        itemsIndexed(
            items = state.tasks,
            key = { _, task -> task.id },
        ) { index, task ->
            val done = state.progressMap[task.id]?.completed == true
            SwipeRow(
                modifier = Modifier
                    .animateItem()
                    .reveal(index),
                onSwipeRight = { onIntent(TodayIntent.ToggleTask(task.id, !done)) },
                onSwipeLeft = { onIntent(TodayIntent.MoveTaskTomorrow(task)) },
            ) {
                TaskRowCard(
                    task = task,
                    completed = done,
                    sharedScope = sharedScope,
                    animatedScope = animatedScope,
                    onClick = { onIntent(TodayIntent.StartFocus(task)) },
                    onToggleDone = { onIntent(TodayIntent.ToggleTask(task.id, !done)) },
                )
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
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = bgColor),
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = state.jalaliHeader,
                        style = MaterialTheme.typography.titleLarge,
                    )
                    val dayText = state.dayNumber?.let { "روز ${it.toPersianDigits()} · ${state.phaseTitle.bidiIsolate()}" }
                        ?: "برنامه امروز"
                    Text(
                        text = dayText,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IconButton(onClick = { onIntent(TodayIntent.SyncNow) }) {
                        Icon(Icons.Rounded.Sync, contentDescription = "همگام‌سازی")
                    }
                    MorphBlob(
                        from = MaterialShapes.Gem,
                        to = if (state.isFloorComplete) MaterialShapes.Clover4Leaf else MaterialShapes.Sunny,
                        active = state.isFloorComplete,
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
                        modifier = Modifier.size(48.dp),
                    ) {
                        if (state.timer.isRunning) {
                            CircularWavyProgressIndicator(modifier = Modifier.size(26.dp))
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }
            }

            if (state.examBanner != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = state.examBanner,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                )
            }

            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RollingCounter(
                    text = "${state.completedMinutes.toPersianDigits()} از ${state.totalMinutes.toPersianDigits()} دقیقه",
                    style = MaterialTheme.typography.titleMedium,
                )
                FilterChip(
                    selected = state.floorShieldOnly,
                    onClick = { onIntent(TodayIntent.ToggleFloorShield) },
                    label = { Text(if (state.floorShieldOnly) "سپر کف فعال" else "فقط کفِ ضروری") },
                    leadingIcon = { Icon(Icons.Rounded.Shield, contentDescription = null, modifier = Modifier.size(16.dp)) },
                )
            }

            Spacer(Modifier.height(10.dp))
            LinearWavyProgressIndicator(
                progress = { state.progressFraction },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun TaskRowCard(
    task: StudyTask,
    completed: Boolean,
    sharedScope: SharedTransitionScope,
    animatedScope: AnimatedContentScope,
    onClick: () -> Unit,
    onToggleDone: () -> Unit,
) {
    val tierLabel = when (task.tier) {
        StudyTier.FLOOR -> "کف ضروری"
        StudyTier.TARGET -> "هدف"
        StudyTier.STRETCH -> "کششی"
    }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .springClick(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        color = if (completed) {
            MaterialTheme.colorScheme.surfaceContainerLow
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        tonalElevation = if (completed) 0.dp else 2.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            with(sharedScope) {
                IconButton(
                    onClick = onToggleDone,
                    modifier = Modifier.sharedElement(
                        rememberSharedContentState(key = "task-icon-${task.id}"),
                        animatedVisibilityScope = animatedScope,
                    ),
                ) {
                    Icon(
                        imageVector = if (completed) Icons.Rounded.CheckCircle else Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = if (completed) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                    )
                }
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
        }
    }
}
