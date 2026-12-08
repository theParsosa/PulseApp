package com.pulse.ui.designsystem

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp

data class DockDestination(
    val route: String,
    val label: String,
    val icon: ImageVector,
)

@Composable
fun ExpressiveDock(
    destinations: List<DockDestination>,
    currentIndex: Int,
    visible: Boolean,
    onSelectIndex: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val slideFraction by animateFloatAsState(
        targetValue = if (visible) 0f else 1f,
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "dockSlide",
    )
    val spatial = MaterialTheme.motionScheme.fastSpatialSpec<androidx.compose.ui.unit.IntSize>()
    val fadeSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()

    Surface(
        modifier = modifier
            .height(64.dp)
            .graphicsLayer {
                translationY = slideFraction * 200f
                alpha = 1f - slideFraction
            },
        shape = RoundedCornerShape(32.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 8.dp,
        shadowElevation = 10.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            destinations.forEachIndexed { index, dest ->
                val selected = index == currentIndex
                val iconScale = remember { Animatable(1f) }
                val spec = MaterialTheme.motionScheme.fastSpatialSpec<Float>()

                LaunchedEffect(selected) {
                    if (selected) {
                        iconScale.snapTo(0.76f)
                        iconScale.animateTo(1f, spec)
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    FilledIconToggleButton(
                        checked = selected,
                        onCheckedChange = {
                            PulseHaptics.tap(view)
                            onSelectIndex(index)
                        },
                        modifier = Modifier.size(46.dp),
                        shapes = IconButtonDefaults.toggleableShapes(),
                    ) {
                        Icon(
                            imageVector = dest.icon,
                            contentDescription = dest.label,
                            modifier = Modifier
                                .size(22.dp)
                                .graphicsLayer {
                                    scaleX = iconScale.value
                                    scaleY = iconScale.value
                                },
                        )
                    }

                    AnimatedVisibility(
                        visible = selected,
                        enter = expandHorizontally(spatial) + fadeIn(fadeSpec),
                        exit = shrinkHorizontally(spatial) + fadeOut(fadeSpec),
                    ) {
                        Text(
                            text = dest.label,
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(start = 2.dp, end = 8.dp),
                        )
                    }
                }
            }
        }
    }
}
