package com.pulse.ui.designsystem

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilledIconToggleButton
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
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
    currentRoute: String,
    visible: Boolean,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val slideFraction by animateFloatAsState(
        targetValue = if (visible) 0f else 1f,
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "dockSlide",
    )

    HorizontalFloatingToolbar(
        expanded = true,
        modifier = modifier.graphicsLayer {
            translationY = slideFraction * 180f
            alpha = 1f - slideFraction
        },
        colors = FloatingToolbarDefaults.vibrantFloatingToolbarColors(
            toolbarContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 4.dp),
        ) {
            destinations.forEach { dest ->
                val selected = dest.route == currentRoute
                val iconScale = remember { Animatable(1f) }
                val spec = MaterialTheme.motionScheme.fastSpatialSpec<Float>()

                LaunchedEffect(selected) {
                    if (selected) {
                        iconScale.snapTo(0.7f)
                        iconScale.animateTo(1f, spec)
                    }
                }

                FilledIconToggleButton(
                    checked = selected,
                    onCheckedChange = {
                        PulseHaptics.tap(view)
                        onSelect(dest.route)
                    },
                    shapes = IconButtonDefaults.toggleableShapes(),
                ) {
                    Icon(
                        imageVector = dest.icon,
                        contentDescription = dest.label,
                        modifier = Modifier.graphicsLayer {
                            scaleX = iconScale.value
                            scaleY = iconScale.value
                        },
                    )
                }
                if (selected) {
                    Text(
                        text = dest.label,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(end = 6.dp),
                    )
                }
            }
        }
    }
}
