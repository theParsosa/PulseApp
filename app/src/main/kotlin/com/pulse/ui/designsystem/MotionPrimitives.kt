package com.pulse.ui.designsystem

import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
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

fun Modifier.springClick(
    enabled: Boolean = true,
    onClick: () -> Unit,
): Modifier = composed {
    val view = LocalView.current
    var pressed by remember { mutableStateOf(false) }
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
        .pointerInput(enabled) {
            if (!enabled) return@pointerInput
            detectTapGestures(
                onPress = {
                    pressed = true
                    PulseHaptics.tap(view)
                    try {
                        awaitRelease()
                    } finally {
                        pressed = false
                    }
                },
                onTap = { onClick() },
            )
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
