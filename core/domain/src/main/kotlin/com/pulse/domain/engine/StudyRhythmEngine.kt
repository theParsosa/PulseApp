package com.pulse.domain.engine

import com.pulse.domain.date.JalaliCalendar
import com.pulse.domain.model.ItemCompletion
import com.pulse.domain.model.PlanManifest
import com.pulse.domain.model.StudySession
import com.pulse.domain.model.TaskProgress
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class FocusDayBar(
    val localDate: String,
    val weekdayShort: String,
    val minutes: Int,
    val isToday: Boolean,
)

data class ActivityHeatCell(
    val localDate: String,
    val shortJalali: String,
    val completedTasks: Int,
    val focusMinutes: Int,
    /** Fixed stepped intensity 0..4 (Box ReviewView rule: comparable across weeks). */
    val level: Int,
    val isFuture: Boolean,
)

data class StudyRhythmReport(
    val last7DaysFocus: List<FocusDayBar> = emptyList(),
    val weekFocusTotalMinutes: Int = 0,
    val peakWindowLabel: String? = null,
    val bestWeekdayLabel: String? = null,
    val heatmapWeeks: List<List<ActivityHeatCell>> = emptyList(),
    val activeDayCount: Int = 0,
)

/**
 * Derives Box-inspired rhythm & heatmap metrics from existing tasks progress + focus sessions.
 * Deliberately free of punitive streak scores — describes actual patterns calmly.
 */
object StudyRhythmEngine {
    private val WEEKDAY_SHORT = listOf("ش", "ی", "د", "س", "چ", "پ", "ج")
    private val WEEKDAY_FULL = listOf("شنبه‌ها", "یکشنبه‌ها", "دوشنبه‌ها", "سه‌شنبه‌ها", "چهارشنبه‌ها", "پنجشنبه‌ها", "جمعه‌ها")

    fun compute(
        today: LocalDate,
        manifest: PlanManifest?,
        progress: Map<Int, TaskProgress>,
        sessions: List<StudySession>,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): StudyRhythmReport {
        val activeSessions = sessions.filter { it.deletedAt == null && it.durationMinutes > 0 }
        val focusByDate = mutableMapOf<String, Int>()
        val focusByHourBucket = IntArray(12) // 2-hour buckets: 0..1, 2..3, ..., 22..23
        val focusByWeekday = IntArray(7) // 0 = Saturday .. 6 = Friday

        for (s in activeSessions) {
            focusByDate[s.localDate] = (focusByDate[s.localDate] ?: 0) + s.durationMinutes
            val zoned = Instant.ofEpochMilli(s.startedAt).atZone(zoneId)
            val hour = zoned.hour.coerceIn(0, 23)
            focusByHourBucket[hour / 2] += s.durationMinutes
            val irWeekday = (zoned.dayOfWeek.value + 1) % 7
            focusByWeekday[irWeekday] += s.durationMinutes
        }

        // Count completed tasks per effective/completed date
        val completedByDate = mutableMapOf<String, Int>()
        val completedByWeekday = IntArray(7)
        val dayByNum = manifest?.days?.associateBy { it.dayNumber }.orEmpty()
        if (manifest != null) {
            for (t in manifest.tasks) {
                val p = progress[t.id] ?: continue
                if (!p.completed) continue
                val dateKey = p.completedAt?.let {
                    Instant.ofEpochMilli(it).atZone(zoneId).toLocalDate().toString()
                } ?: dayByNum[t.dayNumber]?.localDate ?: continue
                completedByDate[dateKey] = (completedByDate[dateKey] ?: 0) + 1
                runCatching { LocalDate.parse(dateKey) }.getOrNull()?.let { ld ->
                    val wd = (ld.dayOfWeek.value + 1) % 7
                    completedByWeekday[wd] += 1
                }
            }
        }

        return computeReport(
            today = today,
            focusByDate = focusByDate,
            focusByHourBucket = focusByHourBucket,
            focusByWeekday = focusByWeekday,
            completedByDate = completedByDate,
            completedByWeekday = completedByWeekday,
        )
    }

