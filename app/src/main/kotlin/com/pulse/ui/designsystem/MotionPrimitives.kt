package com.pulse.ui.designsystem

import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ripple
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

object PulseHaptics {
    fun tap(view: View) {
        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
    }

    fun swipeThreshold(view: View) {
        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
    }

    fun floorCelebration(view: View) {
        view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
    }
}

/**
 * Clickable with a springy press-scale and a tap haptic.
 *
 * Built on [clickable] so it:
 *  - exposes click semantics ([Role.Button] by default) to TalkBack / switch access,
 *  - only reports "pressed" after the tap timeout inside scrollable parents, so
 *    scrolling a list no longer scales rows or buzzes the haptic,
 *  - fires the haptic on a confirmed click, not on every touch-down.
 *
 * Do NOT stack this on a Material `Button`/`Card(onClick)` — those are already clickable.
 */
fun Modifier.springClick(
    enabled: Boolean = true,
    role: Role? = Role.Button,
    onClickLabel: String? = null,
    onClick: () -> Unit,
): Modifier = composed {
    val view = LocalView.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.94f else 1f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "springClickScale",
    )

    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(
            interactionSource = interactionSource,
            indication = ripple(),
            enabled = enabled,
            onClickLabel = onClickLabel,
            role = role,
        ) {
            PulseHaptics.tap(view)
            onClick()
        }
}

fun Modifier.reveal(index: Int): Modifier = composed {
    val calm = LocalCalmMotion.current
    val capped = index.coerceAtMost(8)
    var revealed by rememberSaveable { mutableStateOf(calm) }
    val progress = remember { Animatable(if (revealed) 1f else 0f) }
    val offsetPx = with(LocalDensity.current) { 28.dp.toPx() }
    val spec = MaterialTheme.motionScheme.slowSpatialSpec<Float>()

    LaunchedEffect(Unit) {
        if (!revealed) {
            delay(capped * 45L)
            progress.animateTo(1f, spec)
            revealed = true
        }
    }

    this.graphicsLayer {
        val p = progress.value
        alpha = p
        translationY = (1f - p) * offsetPx
    }
}
