package com.pulse.ui.designsystem

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.HoverInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.toPath
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val SegmentGap = 2.dp
private val SegmentOuter = 24.dp
private val SegmentInner = 6.dp
private val PressedRadius = 22.dp
private val HoveredRadius = 12.dp
private const val DisabledAlpha = 0.38f

private const val InteractionIdle = 0
private const val InteractionHovered = 1
private const val InteractionPressed = 2

/**
 * Draws a subtle organic [RoundedPolygon] watermark bleeding off the edge of a card or header.
 * Geometry and tint are cached across frames via [drawWithCache].
 */
fun Modifier.expressiveMotif(
    shape: RoundedPolygon,
    color: Color,
    size: Dp = 156.dp,
    rotation: Float = 16f,
    enabled: Boolean = true,
    alpha: Float = 0.10f,
    bleedX: Dp = 28.dp,
    bleedY: Dp = 30.dp,
    topAligned: Boolean = false,
    rotationProvider: (() -> Float)? = null,
): Modifier = if (!enabled) this else drawWithCache {
    val px = size.toPx()
    val normalized = shape.normalized()
    val path = Morph(normalized, normalized).toPath(0f).asComposePath().apply {
        transform(Matrix().apply { scale(px, px) })
    }
    val bounds = path.getBounds()
    val bx = bleedX.toPx()
    val by = bleedY.toPx()
    val tint = color.copy(alpha = color.alpha * alpha)
    onDrawBehind {
        val rtl = layoutDirection == LayoutDirection.Rtl
        val cx = if (rtl) px / 2f - bx else this.size.width - px / 2f + bx
        val cy = if (topAligned) px / 2f - by else this.size.height - px / 2f + by
        val deg = rotationProvider?.invoke() ?: rotation
        translate(cx - bounds.center.x, cy - bounds.center.y) {
            rotate(if (rtl) -deg else deg, pivot = bounds.center) {
                drawPath(path, tint)
            }
        }
    }
}

/**
 * Particle burst on Canvas triggered whenever [trigger] increments (e.g., Floor goal reached).
 */
@Composable
fun CelebrationBurst(
    trigger: Int,
    modifier: Modifier = Modifier,
) {
    val calm = LocalCalmMotion.current
    val cs = MaterialTheme.colorScheme
    val colors = listOf(cs.primary, cs.tertiary, cs.secondary, cs.tertiaryContainer, cs.secondaryContainer)
    val progress = remember { Animatable(1f) }

    LaunchedEffect(trigger, calm) {
        if (trigger == 0 || calm) {
            progress.snapTo(1f)
            return@LaunchedEffect
        }
        progress.snapTo(0f)
        progress.animateTo(1f, tween(900, easing = FastOutSlowInEasing))
    }

    Canvas(modifier = modifier) {
        val p = progress.value
        if (p >= 1f) return@Canvas
        val bit = 4.5.dp.toPx()
        val reach = size.minDimension * 0.92f
        val count = 16
        for (i in 0 until count) {
            val a = i * (2f * PI.toFloat() / count) + 0.35f
            val d = size.minDimension * 0.42f + reach * p
            val pos = Offset(center.x + cos(a) * d, center.y + sin(a) * d)
            val color = colors[i % colors.size].copy(alpha = (1f - p).coerceIn(0f, 1f))
            val s = bit * (1f - p * 0.35f)
            if (i % 2 == 0) {
                drawCircle(color, s, pos)
            } else {
                drawRoundRect(color, pos - Offset(s, s), Size(s * 2f, s * 2f), CornerRadius(s * 0.6f))
            }
        }
    }
}

/**
 * Continuous frame-synced clock in seconds for smooth GPU-driven ambient rotation.
 */