    fun computeUniversalRhythm(
        today: LocalDate,
        sessions: List<StudySession>,
        completions: List<ItemCompletion>,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): StudyRhythmReport {
        val activeSessions = sessions.filter { it.deletedAt == null && it.durationMinutes > 0 }
        val focusByDate = mutableMapOf<String, Int>()
        val focusByHourBucket = IntArray(12)
        val focusByWeekday = IntArray(7)

        for (s in activeSessions) {
            focusByDate[s.localDate] = (focusByDate[s.localDate] ?: 0) + s.durationMinutes
            val zoned = Instant.ofEpochMilli(s.startedAt).atZone(zoneId)
            val hour = zoned.hour.coerceIn(0, 23)
            focusByHourBucket[hour / 2] += s.durationMinutes
            val irWeekday = (zoned.dayOfWeek.value + 1) % 7
            focusByWeekday[irWeekday] += s.durationMinutes
        }

        val completedByDate = mutableMapOf<String, Int>()
        val completedByWeekday = IntArray(7)
        for (c in completions) {
            if (c.deletedAt != null || !c.done) continue
            val dateKey = c.completedAt?.let {
                Instant.ofEpochMilli(it).atZone(zoneId).toLocalDate().toString()
            } ?: c.occurrenceDate.takeIf { it != ItemCompletion.ONCE } ?: continue
            completedByDate[dateKey] = (completedByDate[dateKey] ?: 0) + 1
            runCatching { LocalDate.parse(dateKey) }.getOrNull()?.let { ld ->
                val wd = (ld.dayOfWeek.value + 1) % 7
                completedByWeekday[wd] += 1
            }
        }

        return computeReport(
            today = today,
            focusByDate = focusByDate,
            focusByHourBucket = focusByHourBucket,
            focusByWeekday = focusByWeekday,
            completedByDate = completedByDate,
            completedByWeekday = completedByWeekday,
        )
    }

    private fun computeReport(
        today: LocalDate,
        focusByDate: Map<String, Int>,
        focusByHourBucket: IntArray,
        focusByWeekday: IntArray,
        completedByDate: Map<String, Int>,
        completedByWeekday: IntArray,
    ): StudyRhythmReport {

        val todayIso = today.toString()
        val last7 = (0..6).map { offset ->
            val d = today.minusDays((6 - offset).toLong())
            val iso = d.toString()
            val irWd = (d.dayOfWeek.value + 1) % 7
            FocusDayBar(
                localDate = iso,
                weekdayShort = WEEKDAY_SHORT[irWd],
                minutes = focusByDate[iso] ?: 0,
                isToday = iso == todayIso,
            )
        }

        // Peak 2-hour focus window
        val maxBucketIdx = focusByHourBucket.indices.maxByOrNull { focusByHourBucket[it] }
        val peakWindow = if (maxBucketIdx != null && focusByHourBucket[maxBucketIdx] > 0) {
            val startH = maxBucketIdx * 2
            val endH = startH + 2
            "${startH} تا ${endH}"
        } else {
            null
        }

        // Best weekday (prefer focus minutes, fallback to completed tasks)
        val bestFocusWd = focusByWeekday.indices.maxByOrNull { focusByWeekday[it] }
        val bestTaskWd = completedByWeekday.indices.maxByOrNull { completedByWeekday[it] }
        val bestWeekday = when {
            bestFocusWd != null && focusByWeekday[bestFocusWd] > 0 -> WEEKDAY_FULL[bestFocusWd]
            bestTaskWd != null && completedByWeekday[bestTaskWd] > 0 -> WEEKDAY_FULL[bestTaskWd]
            else -> null
        }

        // 8-week Saturday-first heatmap covering the active sprint up through current week's Friday
        val currentIrWd = (today.dayOfWeek.value + 1) % 7
        val currentWeekStart = today.minusDays(currentIrWd.toLong())
        val firstWeekStart = currentWeekStart.minusWeeks(7)
        val heatmapWeeks = (0..7).map { weekIdx ->
            val wkStart = firstWeekStart.plusWeeks(weekIdx.toLong())
            (0..6).map { wdIdx ->
                val d = wkStart.plusDays(wdIdx.toLong())
                val iso = d.toString()
                val done = completedByDate[iso] ?: 0
                val focusMin = focusByDate[iso] ?: 0
                val score = done * 25 + focusMin
                val level = when {
                    d.isAfter(today) || score <= 0 -> 0
                    score < 45 -> 1
                    score < 120 -> 2
                    score < 210 -> 3
                    else -> 4
                }
                ActivityHeatCell(
                    localDate = iso,
                    shortJalali = JalaliCalendar.formatShort(d),
                    completedTasks = done,
                    focusMinutes = focusMin,
                    level = level,
                    isFuture = d.isAfter(today),
                )
            }
        }

        val activeDays = heatmapWeeks.flatten().count { !it.isFuture && it.level > 0 }

        return StudyRhythmReport(
            last7DaysFocus = last7,
            weekFocusTotalMinutes = last7.sumOf { it.minutes },
            peakWindowLabel = peakWindow,
            bestWeekdayLabel = bestWeekday,
            heatmapWeeks = heatmapWeeks,
            activeDayCount = activeDays,
        )
    }
}
