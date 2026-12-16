package com.pulse.feature.plan

import com.pulse.ui.designsystem.PulseShapes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.pulse.domain.date.JalaliCalendar
import com.pulse.domain.engine.BurnupPoint
import com.pulse.domain.text.toPersianDigits
import com.pulse.domain.text.toPersianDuration
import java.time.LocalDate
import kotlin.math.roundToInt

@Composable
fun BurnupChart(
    points: List<BurnupPoint>,
    modifier: Modifier = Modifier,
) {
    var selectedIdx by remember { mutableStateOf<Int?>(null) }
    val plannedColor = MaterialTheme.colorScheme.outlineVariant
    val doneColor = MaterialTheme.colorScheme.primary
    val fillTop = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = PulseShapes.Hero,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text("نمودار پیشرفت کل برنامه (Burnup)", style = MaterialTheme.typography.titleMedium)
            val focusPoint = selectedIdx?.let { points.getOrNull(it) } ?: points.lastOrNull()
            if (focusPoint != null) {
                val dateFa = JalaliCalendar.formatShort(LocalDate.parse(focusPoint.localDate))
                Text(
                    text = "روز ${focusPoint.dayNumber.toPersianDigits()} ($dateFa) · انجام‌شده ${focusPoint.completedCumulativeMinutes.toPersianDuration()} از ${focusPoint.plannedCumulativeMinutes.toPersianDuration()}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(14.dp))
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
                    .pointerInput(points.size) {
                        detectTapGestures { offset ->
                            if (points.size > 1) {
                                val idx = ((offset.x / size.width) * (points.size - 1))
                                    .roundToInt()
                                    .coerceIn(0, points.lastIndex)
                                selectedIdx = idx
                            }
                        }
                    },
            ) {
                if (points.size < 2) return@Canvas
                val maxY = (points.maxOfOrNull { it.plannedCumulativeMinutes } ?: 1).coerceAtLeast(1).toFloat()
                val stepX = size.width / (points.size - 1)

                val plannedPath = Path()
                val donePath = Path()
                val fillPath = Path()
                points.forEachIndexed { idx, p ->
                    val x = idx * stepX
                    val yPlan = size.height - (p.plannedCumulativeMinutes / maxY) * size.height
                    val yDone = size.height - (p.completedCumulativeMinutes / maxY) * size.height
                    if (idx == 0) {
                        plannedPath.moveTo(x, yPlan)
                        donePath.moveTo(x, yDone)
                        fillPath.moveTo(x, size.height)
                        fillPath.lineTo(x, yDone)
                    } else {
                        plannedPath.lineTo(x, yPlan)
                        donePath.lineTo(x, yDone)
                        fillPath.lineTo(x, yDone)
                    }
                }
                fillPath.lineTo((points.size - 1) * stepX, size.height)
                fillPath.close()

                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(listOf(fillTop, fillTop.copy(alpha = 0f))),
                )
                drawPath(plannedPath, color = plannedColor, style = Stroke(width = 4f, cap = StrokeCap.Round))
                drawPath(donePath, color = doneColor, style = Stroke(width = 6f, cap = StrokeCap.Round))

                selectedIdx?.let { idx ->
                    val p = points[idx]
                    val x = idx * stepX
                    val yDone = size.height - (p.completedCumulativeMinutes / maxY) * size.height
                    drawLine(
                        color = doneColor.copy(alpha = 0.35f),
                        start = Offset(x, 0f),
                        end = Offset(x, size.height),
                        strokeWidth = 2f,
                    )
                    drawCircle(color = doneColor, radius = 10f, center = Offset(x, yDone))
                }
            }
        }
    }
}
