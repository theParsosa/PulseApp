package com.pulse.ui.designsystem

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import android.graphics.Typeface
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import androidx.compose.runtime.Immutable
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.ColorUtils
import com.pulse.R
import com.pulse.domain.text.toPersianDigits
import com.pulse.domain.text.toPersianDuration
import com.pulse.domain.text.toPersianDurationCompact
import com.pulse.domain.text.toPersianPhaseTitle
import com.pulse.domain.text.toPersianSubject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Immutable
data class StudyStoryData(
    val jalaliDateText: String,
    val dayNumber: Int?,
    val totalPlanDays: Int,
    val phaseTitle: String,
    val completedMinutes: Int,
    val plannedMinutes: Int,
    val focusMinutesToday: Int,
    val completedTasks: Int,
    val totalTasks: Int,
    val isFloorComplete: Boolean,
    val activeDaysCount: Int,
    val overallProgressPercent: Int,
    val topSubjects: List<Pair<String, Int>>,
) {
    val displayedStudyMinutes: Int
        get() = maxOf(completedMinutes, focusMinutesToday)

    val dayFraction: Float
        get() = when {
            plannedMinutes > 0 -> (completedMinutes.toFloat() / plannedMinutes).coerceIn(0f, 1f)
            displayedStudyMinutes > 0 -> 1f
            else -> 0f
        }
}

enum class StudyStoryStyle(val labelFa: String) {
    SOFT_PASTEL("پاستل روشن"),
    EDITORIAL_TINT("کارت اصلی تم"),
    QUIET_NIGHT("شب آرام"),
}

@Immutable
data class StoryCardPalette(
    val bgTopArgb: Int,
    val bgBottomArgb: Int,
    val cardSurfaceArgb: Int,
    val cardBorderArgb: Int,
    val motifArgb: Int,
    val glowPrimaryArgb: Int,
    val glowSecondaryArgb: Int,
    val inkPrimaryArgb: Int,
    val inkSecondaryArgb: Int,
    val accentPrimaryArgb: Int,
    val accentSecondaryArgb: Int,
    val accentTertiaryArgb: Int,
    val ringTrackArgb: Int,
    val pillBgArgb: Int,
    val pillInkArgb: Int,
)

object StudyStoryGenerator {
    private const val WIDTH = 1080
    private const val HEIGHT = 1440

    suspend fun shareStoryCard(
        context: Context,
        data: StudyStoryData,
        palette: StoryCardPalette,
    ) = withContext(Dispatchers.IO) {
        val bmp = renderBitmap(context, data, palette)
        val dir = File(context.cacheDir, "story_cards").apply { mkdirs() }
        dir.listFiles()?.forEach { f ->
            if (f.name.startsWith("pulse_story_")) runCatching { f.delete() }
        }
        val outFile = File(dir, "pulse_story_${LocalDate.now()}_${System.currentTimeMillis() % 10000}.png")
        FileOutputStream(outFile).use { fos ->
            bmp.compress(Bitmap.CompressFormat.PNG, 100, fos)
        }
        bmp.recycle()

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        withContext(Dispatchers.Main) {
            val chooser = Intent.createChooser(shareIntent, "اشتراک‌گذاری کارت خلاصه مطالعه").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        }
    }

