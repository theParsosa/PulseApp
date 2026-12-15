package com.pulse.ui.designsystem

import androidx.compose.animation.core.animate
import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.math.abs

/** Finger travel → row travel. 0.9 keeps the row under the finger without feeling heavy (G23). */
private const val DRAG_MULTIPLIER = 0.9f
private const val MAX_OVERSHOOT = 1.35f

/**
 * Accessibility actions mirroring the swipe gestures of the enclosing [SwipeRow].
 * The focusable node inside the row (e.g. the card surface) applies them via
 * [swipeRowActionsSemantics], so TalkBack users reach swipe-only actions (G21).
 */
val LocalSwipeRowActions = staticCompositionLocalOf<List<CustomAccessibilityAction>> { emptyList() }

/** Attach the enclosing [SwipeRow]'s actions to this (focusable) node. No-op outside a SwipeRow. */
@Composable
fun Modifier.swipeRowActionsSemantics(): Modifier {
    val actions = LocalSwipeRowActions.current
    return if (actions.isEmpty()) this else this.semantics { customActions = actions }
}

@Composable
fun SwipeRow(
    onSwipeRight: () -> Unit,
    onSwipeLeft: () -> Unit,
    modifier: Modifier = Modifier,
    rightActionLabel: String = "تکمیل",
    leftActionLabel: String = "انتقال",
    rightColor: Color = MaterialTheme.colorScheme.secondaryContainer,
    leftColor: Color = MaterialTheme.colorScheme.tertiaryContainer,
    rightIcon: ImageVector = Icons.Rounded.Check,
    leftIcon: ImageVector = Icons.Rounded.EventRepeat,
    shape: Shape = RoundedCornerShape(20.dp),
    content: @Composable () -> Unit,
) {
    val view = LocalView.current
    val thresholdPx = with(LocalDensity.current) { 88.dp.toPx() }
    val springSpec = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    val currentSwipeRight by rememberUpdatedState(onSwipeRight)
    val currentSwipeLeft by rememberUpdatedState(onSwipeLeft)

    // Single source of truth for the row offset. Read only in draw/layer lambdas → no
    // recomposition per drag frame (G22).
    var offsetPx by remember { mutableFloatStateOf(0f) }
    val haptic = remember { BooleanArray(1) } // [0] = threshold currently crossed

    val dragState = rememberDraggableState { delta ->
        val next = (offsetPx + delta * DRAG_MULTIPLIER)
            .coerceIn(-thresholdPx * MAX_OVERSHOOT, thresholdPx * MAX_OVERSHOOT)
        offsetPx = next
        val crossed = abs(next) >= thresholdPx
        if (crossed && !haptic[0]) PulseHaptics.swipeThreshold(view)
        haptic[0] = crossed
    }

    val actions = remember(rightActionLabel, leftActionLabel) {
        listOf(
            CustomAccessibilityAction(rightActionLabel) { currentSwipeRight(); true },
            CustomAccessibilityAction(leftActionLabel) { currentSwipeLeft(); true },
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .drawBehind {
                val o = offsetPx
                if (o != 0f) drawRect(if (o > 0f) rightColor else leftColor)
            },
    ) {
        // Absolute (not start/end) alignment: a right swipe reveals the physical left edge
        // in both LTR and RTL.
        Icon(
            imageVector = rightIcon,
            contentDescription = null,
            modifier = Modifier
                .align(AbsoluteAlignment.CenterLeft)
                .padding(horizontal = 24.dp)
                .graphicsLayer {
                    val f = (offsetPx / thresholdPx).coerceIn(0f, 1f)
                    alpha = f
                    val s = 0.4f + 0.6f * f
                    scaleX = s
                    scaleY = s
                    rotationZ = 45f * (1f - f)
                },
        )
        Icon(
            imageVector = leftIcon,
            contentDescription = null,
            modifier = Modifier
                .align(AbsoluteAlignment.CenterRight)
                .padding(horizontal = 24.dp)
                .graphicsLayer {
                    val f = (-offsetPx / thresholdPx).coerceIn(0f, 1f)
                    alpha = f
                    val s = 0.4f + 0.6f * f
                    scaleX = s
                    scaleY = s
                    rotationZ = -45f * (1f - f)
                },
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { translationX = offsetPx }
                .draggable(
                    state = dragState,
                    orientation = Orientation.Horizontal,
                    onDragStopped = {
                        val v = offsetPx
                        when {
                            v >= thresholdPx -> currentSwipeRight()
                            v <= -thresholdPx -> currentSwipeLeft()
                        }
                        haptic[0] = false
                        // Runs under the drag mutex: a new touch cancels the spring cleanly.
                        dragState.drag(MutatePriority.Default) {
                            animate(offsetPx, 0f, animationSpec = springSpec) { value, _ ->
                                offsetPx = value
                            }
                        }
                    },
                ),
        ) {
            CompositionLocalProvider(LocalSwipeRowActions provides actions) {
                content()
            }
        }
    }
}
