package com.pulse.ui.designsystem

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pulse.domain.text.bidiIsolate
import com.pulse.domain.text.toPersianDigits
import com.pulse.domain.text.toPersianDuration
import com.pulse.domain.text.toPersianDurationCompact
import com.pulse.domain.text.toPersianPhaseTitle
import com.pulse.domain.text.toPersianSubject
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudyStorySheet(
    data: StudyStoryData,
    onShowMessage: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val lightCs = LocalPulseLightColorScheme.current
    val darkCs = LocalPulseDarkColorScheme.current
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var selectedStyle by remember { mutableStateOf(StudyStoryStyle.SOFT_PASTEL) }
    var busy by remember { mutableStateOf(false) }

    val resolvedColors = resolvePreviewColors(
        cs = cs,
        lightCs = lightCs,
        darkCs = darkCs,
        style = selectedStyle,
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = cs.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ArtBadge(
                    icon = Icons.Rounded.AutoAwesome,
                    containerColor = cs.primaryContainer,
                    contentColor = cs.onPrimaryContainer,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "کارت خلاصه روزانه",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    )
                    Text(
                        text = "پیش‌نمایش زنده هماهنگ با تم اپ · آماده ذخیره یا اشتراک‌گذاری",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                    )
                }
            }

            // Symmetric RTL-safe 3-pill Style Dock (replaces SingleChoiceSegmentedButtonRow border glitch)
            Surface(
                shape = CircleShape,
                color = cs.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    StudyStoryStyle.entries.forEach { style ->
                        val selected = selectedStyle == style
                        val pillColor by animateColorAsState(
                            targetValue = if (selected) cs.primaryContainer else Color.Transparent,
                            animationSpec = tween(220),
                            label = "storyDockBg",
                        )
                        val inkColor by animateColorAsState(
                            targetValue = if (selected) cs.onPrimaryContainer else cs.onSurfaceVariant,
                            animationSpec = tween(220),
                            label = "storyDockInk",
                        )
                        Surface(
                            onClick = {
                                PulseHaptics.tap(view)
                                selectedStyle = style
                            },
                            shape = CircleShape,
                            color = pillColor,
                            contentColor = inkColor,
                            modifier = Modifier.weight(1f),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 9.dp),
                            ) {
                                Text(
                                    text = style.labelFa,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            // Editorial Story Preview Card (matches 3:4 PNG export)
            StudyStoryCardPreview(
                data = data,
                colors = resolvedColors,
                modifier = Modifier
                    .fillMaxWidth(0.88f)
                    .align(Alignment.CenterHorizontally)
                    .aspectRatio(0.75f),
            )

            // Share & Save Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    enabled = !busy,
                    onClick = {
                        PulseHaptics.tap(view)
                        busy = true
                        val palette = resolvedColors.toArgbPalette()
                        scope.launch {
                            val ok = StudyStoryGenerator.saveStoryToGallery(context, data, palette)
                            busy = false
                            onShowMessage(
                                if (ok) "کارت مطالعه در گالری (Pictures/Pulse) ذخیره شد"
                                else "ذخیره تصویر انجام نشد",
                            )
                        }
                    },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text("ذخیره تصویر", maxLines = 1)
                }
                Button(
                    enabled = !busy,
                    onClick = {
                        PulseHaptics.floorCelebration(view)
                        busy = true
                        val palette = resolvedColors.toArgbPalette()
                        scope.launch {
                            StudyStoryGenerator.shareStoryCard(context, data, palette)
                            busy = false
                        }
                    },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text("اشتراک‌گذاری", maxLines = 1)
                }
            }
        }
    }
}