@Composable
fun rememberExpressiveClock(running: Boolean): State<Float> {
    val calm = LocalCalmMotion.current
    val time = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(running, calm) {
        if (!running || calm) return@LaunchedEffect
        val base = time.floatValue
        var start = -1L
        while (true) {
            withInfiniteAnimationFrameNanos { now ->
                if (start < 0L) start = now
                time.floatValue = base + (now - start) / 1_000_000_000f
            }
        }
    }
    return time
}

/**
 * Compact M3 Expressive status pill with an animated dot (ZedSecure HomeChrome pattern).
 */
@Composable
fun StatusPill(
    label: String,
    dotColor: Color,
    pulsing: Boolean,
    accessibilityLabel: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val calm = LocalCalmMotion.current
    val cs = MaterialTheme.colorScheme
    val animatedDot by animateColorAsState(
        targetValue = dotColor,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "status-pill-dot",
    )
    val pulseScale = if (pulsing && !calm) {
        rememberInfiniteTransition(label = "status-pill-pulse").animateFloat(
            initialValue = 1f,
            targetValue = 1.65f,
            animationSpec = infiniteRepeatable(tween(520), RepeatMode.Reverse),
            label = "status-pill-scale",
        )
    } else {
        remember { mutableFloatStateOf(1f) }
    }

    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        color = cs.surfaceContainerHigh,
        modifier = modifier.semantics {
            contentDescription = accessibilityLabel
            liveRegion = LiveRegionMode.Polite
        },
    ) {
        Row(
            modifier = Modifier.padding(start = 11.dp, end = 13.dp, top = 7.dp, bottom = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .graphicsLayer {
                        val s = pulseScale.value
                        scaleX = s
                        scaleY = s
                    }
                    .clip(CircleShape)
                    .background(animatedDot),
            )
            Spacer(Modifier.width(7.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = cs.onSurface,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.clearAndSetSemantics {},
            )
        }
    }
}

private val HeroMarkShapes = listOf(
    MaterialShapes.Cookie12Sided,
    MaterialShapes.Clover8Leaf,
    MaterialShapes.SoftBurst,
    MaterialShapes.Flower,
    MaterialShapes.Sunny,
    MaterialShapes.Cookie9Sided,
    MaterialShapes.Puffy,
)

/**
 * Large expressive hero header with subtle top-end watermark and an interactive morphing emblem.
 */
@Composable
fun ExpressiveHeroHeader(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    backContentDescription: String = "بازگشت",
    emblemIcon: ImageVector = Icons.Rounded.AutoAwesome,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val calm = LocalCalmMotion.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()

    var shapeIndex by rememberSaveable { mutableIntStateOf(0) }
    val spin = remember { Animatable(if (calm) 0f else -42f) }
    LaunchedEffect(calm) {
        if (!calm) {
            spin.animateTo(0f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessLow))
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .expressiveMotif(
                shape = MaterialShapes.Cookie9Sided,
                color = cs.primary,
                size = 210.dp,
                rotation = 16f,
                alpha = 0.08f,
                bleedX = 56.dp,
                bleedY = 34.dp,
                topAligned = true,
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp),
        ) {
            if (onBack != null) {
                IconButton(
                    onClick = {
                        PulseHaptics.tap(view)
                        onBack()
                    },
                    modifier = Modifier.padding(bottom = 4.dp),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = backContentDescription)
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .semantics(mergeDescendants = true) { heading() },
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineLarge,
                        color = cs.onSurface,
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = cs.onSurfaceVariant,
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                val brush = remember(cs.primary, cs.tertiary) {
                    Brush.linearGradient(listOf(cs.primary, cs.tertiary))
                }
                val fromShape = HeroMarkShapes[shapeIndex]
                val toShape = HeroMarkShapes[(shapeIndex + 1) % HeroMarkShapes.size]
                Box(
                    modifier = Modifier
                        .size(84.dp)
                        .clearAndSetSemantics {}
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.Image,
                        ) {
                            PulseHaptics.tap(view)
                            shapeIndex = (shapeIndex + 1) % HeroMarkShapes.size
                            if (!calm) {
                                scope.launch {
                                    spin.animateTo(
                                        spin.value + 72f,
                                        spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessLow),
                                    )
                                }
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    MorphBlob(
                        from = fromShape,
                        to = toShape,
                        active = shapeIndex % 2 == 1,
                        containerColor = cs.primary,
                        brush = brush,
                        rotationDegrees = 36f,
                        modifier = Modifier
                            .size(84.dp)
                            .graphicsLayer { rotationZ = spin.value },
                    ) {
                        Icon(
                            imageVector = emblemIcon,
                            contentDescription = null,
                            tint = cs.onPrimary,
                            modifier = Modifier.size(34.dp),
                        )
                    }
                }
            }
        }
    }
}

