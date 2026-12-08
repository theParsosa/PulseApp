package com.pulse.ui.designsystem

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.abs

@Composable
fun SwipeRow(
    onSwipeRight: () -> Unit,
    onSwipeLeft: () -> Unit,
    modifier: Modifier = Modifier,
    rightColor: Color = MaterialTheme.colorScheme.secondaryContainer,
    leftColor: Color = MaterialTheme.colorScheme.tertiaryContainer,
    rightIcon: ImageVector = Icons.Rounded.Check,
    leftIcon: ImageVector = Icons.Rounded.EventRepeat,
    content: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    val view = LocalView.current
    val thresholdPx = with(density) { 88.dp.toPx() }
    val offset = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val springSpec = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    var thresholdCrossed by remember { mutableStateOf(false) }
    val currentSwipeRight by androidx.compose.runtime.rememberUpdatedState(onSwipeRight)
    val currentSwipeLeft by androidx.compose.runtime.rememberUpdatedState(onSwipeLeft)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp)),
    ) {
        // Background action indicators driven solely by draw-phase fraction
        Row(
            modifier = Modifier
                .matchParentSize()
                .background(
                    when {
                        offset.value > 0f -> rightColor
                        offset.value < 0f -> leftColor
                        else -> Color.Transparent
                    }
                )
                .padding(horizontal = 24.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val rightFrac = (offset.value / thresholdPx).coerceIn(0f, 1f)
            val leftFrac = (-offset.value / thresholdPx).coerceIn(0f, 1f)

            Icon(
                imageVector = leftIcon,
                contentDescription = null,
                modifier = Modifier.graphicsLayer {
                    alpha = leftFrac
                    val s = 0.4f + 0.6f * leftFrac
                    scaleX = s
                    scaleY = s
                    rotationZ = -45f * (1f - leftFrac)
                },
            )
            Icon(
                imageVector = rightIcon,
                contentDescription = null,
                modifier = Modifier.graphicsLayer {
                    alpha = rightFrac
                    val s = 0.4f + 0.6f * rightFrac
                    scaleX = s
                    scaleY = s
                    rotationZ = 45f * (1f - rightFrac)
                },
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { translationX = offset.value }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            scope.launch {
                                val v = offset.value
                                when {
                                    v >= thresholdPx -> currentSwipeRight()
                                    v <= -thresholdPx -> currentSwipeLeft()
                                }
                                thresholdCrossed = false
                                offset.animateTo(0f, springSpec)
                            }
                        },
                        onDragCancel = {
                            scope.launch {
                                thresholdCrossed = false
                                offset.animateTo(0f, springSpec)
                            }
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            scope.launch {
                                val next = offset.value + dragAmount * 0.65f
                                val clamped = next.coerceIn(-thresholdPx * 1.35f, thresholdPx * 1.35f)
                                offset.snapTo(clamped)
                                val crossed = abs(clamped) >= thresholdPx
                                if (crossed && !thresholdCrossed) {
                                    thresholdCrossed = true
                                    PulseHaptics.swipeThreshold(view)
                                } else if (!crossed) {
                                    thresholdCrossed = false
                                }
                            }
                        },
                    )
                },
        ) {
            content()
        }
    }
}
