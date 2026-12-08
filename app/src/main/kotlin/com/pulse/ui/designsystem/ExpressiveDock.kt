package com.pulse.ui.designsystem

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.unit.dp
import com.pulse.domain.text.toPersianDigits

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
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "dockSlide",
    )
    val pillEase = tween<Float>(durationMillis = 240, easing = FastOutSlowInEasing)
    val pillSizeEase = tween<androidx.compose.ui.unit.IntSize>(durationMillis = 240, easing = FastOutSlowInEasing)
    val pillColorSpec = tween<Color>(durationMillis = 240, easing = FastOutSlowInEasing)
    val pillPaddingSpec = tween<androidx.compose.ui.unit.Dp>(durationMillis = 240, easing = FastOutSlowInEasing)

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
            modifier = Modifier
                .padding(horizontal = 10.dp)
                .selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            destinations.forEachIndexed { index, dest ->
                val isSelected = index == currentIndex
                val pillShape = RoundedCornerShape(24.dp)
                val pillColor by animateColorAsState(
                    targetValue = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                    animationSpec = pillColorSpec,
                    label = "pillColor",
                )
                val contentColor by animateColorAsState(
                    targetValue = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    animationSpec = pillColorSpec,
                    label = "contentColor",
                )
                val horizontalPadding by animateDpAsState(
                    targetValue = if (isSelected) 14.dp else 11.dp,
                    animationSpec = pillPaddingSpec,
                    label = "pillPad",
                )
                val tabDesc = "${dest.label}، زبانه ${(index + 1).toPersianDigits()} از ${destinations.size.toPersianDigits()}"

                Surface(
                    shape = pillShape,
                    color = pillColor,
                    contentColor = contentColor,
                    modifier = Modifier
                        .height(46.dp)
                        .clip(pillShape)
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
                        },
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(if (isSelected) 6.dp else 0.dp),
                        modifier = Modifier.padding(horizontal = horizontalPadding),
                    ) {
                        Box(modifier = Modifier.size(24.dp), contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = dest.icon,
                                contentDescription = null,
                                modifier = Modifier.size(22.dp),
                            )
                        }

                        AnimatedVisibility(
                            visible = isSelected,
                            enter = expandHorizontally(pillSizeEase, expandFrom = Alignment.Start) + fadeIn(pillEase),
                            exit = shrinkHorizontally(pillSizeEase, shrinkTowards = Alignment.Start) + fadeOut(tween(160, easing = FastOutSlowInEasing)),
                        ) {
                            Text(
                                text = dest.label,
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(end = 2.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
