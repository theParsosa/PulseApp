package com.pulse.ui.designsystem

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.toPath

class MorphShape(
    private val morph: Morph,
    private val progress: Float,
) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val path = Path()
        val androidPath = morph.toPath(progress = progress.coerceIn(0f, 1f))
        val matrix = Matrix().apply { scale(size.width, size.height) }
        path.addPath(androidPath.asComposePath())
        path.transform(matrix)
        return Outline.Generic(path)
    }
}

@Composable
fun MorphBlob(
    from: RoundedPolygon,
    to: RoundedPolygon,
    active: Boolean,
    containerColor: Color,
    modifier: Modifier = Modifier,
    brush: Brush? = null,
    rotationDegrees: Float = 90f,
    content: @Composable BoxScope.() -> Unit = {},
) {
    val morph = remember(from, to) { Morph(from.normalized(), to.normalized()) }
    val progress by animateFloatAsState(
        targetValue = if (active) 1f else 0f,
        animationSpec = MaterialTheme.motionScheme.slowSpatialSpec(),
        label = "morphProgress",
    )
    val rotation by animateFloatAsState(
        targetValue = if (active) rotationDegrees else 0f,
        animationSpec = MaterialTheme.motionScheme.slowSpatialSpec(),
        label = "morphRotation",
    )
    val fillBrush = remember(brush, containerColor) { brush ?: SolidColor(containerColor) }

    Box(
        modifier = modifier
            .graphicsLayer { rotationZ = rotation }
            .clip(MorphShape(morph, progress))
            .background(fillBrush),
        contentAlignment = Alignment.Center,
    ) {
        Box(modifier = Modifier.graphicsLayer { rotationZ = -rotation }, content = content)
    }
}