private class SegmentShapes(outer: Dp, inner: Dp) {
    private fun block(shape: Shape): GraphicsLayerScope.() -> Unit = {
        this.shape = shape
        clip = true
    }

    val single = block(RoundedCornerShape(outer))
    val first = block(RoundedCornerShape(topStart = outer, topEnd = outer, bottomEnd = inner, bottomStart = inner))
    val middle = block(RoundedCornerShape(inner))
    val last = block(RoundedCornerShape(topStart = inner, topEnd = inner, bottomEnd = outer, bottomStart = outer))

    fun at(index: Int, count: Int): GraphicsLayerScope.() -> Unit = when {
        count <= 1 -> single
        index == 0 -> first
        index == count - 1 -> last
        else -> middle
    }
}

@Composable
fun SegmentedSectionLabel(
    title: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 8.dp),
    )
}

@Composable
fun SegmentedGroup(
    title: String? = null,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val shapes = remember { SegmentShapes(SegmentOuter, SegmentInner) }
    Column(modifier = modifier.fillMaxWidth()) {
        if (!title.isNullOrBlank()) {
            SegmentedSectionLabel(title = title)
        }
        Layout(content = content, modifier = Modifier.fillMaxWidth()) { measurables, constraints ->
            val bounded = constraints.hasBoundedWidth
            val child = if (bounded) {
                Constraints(minWidth = constraints.maxWidth, maxWidth = constraints.maxWidth)
            } else {
                Constraints()
            }
            val placeables = measurables.map { it.measure(child) }
            val width = if (bounded) constraints.maxWidth else placeables.maxOfOrNull { it.width } ?: 0
            val gap = SegmentGap.roundToPx()
            val visible = placeables.count { it.height > 0 }
            val height = placeables.sumOf { it.height } + gap * (visible - 1).coerceAtLeast(0)
            layout(width, height) {
                var y = 0
                var index = 0
                placeables.forEach { p ->
                    if (p.height == 0) {
                        p.place(0, y)
                    } else {
                        p.placeWithLayer(0, y, layerBlock = shapes.at(index, visible))
                        y += p.height + gap
                        index++
                    }
                }
            }
        }
    }
}

@Composable
private fun rememberInteractionLevel(source: InteractionSource): State<Int> {
    val level = remember(source) { mutableIntStateOf(InteractionIdle) }
    LaunchedEffect(source) {
        val presses = mutableListOf<PressInteraction.Press>()
        val hovers = mutableListOf<HoverInteraction.Enter>()
        val focuses = mutableListOf<FocusInteraction.Focus>()
        source.interactions.collect { interaction ->
            when (interaction) {
                is PressInteraction.Press -> presses += interaction
                is PressInteraction.Release -> presses -= interaction.press
                is PressInteraction.Cancel -> presses -= interaction.press
                is HoverInteraction.Enter -> hovers += interaction
                is HoverInteraction.Exit -> hovers -= interaction.enter
                is FocusInteraction.Focus -> focuses += interaction
                is FocusInteraction.Unfocus -> focuses -= interaction.focus
            }
            level.intValue = when {
                presses.isNotEmpty() -> InteractionPressed
                hovers.isNotEmpty() || focuses.isNotEmpty() -> InteractionHovered
                else -> InteractionIdle
            }
        }
    }
    return level
}

