package com.pulse.ui.designsystem

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.unit.dp
import com.pulse.domain.text.toPersianDigits
import kotlin.math.roundToInt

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
    val dockSpring = spring<Float>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = 520f,
    )
    val slideFraction by animateFloatAsState(
        targetValue = if (visible) 0f else 1f,
        animationSpec = dockSpring,
        label = "dockSlide",
    )
    val scheme = MaterialTheme.colorScheme

    Surface(
        modifier = modifier
            .height(64.dp)
            .graphicsLayer {
                translationY = slideFraction * 200f
                alpha = 1f - slideFraction
            },
        shape = RoundedCornerShape(32.dp),
        color = scheme.surfaceContainerHigh,
        tonalElevation = 4.dp,
        shadowElevation = 6.dp,
        border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.28f)),
    ) {
        Row(
            modifier = Modifier
                .padding(horizontal = 10.dp)
                .selectableGroup(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            destinations.forEachIndexed { index, dest ->
                val isSelected = index == currentIndex
                // Single spring progress keeps color, width, spacing, and opacity in exact lockstep
                // without creating/destroying Text compositions during tab switches.
                val progress by animateFloatAsState(
                    targetValue = if (isSelected) 1f else 0f,
                    animationSpec = dockSpring,
                    label = "tabProgress",
                )
                val pillColor = lerp(Color.Transparent, scheme.primary, progress)
                val contentColor = lerp(scheme.onSurfaceVariant, scheme.onPrimary, progress)
                val tabDesc = "${dest.label}، زبانه ${(index + 1).toPersianDigits()} از ${destinations.size.toPersianDigits()}"
                val pillShape = RoundedCornerShape(24.dp)

                CompositionLocalProvider(LocalContentColor provides contentColor) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .padding(horizontal = 2.dp)
                            .height(46.dp)
                            .clip(pillShape)
                            .background(pillColor, pillShape)
                            .selectable(
                                selected = isSelected,
                                role = Role.Tab,
                                onClick = {
                                    PulseHaptics.tap(view)
                                    onSelectIndex(index)
                                },
                            )
                            .clearAndSetSemantics {
                                role = Role.Tab
                                selected = isSelected
                                contentDescription = tabDesc
                            }
                            .padding(horizontal = (11f + 3f * progress).dp),
                    ) {
                        Box(modifier = Modifier.size(24.dp), contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = dest.icon,
                                contentDescription = null,
                                modifier = Modifier.size(22.dp),
                            )
                        }

                        if (progress > 0.005f || isSelected) {
                            Spacer(Modifier.width((6f * progress).dp))
                        }

                        Text(
                            text = dest.label,
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier
                                .layout { measurable, constraints ->
                                    val placeable = measurable.measure(constraints.copy(minWidth = 0))
                                    val w = (placeable.width * progress).roundToInt().coerceAtLeast(0)
                                    layout(w, placeable.height) {
                                        if (w > 0) {
                                            placeable.placeRelative(0, 0)
                                        }
                                    }
                                }
                                .graphicsLayer { alpha = progress }
                                .padding(end = 2.dp),
                        )
                    }
                }
            }
        }
    }
}
