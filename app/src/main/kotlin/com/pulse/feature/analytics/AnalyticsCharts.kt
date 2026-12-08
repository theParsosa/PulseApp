package com.pulse.feature.analytics

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.pulse.domain.model.DistractionAppStat
import com.pulse.domain.text.bidiIsolate
import com.pulse.domain.text.toPersianDigits
import com.pulse.domain.text.toPersianDuration
import java.util.Locale

/** 72.5 -> "۷۲٫۵", 80.0 -> "۸۰". */
internal fun Double.toPersianScore(): String {
    val raw = if (this % 1.0 == 0.0) toLong().toString() else String.format(Locale.US, "%.1f", this)
    return raw.toPersianDigits().replace('.', '٫')
}

/** Stacked horizontal bar comparing today's study minutes with distraction minutes. */
@Composable
internal fun StudyVsDistractionBar(
    studyMinutes: Int,
    distractionMinutes: Int,
    modifier: Modifier = Modifier,
) {
    val studyColor = MaterialTheme.colorScheme.primary
    val distractionColor = MaterialTheme.colorScheme.error
    val total = studyMinutes + distractionMinutes
    val summary = "مطالعه ${studyMinutes.toPersianDuration()}، حواس‌پرتی ${distractionMinutes.toPersianDuration()}"
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clearAndSetSemantics { contentDescription = summary },
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(14.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            if (studyMinutes > 0) {
                Box(Modifier.weight(studyMinutes.toFloat()).fillMaxHeight().background(studyColor))
            }
            if (distractionMinutes > 0) {
                Box(Modifier.weight(distractionMinutes.toFloat()).fillMaxHeight().background(distractionColor))
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            LegendItem(color = studyColor, text = "مطالعه: ${studyMinutes.toPersianDuration()}")
            LegendItem(color = distractionColor, text = "حواس‌پرتی: ${distractionMinutes.toPersianDuration()}")
        }
        Text(
            text = if (total > 0) {
                "${(studyMinutes * 100 / total).toPersianDigits()}٪ از زمان امروز صرف مطالعه شد"
            } else {
                "هنوز زمانی برای امروز ثبت نشده است."
            },
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
private fun LegendItem(color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(6.dp))
        Text(text, style = MaterialTheme.typography.labelLarge)
    }
}

/** Per-app distraction bars, scaled to the heaviest app. */
@Composable
internal fun AppUsageBars(apps: List<DistractionAppStat>, modifier: Modifier = Modifier) {
    val max = (apps.maxOfOrNull { it.foregroundMinutes } ?: 0).coerceAtLeast(1)
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        apps.sortedByDescending { it.foregroundMinutes }.forEach { app ->
            val minutes = app.foregroundMinutes.toPersianDuration()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clearAndSetSemantics { contentDescription = "${app.appLabel}: $minutes" },
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        app.appLabel.bidiIsolate(),
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(minutes, style = MaterialTheme.typography.labelMedium)
                }
                LinearProgressIndicator(
                    progress = { app.foregroundMinutes.toFloat() / max },
                    modifier = Modifier.fillMaxWidth().height(6.dp),
                    color = MaterialTheme.colorScheme.error,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                )
            }
        }
    }
}

/** Small label/value tile, e.g. latest Medofast score or percentile. */
@Composable
internal fun ScoreStat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier.clearAndSetSemantics { contentDescription = "$label: $value" }) {
        Text(label, style = MaterialTheme.typography.labelMedium)
        Text(value, style = MaterialTheme.typography.headlineSmall)
    }
}

/** Score trend line; time flows with the layout direction (right-to-left in RTL). */
@Composable
internal fun ScoreSparkline(scores: List<Double>, modifier: Modifier = Modifier) {
    if (scores.size < 2) return
    val lineColor = MaterialTheme.colorScheme.tertiary
    val fillColor = lineColor.copy(alpha = 0.18f)
    val lo = scores.min()
    val hi = scores.max()
    val desc = "روند ${scores.size.toPersianDigits()} آزمون اخیر، از ${scores.first().toPersianScore()}٪ تا ${scores.last().toPersianScore()}٪"
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp)
            .clearAndSetSemantics { contentDescription = desc },
    ) {
        val stroke = 2.5.dp.toPx()
        val pad = stroke * 2f
        val w = size.width - pad * 2f
        val h = size.height - pad * 2f
        val rtl = layoutDirection == LayoutDirection.Rtl
        val pts = scores.mapIndexed { i, v ->
            val fx = i.toFloat() / (scores.size - 1)
            val norm = if (hi > lo) ((v - lo) / (hi - lo)).toFloat() else 0.5f
            Offset(pad + (if (rtl) 1f - fx else fx) * w, pad + (1f - norm) * h)
        }
        val line = Path().apply {
            moveTo(pts[0].x, pts[0].y)
            pts.drop(1).forEach { lineTo(it.x, it.y) }
        }
        val area = Path().apply {
            addPath(line)
            lineTo(pts.last().x, size.height)
            lineTo(pts.first().x, size.height)
            close()
        }
        drawPath(area, fillColor)
        drawPath(line, lineColor, style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawCircle(lineColor, radius = stroke * 1.6f, center = pts.last())
    }
}