@Composable
fun segmentContainerColor(): Color = MaterialTheme.colorScheme.surfaceContainerHigh

@Composable
fun SegmentedBlock(
    modifier: Modifier = Modifier,
    color: Color = segmentContainerColor(),
    interactionSource: InteractionSource? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val level = interactionSource?.let { rememberInteractionLevel(it) }
    val calm = LocalCalmMotion.current
    val radius = level?.let {
        animateDpAsState(
            targetValue = when (it.value) {
                InteractionPressed -> PressedRadius
                InteractionHovered -> HoveredRadius
                else -> 0.dp
            },
            animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
            label = "segment-press-radius",
        )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (radius == null || calm) {
                    Modifier
                } else {
                    Modifier.graphicsLayer {
                        val r = radius.value.coerceAtLeast(0.dp)
                        shape = RoundedCornerShape(r)
                        clip = r > 0.dp
                    }
                },
            )
            .background(color),
        content = content,
    )
}

@Composable
fun ArtBadge(
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    shape: Shape = RoundedCornerShape(13.dp),
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(containerColor),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(size * 0.52f),
        )
    }
}

@Composable
fun SegmentedActionRow(
    title: String,
    subtitle: String? = null,
    icon: ImageVector? = null,
    iconContainerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    iconContentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    enabled: Boolean = true,
    showChevron: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
) {
    val view = LocalView.current
    val cs = MaterialTheme.colorScheme
    val source = remember { MutableInteractionSource() }
    val alpha = if (enabled) 1f else DisabledAlpha

    SegmentedBlock(interactionSource = source) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 60.dp)
                .clickable(
                    interactionSource = source,
                    indication = LocalIndication.current,
                    enabled = enabled,
                    role = Role.Button,
                    onClick = {
                        PulseHaptics.tap(view)
                        onClick()
                    },
                )
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                ArtBadge(
                    icon = icon,
                    containerColor = iconContainerColor.copy(alpha = iconContainerColor.alpha * alpha),
                    contentColor = iconContentColor.copy(alpha = iconContentColor.alpha * alpha),
                )
                Spacer(Modifier.width(14.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                    color = cs.onSurface.copy(alpha = alpha),
                )
                if (!subtitle.isNullOrBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = cs.onSurfaceVariant.copy(alpha = alpha),
                    )
                }
            }
            if (trailing != null) {
                Spacer(Modifier.width(12.dp))
                trailing()
            } else if (showChevron) {
                Spacer(Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = cs.onSurfaceVariant.copy(alpha = alpha),
                )
            }
        }
    }
}

@Composable
fun SegmentedSwitchRow(
    title: String,
    subtitle: String? = null,
    icon: ImageVector? = null,
    iconContainerColor: Color = MaterialTheme.colorScheme.secondaryContainer,
    iconContentColor: Color = MaterialTheme.colorScheme.onSecondaryContainer,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
) {
    val view = LocalView.current
    val cs = MaterialTheme.colorScheme
    val source = remember { MutableInteractionSource() }
    val alpha = if (enabled) 1f else DisabledAlpha

    SegmentedBlock(interactionSource = source) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 60.dp)
                .toggleable(
                    value = checked,
                    interactionSource = source,
                    indication = LocalIndication.current,
                    enabled = enabled,
                    role = Role.Switch,
                    onValueChange = { next ->
                        PulseHaptics.tap(view)
                        onCheckedChange(next)
                    },
                )
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                ArtBadge(
                    icon = icon,
                    containerColor = iconContainerColor.copy(alpha = iconContainerColor.alpha * alpha),
                    contentColor = iconContentColor.copy(alpha = iconContentColor.alpha * alpha),
                )
                Spacer(Modifier.width(14.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                    color = cs.onSurface.copy(alpha = alpha),
                )
                if (!subtitle.isNullOrBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = cs.onSurfaceVariant.copy(alpha = alpha),
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Switch(checked = checked, onCheckedChange = null, enabled = enabled)
        }
    }
}