private data class StoryPreviewColors(
    val bgTop: Color,
    val bgBottom: Color,
    val cardSurface: Color,
    val cardBorder: Color,
    val motif: Color,
    val glowPrimary: Color,
    val glowSecondary: Color,
    val inkPrimary: Color,
    val inkSecondary: Color,
    val accentPrimary: Color,
    val accentSecondary: Color,
    val accentTertiary: Color,
    val ringTrack: Color,
    val pillBg: Color,
    val pillInk: Color,
) {
    fun toArgbPalette(): StoryCardPalette = StoryCardPalette(
        bgTopArgb = bgTop.toArgb(),
        bgBottomArgb = bgBottom.toArgb(),
        cardSurfaceArgb = cardSurface.toArgb(),
        cardBorderArgb = cardBorder.toArgb(),
        motifArgb = motif.toArgb(),
        glowPrimaryArgb = glowPrimary.toArgb(),
        glowSecondaryArgb = glowSecondary.toArgb(),
        inkPrimaryArgb = inkPrimary.toArgb(),
        inkSecondaryArgb = inkSecondary.toArgb(),
        accentPrimaryArgb = accentPrimary.toArgb(),
        accentSecondaryArgb = accentSecondary.toArgb(),
        accentTertiaryArgb = accentTertiary.toArgb(),
        ringTrackArgb = ringTrack.toArgb(),
        pillBgArgb = pillBg.toArgb(),
        pillInkArgb = pillInk.toArgb(),
    )
}

@Composable
private fun resolvePreviewColors(
    cs: ColorScheme,
    lightCs: ColorScheme,
    darkCs: ColorScheme,
    style: StudyStoryStyle,
): StoryPreviewColors {
    val target = when (style) {
        StudyStoryStyle.SOFT_PASTEL -> StoryPreviewColors(
            bgTop = lightCs.primaryContainer,
            bgBottom = lightCs.secondaryContainer,
            cardSurface = lightCs.surface.copy(alpha = 0.96f),
            cardBorder = lightCs.outlineVariant.copy(alpha = 0.55f),
            motif = lightCs.primary.copy(alpha = 0.09f),
            glowPrimary = lightCs.primary.copy(alpha = 0.22f),
            glowSecondary = lightCs.tertiary.copy(alpha = 0.20f),
            inkPrimary = lightCs.onSurface,
            inkSecondary = lightCs.onSurfaceVariant,
            accentPrimary = lightCs.primary,
            accentSecondary = lightCs.secondary,
            accentTertiary = lightCs.tertiary,
            ringTrack = lightCs.surfaceContainerHighest.copy(alpha = 0.85f),
            pillBg = lightCs.primaryContainer,
            pillInk = lightCs.onPrimaryContainer,
        )
        StudyStoryStyle.EDITORIAL_TINT -> StoryPreviewColors(
            bgTop = cs.primary,
            bgBottom = cs.tertiary,
            cardSurface = cs.primaryContainer,
            cardBorder = cs.primary.copy(alpha = 0.28f),
            motif = cs.onPrimaryContainer.copy(alpha = 0.09f),
            glowPrimary = cs.surface.copy(alpha = 0.22f),
            glowSecondary = cs.secondaryContainer.copy(alpha = 0.28f),
            inkPrimary = cs.onPrimaryContainer,
            inkSecondary = cs.onPrimaryContainer.copy(alpha = 0.78f),
            accentPrimary = cs.primary,
            accentSecondary = cs.secondary,
            accentTertiary = cs.tertiary,
            ringTrack = cs.onPrimaryContainer.copy(alpha = 0.14f),
            pillBg = cs.surface.copy(alpha = 0.86f),
            pillInk = cs.primary,
        )
        StudyStoryStyle.QUIET_NIGHT -> StoryPreviewColors(
            bgTop = darkCs.surfaceContainerHighest,
            bgBottom = darkCs.background,
            cardSurface = darkCs.surfaceContainerLow,
            cardBorder = darkCs.outlineVariant.copy(alpha = 0.35f),
            motif = darkCs.primary.copy(alpha = 0.09f),
            glowPrimary = darkCs.primaryContainer.copy(alpha = 0.35f),
            glowSecondary = darkCs.secondaryContainer.copy(alpha = 0.28f),
            inkPrimary = darkCs.onSurface,
            inkSecondary = darkCs.onSurfaceVariant,
            accentPrimary = darkCs.primary,
            accentSecondary = darkCs.secondary,
            accentTertiary = darkCs.tertiary,
            ringTrack = darkCs.surfaceContainerHighest,
            pillBg = darkCs.primaryContainer,
            pillInk = darkCs.onPrimaryContainer,
        )
    }

    val bgTop by animateColorAsState(target.bgTop, tween(280), label = "storyBgTop")
    val bgBottom by animateColorAsState(target.bgBottom, tween(280), label = "storyBgBot")
    val cardSurface by animateColorAsState(target.cardSurface, tween(280), label = "storyCard")
    val inkPrimary by animateColorAsState(target.inkPrimary, tween(280), label = "storyInk")
    val inkSecondary by animateColorAsState(target.inkSecondary, tween(280), label = "storySub")
    return target.copy(
        bgTop = bgTop,
        bgBottom = bgBottom,
        cardSurface = cardSurface,
        inkPrimary = inkPrimary,
        inkSecondary = inkSecondary,
    )
}