    suspend fun saveStoryToGallery(
        context: Context,
        data: StudyStoryData,
        palette: StoryCardPalette,
    ): Boolean = withContext(Dispatchers.IO) {
        val bmp = renderBitmap(context, data, palette)
        try {
            val fileName = "Pulse_Story_${LocalDate.now()}_${System.currentTimeMillis() % 10000}.png"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Pulse")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return@withContext false
                resolver.openOutputStream(uri)?.use { os ->
                    bmp.compress(Bitmap.CompressFormat.PNG, 100, os)
                } ?: return@withContext false
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                true
            } else {
                @Suppress("DEPRECATION")
                val picDir = File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
                    "Pulse",
                ).apply { mkdirs() }
                val file = File(picDir, fileName)
                FileOutputStream(file).use { os ->
                    bmp.compress(Bitmap.CompressFormat.PNG, 100, os)
                }
                true
            }
        } catch (_: Exception) {
            false
        } finally {
            bmp.recycle()
        }
    }

    fun renderBitmap(
        context: Context,
        data: StudyStoryData,
        palette: StoryCardPalette,
    ): Bitmap {
        val bmp = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val boldFace = runCatching { ResourcesCompat.getFont(context, R.font.estedad_bold) }.getOrNull()
            ?: Typeface.DEFAULT_BOLD
        val mediumFace = runCatching { ResourcesCompat.getFont(context, R.font.estedad_medium) }.getOrNull()
            ?: Typeface.DEFAULT
        val regularFace = runCatching { ResourcesCompat.getFont(context, R.font.estedad_regular) }.getOrNull()
            ?: Typeface.DEFAULT

        // 1. Background gradient
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, WIDTH * 0.35f, HEIGHT.toFloat(),
                palette.bgTopArgb, palette.bgBottomArgb,
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, WIDTH.toFloat(), HEIGHT.toFloat(), bgPaint)

        // 2. Soft pastel ambient corner glows
        drawRadialGlow(canvas, WIDTH * 0.88f, HEIGHT * 0.14f, 480f, palette.glowPrimaryArgb)
        drawRadialGlow(canvas, WIDTH * 0.12f, HEIGHT * 0.86f, 480f, palette.glowSecondaryArgb)

        // 3. Elevated inner editorial poster frame
        val frameRect = RectF(52f, 52f, WIDTH - 52f, HEIGHT - 52f)
        val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ColorUtils.setAlphaComponent(palette.cardSurfaceArgb, 242)
        }
        val frameBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
            color = palette.cardBorderArgb
        }
        canvas.drawRoundRect(frameRect, 62f, 62f, framePaint)
        canvas.drawRoundRect(frameRect, 62f, 62f, frameBorderPaint)

        val hasSubjects = data.topSubjects.isNotEmpty()
        val ringCx = WIDTH / 2f
        val ringCy = if (hasSubjects) 558f else 630f

        // 4. Signature 8-leaf scalloped Expressive motif softly behind hero ring
        val cloverPath = buildScallopedCloverPath(
            cx = ringCx,
            cy = ringCy,
            outerR = if (hasSubjects) 338f else 372f,
            innerR = if (hasSubjects) 272f else 300f,
            lobes = 8,
        )
        val cloverPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.motifArgb
        }
        canvas.save()
        canvas.rotate(12f, ringCx, ringCy)
        canvas.drawPath(cloverPath, cloverPaint)
        canvas.restore()

        // 5. Top Header: Jalali Date & Phase (right) + Minimal App Icon Only (left)
        val pad = 108f
        val rightEdge = WIDTH - pad

        // Top-left minimal Pulse ECG heartbeat icon inside subtle circle
        val iconCircleR = 40f
        val iconCx = pad + iconCircleR
        val iconCy = 116f + iconCircleR
        val iconBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.pillBgArgb
        }
        canvas.drawCircle(iconCx, iconCy, iconCircleR, iconBgPaint)
        drawPulseLogoMark(
            canvas = canvas,
            centerX = iconCx,
            centerY = iconCy,
            scale = 0.86f,
            tintArgb = palette.pillInkArgb,
        )

        if (data.isFloorComplete) {
            val badgeTp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = boldFace
                textSize = 25f
                color = palette.accentSecondaryArgb
            }
            val floorText = "کف کامل ✓"
            val fw = badgeTp.measureText(floorText)
            val floorRect = RectF(pad, iconCy + iconCircleR + 18f, pad + fw + 38f, iconCy + iconCircleR + 66f)
            val floorBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = ColorUtils.setAlphaComponent(palette.accentSecondaryArgb, 34)
            }
            canvas.drawRoundRect(floorRect, 24f, 24f, floorBg)
            canvas.drawText(floorText, floorRect.left + 19f, floorRect.centerY() + 9f, badgeTp)
        }

        // Right-aligned bold Jalali date + subtitle
        drawRtlText(
            canvas = canvas,
            text = data.jalaliDateText,
            rightX = rightEdge,
            topY = 104f,
            maxWidth = 680,
            textSize = 62f,
            color = palette.inkPrimaryArgb,
            typeface = boldFace,
        )
        val dayPart = buildString {
            data.dayNumber?.let {
                append("روز ${it.toPersianDigits()} از ${data.totalPlanDays.coerceAtLeast(1).toPersianDigits()}")
            }
            if (data.phaseTitle.isNotBlank()) {
                if (isNotEmpty()) append(" · ")
                append(data.phaseTitle.toPersianPhaseTitle().toPersianDigits())
            }
        }
        if (dayPart.isNotBlank()) {
            drawRtlText(
                canvas = canvas,
                text = dayPart,
                rightX = rightEdge,
                topY = 188f,
                maxWidth = 700,
                textSize = 31f,
                color = palette.inkSecondaryArgb,
                typeface = mediumFace,
            )
        }

        // 6. Centerpiece Hero Progress Ring (bigger & bolder)
        val ringR = if (hasSubjects) 224f else 252f
        val ringStroke = if (hasSubjects) 38f else 42f
        val ringRect = RectF(ringCx - ringR, ringCy - ringR, ringCx + ringR, ringCy + ringR)
        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = ringStroke
            strokeCap = Paint.Cap.ROUND
            color = palette.ringTrackArgb
        }
        canvas.drawOval(ringRect, trackPaint)

        val sweepAngle = (data.dayFraction.coerceIn(0f, 1f)) * 360f
        if (sweepAngle > 0f) {
            val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = ringStroke
                strokeCap = Paint.Cap.ROUND
                shader = SweepGradient(
                    ringCx,
                    ringCy,
                    intArrayOf(palette.accentPrimaryArgb, palette.accentTertiaryArgb, palette.accentPrimaryArgb),
                    floatArrayOf(0f, 0.55f, 1f),
                )
            }
            canvas.save()
            canvas.rotate(-90f, ringCx, ringCy)
            canvas.drawArc(ringRect, 0f, sweepAngle, false, arcPaint)
            canvas.restore()
        }

        // Bold Hero Readout Inside Ring
        val heroDuration = if (data.displayedStudyMinutes > 0) {
            data.displayedStudyMinutes.toPersianDuration()
        } else {
            "۰ دقیقه"
        }
        drawCenteredText(
            canvas = canvas,
            text = heroDuration,
            centerX = ringCx,
            topY = ringCy - 72f,
            maxWidth = (ringR * 1.65f).toInt(),
            textSize = if (heroDuration.length > 10) 56f else 68f,
            color = palette.inkPrimaryArgb,
            typeface = boldFace,
        )
        val subRingText = if (data.plannedMinutes > 0) {
            "از ${data.plannedMinutes.toPersianDurationCompact()} برنامه امروز"
        } else {
            "مطالعه ثبت‌شده"
        }
        drawCenteredText(
            canvas = canvas,
            text = subRingText,
            centerX = ringCx,
            topY = ringCy + 16f,
            maxWidth = (ringR * 1.5f).toInt(),
            textSize = 31f,
            color = palette.inkSecondaryArgb,
            typeface = mediumFace,
        )
        val pctPillText = "${(data.dayFraction * 100).toInt().toPersianDigits()}٪ تکمیل"
        val pctTp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = boldFace
            textSize = 27f
            color = palette.pillInkArgb
        }
        val pw = pctTp.measureText(pctPillText)
        val pctRect = RectF(ringCx - pw / 2f - 28f, ringCy + 72f, ringCx + pw / 2f + 28f, ringCy + 122f)
        val pctPillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.pillBgArgb }
        canvas.drawRoundRect(pctRect, 25f, 25f, pctPillPaint)
        canvas.drawText(pctPillText, pctRect.left + 28f, pctRect.centerY() + 9f, pctTp)

        // 7. Segmented Bento 3-Stat Strip (larger cards & bigger numbers)
        val bentoTop = if (hasSubjects) 852f else 1018f
        val bentoHeight = if (hasSubjects) 178f else 224f
        val bentoGap = 10f
        val availW = WIDTH - pad * 2f
        val tileW = (availW - bentoGap * 2f) / 3f

        val stats = listOf(
            Triple(
                "وظایف امروز",
                if (data.totalTasks > 0) "${data.completedTasks.toPersianDigits()} از ${data.totalTasks.toPersianDigits()}" else "آزاد",
                palette.accentPrimaryArgb,
            ),
            Triple(
                "روزهای فعال",
                "${data.activeDaysCount.toPersianDigits()} روز",
                palette.accentSecondaryArgb,
            ),
            Triple(
                "پیشرفت کل",
                "${data.overallProgressPercent.toPersianDigits()}٪",
                palette.accentTertiaryArgb,
            ),
        )
        val tilePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ColorUtils.setAlphaComponent(palette.inkPrimaryArgb, 15)
        }
        stats.forEachIndexed { idx, (label, value, dotColor) ->
            val left = rightEdge - (idx + 1) * tileW - idx * bentoGap
            val rect = RectF(left, bentoTop, left + tileW, bentoTop + bentoHeight)
            val outer = 42f
            val inner = 14f
            val radii = when (idx) {
                0 -> floatArrayOf(inner, inner, outer, outer, outer, outer, inner, inner)
                2 -> floatArrayOf(outer, outer, inner, inner, inner, inner, outer, outer)
                else -> FloatArray(8) { inner }
            }
            val p = Path().apply { addRoundRect(rect, radii, Path.Direction.CW) }
            canvas.drawPath(p, tilePaint)

            val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = dotColor }
            canvas.drawCircle(rect.right - 28f, rect.top + 38f, 8f, dotPaint)

            drawRtlText(
                canvas = canvas,
                text = label,
                rightX = rect.right - 48f,
                topY = rect.top + 22f,
                maxWidth = (tileW - 64f).toInt(),
                textSize = 27f,
                color = palette.inkSecondaryArgb,
                typeface = mediumFace,
            )
            drawRtlText(
                canvas = canvas,
                text = value,
                rightX = rect.right - 28f,
                topY = rect.top + if (hasSubjects) 82f else 104f,
                maxWidth = (tileW - 50f).toInt(),
                textSize = if (hasSubjects) 46f else 54f,
                color = palette.inkPrimaryArgb,
                typeface = boldFace,
            )
        }

        // 8. Top Studied Subjects Capsules (only when present)
        if (hasSubjects) {
            val subjStartY = 1072f
            drawRtlText(
                canvas = canvas,
                text = "گروه‌های برتر امروز",
                rightX = rightEdge,
                topY = subjStartY,
                maxWidth = 500,
                textSize = 29f,
                color = palette.inkSecondaryArgb,
                typeface = mediumFace,
            )
            val maxMin = data.topSubjects.maxOf { it.second }.coerceAtLeast(1)
            val barTrackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.ringTrackArgb }
            val barFillColors = intArrayOf(
                palette.accentPrimaryArgb,
                palette.accentSecondaryArgb,
                palette.accentTertiaryArgb,
            )
            data.topSubjects.take(3).forEachIndexed { idx, (subject, mins) ->
                val y = subjStartY + 54f + idx * 78f
                val name = subject.toPersianSubject()
                val dur = mins.toPersianDurationCompact()
                drawRtlText(
                    canvas = canvas,
                    text = name,
                    rightX = rightEdge,
                    topY = y,
                    maxWidth = 580,
                    textSize = 29f,
                    color = palette.inkPrimaryArgb,
                    typeface = mediumFace,
                )
                val durPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    typeface = boldFace
                    textSize = 28f
                    color = palette.inkSecondaryArgb
                }
                canvas.drawText(dur, pad, y + 29f, durPaint)

                val trackRect = RectF(pad, y + 46f, rightEdge, y + 60f)
                canvas.drawRoundRect(trackRect, 7f, 7f, barTrackPaint)

                val fillRatio = (mins.toFloat() / maxMin).coerceIn(0.12f, 1f)
                val fillW = trackRect.width() * fillRatio
                val fillRect = RectF(trackRect.right - fillW, trackRect.top, trackRect.right, trackRect.bottom)
                val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = barFillColors[idx % barFillColors.size]
                }
                canvas.drawRoundRect(fillRect, 7f, 7f, fillPaint)
            }
        }

        return bmp
    }

    /** Draws Pulse's signature ECG wave + dot logo mark centered at (centerX, centerY). */
    private fun drawPulseLogoMark(
        canvas: Canvas,
        centerX: Float,
        centerY: Float,
        scale: Float,
        tintArgb: Int,
    ) {
        val wavePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 5.5f * scale
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            color = tintArgb
        }
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = tintArgb
        }
        // Coordinates normalized around (53.5, 56) from ic_launcher_monochrome.xml
        val ox = centerX - 53.5f * scale
        val oy = centerY - 56f * scale
        val p = Path().apply {
            moveTo(ox + 31f * scale, oy + 56f * scale)
            lineTo(ox + 41f * scale, oy + 56f * scale)
            lineTo(ox + 46.5f * scale, oy + 41f * scale)
            lineTo(ox + 53.5f * scale, oy + 69f * scale)
            lineTo(ox + 60.5f * scale, oy + 48f * scale)
            lineTo(ox + 65f * scale, oy + 56f * scale)
            lineTo(ox + 75.5f * scale, oy + 56f * scale)
        }
        canvas.drawPath(p, wavePaint)
        canvas.drawCircle(ox + 76f * scale, oy + 56f * scale, 3.6f * scale, dotPaint)
    }

    private fun drawRadialGlow(canvas: Canvas, cx: Float, cy: Float, radius: Float, argb: Int) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx,
                cy,
                radius,
                intArrayOf(argb, ColorUtils.setAlphaComponent(argb, 0)),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawCircle(cx, cy, radius, paint)
    }

    private fun buildScallopedCloverPath(
        cx: Float,
        cy: Float,
        outerR: Float,
        innerR: Float,
        lobes: Int,
    ): Path {
        val path = Path()
        val steps = lobes * 12
        for (i in 0..steps) {
            val angle = (2.0 * PI * i) / steps
            val wave = 0.5 + 0.5 * cos(lobes * angle)
            val r = innerR + (outerR - innerR) * wave
            val x = cx + (r * cos(angle)).toFloat()
            val y = cy + (r * sin(angle)).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        return path
    }

    private fun drawRtlText(
        canvas: Canvas,
        text: String,
        rightX: Float,
        topY: Float,
        maxWidth: Int,
        textSize: Float,
        color: Int,
        typeface: Typeface,
    ) {
        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            this.textSize = textSize
            this.color = color
        }
        val layout = StaticLayout.Builder
            .obtain(text, 0, text.length, tp, maxWidth.coerceAtLeast(60))
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setTextDirection(TextDirectionHeuristics.RTL)
            .setMaxLines(1)
            .build()
        canvas.save()
        canvas.translate(rightX - maxWidth, topY)
        layout.draw(canvas)
        canvas.restore()
    }

    private fun drawCenteredText(
        canvas: Canvas,
        text: String,
        centerX: Float,
        topY: Float,
        maxWidth: Int,
        textSize: Float,
        color: Int,
        typeface: Typeface,
    ) {
        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            this.textSize = textSize
            this.color = color
        }
        val layout = StaticLayout.Builder
            .obtain(text, 0, text.length, tp, maxWidth.coerceAtLeast(60))
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setTextDirection(TextDirectionHeuristics.RTL)
            .setMaxLines(1)
            .build()
        canvas.save()
        canvas.translate(centerX - maxWidth / 2f, topY)
        layout.draw(canvas)
        canvas.restore()
    }
}