/**
 * Compact translucent fact pill used inside hero cards (ZedSecure FactChip pattern).
 */
@Composable
fun HeroFactChip(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.09f),
    contentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    content: @Composable () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = containerColor,
        contentColor = contentColor,
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            CompositionLocalProvider(LocalTextStyle provides MaterialTheme.typography.labelLarge) {
                content()
            }
        }
    }
}

/**
 * Dense two-column Bento telemetry tile with tactile squash and clean numeral hierarchy.
 */
@Composable
fun BentoStatTile(
    label: String,
    value: String,
    subValue: String? = null,
    icon: ImageVector,
    iconContainerColor: Color,
    iconContentColor: Color,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainer,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    motif: RoundedPolygon? = null,
    onClick: (() -> Unit)? = null,
) {
    val view = LocalView.current
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val squash by animateFloatAsState(
        targetValue = if (pressed && onClick != null) 0.965f else 1f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMedium),
        label = "bento-tile-squash",
    )

    Surface(
        modifier = modifier
            .graphicsLayer {
                scaleX = squash
                scaleY = squash
            }
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = source,
                        indication = LocalIndication.current,
                        role = Role.Button,
                        onClick = {
                            PulseHaptics.tap(view)
                            onClick()
                        },
                    )
                } else {
                    Modifier
                },
            ),
        shape = RoundedCornerShape(24.dp),
        color = containerColor,
        contentColor = contentColor,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .expressiveMotif(
                    shape = motif ?: MaterialShapes.Circle,
                    color = contentColor,
                    size = 112.dp,
                    rotation = 18f,
                    enabled = motif != null,
                    alpha = 0.08f,
                )
                .padding(PaddingValues(horizontal = 12.dp, vertical = 12.dp)),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ArtBadge(
                        icon = icon,
                        containerColor = iconContainerColor,
                        contentColor = iconContentColor,
                        size = 30.dp,
                        shape = CircleShape,
                    )
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        color = contentColor.copy(alpha = 0.82f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = value,
                        style = MaterialTheme.typography.titleLarge.tabular,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!subValue.isNullOrBlank()) {
                        Text(
                            text = subValue,
                            style = MaterialTheme.typography.bodySmall.tabular,
                            color = contentColor.copy(alpha = 0.70f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

fun Color.contrastInk(): Color =
    if (luminance() > 0.5f) Color(0xFF10131A) else Color.White

/**
 * M3 Expressive segmented shape for virtualized LazyColumn items: outer corners stay large,
 * inner touching corners stay tight (`6.dp`) so items visually group like Settings rows.
 */
fun segmentedItemShape(
    index: Int,
    count: Int,
    outer: Dp = 24.dp,
    inner: Dp = 6.dp,
): RoundedCornerShape = when {
    count <= 1 -> RoundedCornerShape(outer)
    index == 0 -> RoundedCornerShape(topStart = outer, topEnd = outer, bottomStart = inner, bottomEnd = inner)
    index == count - 1 -> RoundedCornerShape(topStart = inner, topEnd = inner, bottomStart = outer, bottomEnd = outer)
    else -> RoundedCornerShape(inner)
}

/**
 * Same segmented shape with smooth M3 Expressive corner morph on press (`6.dp` -> `20.dp`).
 */
@Composable
fun rememberSegmentedItemShape(
    index: Int,
    count: Int,
    interactionSource: InteractionSource,
    outer: Dp = 24.dp,
    inner: Dp = 6.dp,
    pressedRadius: Dp = 20.dp,
): RoundedCornerShape {
    val calm = LocalCalmMotion.current
    val level = rememberInteractionLevel(interactionSource)
    val animatedInner by animateDpAsState(
        targetValue = when (level.value) {
            InteractionPressed -> pressedRadius
            InteractionHovered -> HoveredRadius
            else -> inner
        },
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "seg-item-radius",
    )
    val effectiveInner = if (calm) inner else animatedInner
    return segmentedItemShape(index = index, count = count, outer = outer, inner = effectiveInner)
}

/**
 * Persistent floating mini-bar for an active focus session when browsing outside the timer screen
 * (inspired by pixeler/Box FocusMiniBar, styled with Pulse's M3 Expressive surface & tokens).
 */
@Composable
fun FocusMiniBar(
    title: String,
    countdownText: String,
    progress: Float,
    isPaused: Boolean,
    phaseLabel: String? = null,
    isBreak: Boolean = false,
    onOpenTimer: () -> Unit,
    onTogglePause: () -> Unit,
    onAdd1Min: () -> Unit,
    onCancelTimer: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val cs = MaterialTheme.colorScheme
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = if (isBreak) cs.secondaryContainer.copy(alpha = 0.42f) else cs.surfaceContainerHigh,
        contentColor = cs.onSurface,
        tonalElevation = 6.dp,
        shadowElevation = 4.dp,
        border = BorderStroke(
            1.dp,
            if (isBreak) cs.secondary.copy(alpha = 0.45f) else cs.outlineVariant.copy(alpha = 0.35f),
        ),
    ) {
        Row(
            modifier = Modifier.padding(start = 6.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            IconButton(
                onClick = {
                    PulseHaptics.tap(view)
                    onCancelTimer()
                },
                modifier = Modifier.size(30.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "لغو تایمر",
                    tint = cs.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
            }

            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(role = Role.Button) {
                        PulseHaptics.tap(view)
                        onOpenTimer()
                    }
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (phaseLabel != null) {
                    Surface(
                        shape = CircleShape,
                        color = if (isBreak) cs.secondaryContainer else cs.primaryContainer,
                        contentColor = if (isBreak) cs.onSecondaryContainer else cs.onPrimaryContainer,
                    ) {
                        Text(
                            text = phaseLabel,
                            style = MaterialTheme.typography.labelSmall.tabular,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        )
                    }
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    color = cs.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = if (phaseLabel != null) 92.dp else 124.dp),
                )
                Text(
                    text = countdownText,
                    style = MaterialTheme.typography.titleSmall.tabular,
                    color = cs.onSurface,
                    maxLines = 1,
                    softWrap = false,
                )
            }

            Surface(
                onClick = {
                    PulseHaptics.tap(view)
                    onAdd1Min()
                },
                shape = CircleShape,
                color = cs.secondaryContainer,
                contentColor = cs.onSecondaryContainer,
            ) {
                Text(
                    text = "+۱",
                    style = MaterialTheme.typography.labelMedium.tabular,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                )
            }

            Box(
                modifier = Modifier.size(36.dp),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(
                    progress = { progress.coerceIn(0f, 1f) },
                    modifier = Modifier.size(36.dp),
                    strokeWidth = 2.5.dp,
                    color = when {
                        isPaused -> cs.tertiary
                        isBreak -> cs.secondary
                        else -> cs.primary
                    },
                    trackColor = cs.surfaceContainerHighest,
                )
                Surface(
                    onClick = {
                        PulseHaptics.tap(view)
                        onTogglePause()
                    },
                    shape = CircleShape,
                    color = when {
                        isPaused -> cs.tertiaryContainer
                        isBreak -> cs.secondaryContainer
                        else -> cs.primaryContainer
                    },
                    contentColor = when {
                        isPaused -> cs.onTertiaryContainer
                        isBreak -> cs.onSecondaryContainer
                        else -> cs.onPrimaryContainer
                    },
                    modifier = Modifier.size(28.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                            contentDescription = if (isPaused) "ادامه تمرکز" else "توقف تمرکز",
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }
}