@Composable
private fun StudyStoryCardPreview(
    data: StudyStoryData,
    colors: StoryPreviewColors,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(26.dp),
        shadowElevation = 6.dp,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(colors.bgTop, colors.bgBottom)))
                .padding(11.dp),
        ) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                shape = RoundedCornerShape(20.dp),
                color = colors.cardSurface,
                border = BorderStroke(1.dp, colors.cardBorder),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    // Header: Jalali Date + Minimal App Icon Only
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = data.jalaliDateText,
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = colors.inkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val sub = buildString {
                                data.dayNumber?.let {
                                    append("روز ${it.toPersianDigits()} از ${data.totalPlanDays.coerceAtLeast(1).toPersianDigits()}")
                                }
                                if (data.phaseTitle.isNotBlank()) {
                                    if (isNotEmpty()) append(" · ")
                                    append(data.phaseTitle.toPersianPhaseTitle().toPersianDigits().bidiIsolate())
                                }
                            }
                            if (sub.isNotBlank()) {
                                Text(
                                    text = sub,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.inkSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Column(
                            horizontalAlignment = Alignment.End,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            PulseMinimalLogoBadge(
                                containerColor = colors.pillBg,
                                iconTint = colors.pillInk,
                            )
                            if (data.isFloorComplete) {
                                Surface(
                                    shape = CircleShape,
                                    color = colors.accentSecondary.copy(alpha = 0.16f),
                                    contentColor = colors.accentSecondary,
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                                    ) {
                                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(11.dp))
                                        Text("کف کامل", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    }

                    // Big Center Ring + Clover Motif
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center,
                    ) {
                        val hasSubj = data.topSubjects.isNotEmpty()
                        val ringBoxSize = if (hasSubj) 142.dp else 164.dp
                        val ringDrawSize = if (hasSubj) 132.dp else 154.dp
                        Box(
                            modifier = Modifier.size(ringBoxSize + 24.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Canvas(modifier = Modifier.size(ringDrawSize)) {
                                // Centered 8-leaf scalloped motif behind the ring (matches PNG export)
                                val outerR = size.minDimension * 0.60f
                                val innerR = size.minDimension * 0.48f
                                val cx = size.width / 2f
                                val cy = size.height / 2f
                                val clover = Path()
                                val steps = 8 * 12
                                for (i in 0..steps) {
                                    val angle = (2.0 * PI * i) / steps + 0.21
                                    val wave = 0.5 + 0.5 * cos(8.0 * (angle - 0.21))
                                    val r = innerR + (outerR - innerR) * wave
                                    val x = cx + (r * cos(angle)).toFloat()
                                    val y = cy + (r * sin(angle)).toFloat()
                                    if (i == 0) clover.moveTo(x, y) else clover.lineTo(x, y)
                                }
                                clover.close()
                                drawPath(path = clover, color = colors.motif)

                                val strokePx = 12.dp.toPx()
                                drawArc(
                                    color = colors.ringTrack,
                                    startAngle = 0f,
                                    sweepAngle = 360f,
                                    useCenter = false,
                                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                                )
                                val sweep = data.dayFraction.coerceIn(0f, 1f) * 360f
                                if (sweep > 0f) {
                                    drawArc(
                                        brush = Brush.sweepGradient(
                                            listOf(colors.accentPrimary, colors.accentTertiary, colors.accentPrimary),
                                        ),
                                        startAngle = -90f,
                                        sweepAngle = sweep,
                                        useCenter = false,
                                        style = Stroke(width = strokePx, cap = StrokeCap.Round),
                                    )
                                }
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = if (data.displayedStudyMinutes > 0) {
                                        data.displayedStudyMinutes.toPersianDuration()
                                    } else {
                                        "۰ دقیقه"
                                    },
                                    style = MaterialTheme.typography.titleLarge.tabular.copy(fontWeight = FontWeight.Bold),
                                    color = colors.inkPrimary,
                                )
                                Text(
                                    text = "${(data.dayFraction * 100).toInt().toPersianDigits()}٪ تکمیل",
                                    style = MaterialTheme.typography.labelMedium.tabular,
                                    color = colors.accentPrimary,
                                )
                            }
                        }
                    }

                    // Larger Bento 3-Tile Stats Strip
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        val tiles = listOf(
                            "وظایف" to if (data.totalTasks > 0) "${data.completedTasks.toPersianDigits()} از ${data.totalTasks.toPersianDigits()}" else "آزاد",
                            "روز فعال" to "${data.activeDaysCount.toPersianDigits()} روز",
                            "پیشرفت کل" to "${data.overallProgressPercent.toPersianDigits()}٪",
                        )
                        tiles.forEachIndexed { idx, (label, value) ->
                            val shape = when (idx) {
                                0 -> RoundedCornerShape(topStart = 16.dp, bottomStart = 16.dp, topEnd = 6.dp, bottomEnd = 6.dp)
                                tiles.lastIndex -> RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp, topEnd = 16.dp, bottomEnd = 16.dp)
                                else -> RoundedCornerShape(6.dp)
                            }
                            Surface(
                                shape = shape,
                                color = colors.inkPrimary.copy(alpha = 0.06f),
                                modifier = Modifier.weight(1f),
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 11.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.inkSecondary,
                                        maxLines = 1,
                                    )
                                    Text(
                                        text = value,
                                        style = MaterialTheme.typography.titleMedium.tabular.copy(fontWeight = FontWeight.Bold),
                                        color = colors.inkPrimary,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }

                    // Top Subjects Preview (only shown when non-empty)
                    if (data.topSubjects.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        val maxM = data.topSubjects.maxOf { it.second }.coerceAtLeast(1)
                        val barPalette = listOf(colors.accentPrimary, colors.accentSecondary, colors.accentTertiary)
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            data.topSubjects.take(2).forEachIndexed { idx, (subj, mins) ->
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            text = subj.toPersianSubject().bidiIsolate(),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = colors.inkPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Text(
                                            text = mins.toPersianDurationCompact(),
                                            style = MaterialTheme.typography.labelMedium.tabular,
                                            color = colors.inkSecondary,
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(5.dp)
                                            .clip(CircleShape)
                                            .background(colors.ringTrack),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth((mins.toFloat() / maxM).coerceIn(0.12f, 1f))
                                                .height(5.dp)
                                                .clip(CircleShape)
                                                .background(barPalette[idx % barPalette.size]),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PulseMinimalLogoBadge(
    containerColor: Color,
    iconTint: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = CircleShape,
        color = containerColor,
        modifier = modifier.size(30.dp),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val scale = size.minDimension / 56f
            val ox = size.width / 2f - 53.5f * scale
            val oy = size.height / 2f - 56f * scale
            val path = Path().apply {
                moveTo(ox + 31f * scale, oy + 56f * scale)
                lineTo(ox + 41f * scale, oy + 56f * scale)
                lineTo(ox + 46.5f * scale, oy + 41f * scale)
                lineTo(ox + 53.5f * scale, oy + 69f * scale)
                lineTo(ox + 60.5f * scale, oy + 48f * scale)
                lineTo(ox + 65f * scale, oy + 56f * scale)
                lineTo(ox + 75.5f * scale, oy + 56f * scale)
            }
            drawPath(
                path = path,
                color = iconTint,
                style = Stroke(
                    width = 4.8f * scale,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                ),
            )
            drawCircle(
                color = iconTint,
                radius = 3.2f * scale,
                center = Offset(ox + 76f * scale, oy + 56f * scale),
            )
        }
    }
}
