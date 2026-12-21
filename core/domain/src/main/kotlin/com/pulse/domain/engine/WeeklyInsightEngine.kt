package com.pulse.domain.engine

import com.pulse.domain.model.StudySession
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Deterministic semantic insights for weekly reflection.
 * Presentation layer is responsible for formatting friendly Persian copy.
 */
sealed interface WeeklyInsight {
    data class PeakFocusWindow(
        val startHour: Int,
        val endHour: Int,
        val sessionCount: Int,
    ) : WeeklyInsight

    data class TypicalSessionLength(
        val medianMinutes: Int,
        val sessionCount: Int,
    ) : WeeklyInsight

    data class MostActiveDay(
        val dayOfWeek: DayOfWeek,
        val totalMinutes: Int,
    ) : WeeklyInsight
}

data class WeeklyReflectionSummary(
    val totalFocusMinutes: Int,
    val validSessionCount: Int,
    val activeDaysCount: Int,
    val insights: List<WeeklyInsight>,
)

object WeeklyInsightEngine {
    private const val MIN_MEANINGFUL_MINUTES = 5
    private const val MIN_SESSIONS_FOR_PATTERN = 5
    private const val MIN_DISTINCT_DAYS = 3
    private const val MAX_INSIGHTS = 2

    /**
     * Generates up to 2 grounded, deterministic observations for a 7-day window ending at [weekEnd].
     * Never fabricates productivity scores, grades, or comparisons from sparse data.
     */
    fun analyze(
        sessions: List<StudySession>,
        weekStart: LocalDate,
        weekEnd: LocalDate,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): WeeklyReflectionSummary {
        val valid = sessions.filter { s ->
            s.deletedAt == null &&
                s.durationMinutes >= MIN_MEANINGFUL_MINUTES &&
                runCatching { LocalDate.parse(s.localDate) }.getOrNull()?.let { d ->
                    !d.isBefore(weekStart) && !d.isAfter(weekEnd)
                } == true
        }
        val totalMinutes = valid.sumOf { it.durationMinutes }
        val activeDays = valid.map { LocalDate.parse(it.localDate) }.toSet()

        val insights = mutableListOf<WeeklyInsight>()

        // 1. Peak 2-hour focus window (requires >= 5 sessions across >= 3 days)
        if (valid.size >= MIN_SESSIONS_FOR_PATTERN && activeDays.size >= MIN_DISTINCT_DAYS) {
            val bucketMinutes = mutableMapOf<Int, Pair<Int, Int>>() // startHour -> (count, totalMin)
            for (s in valid) {
                if (s.startedAt <= 0L) continue
                val hour = Instant.ofEpochMilli(s.startedAt).atZone(zoneId).hour
                val bucket = (hour / 2) * 2
                val prev = bucketMinutes[bucket] ?: (0 to 0)
                bucketMinutes[bucket] = (prev.first + 1) to (prev.second + s.durationMinutes)
            }
            val best = bucketMinutes.entries
                .maxWithOrNull(compareBy<Map.Entry<Int, Pair<Int, Int>>> { it.value.second }.thenBy { it.value.first }.thenBy { -it.key })
            if (best != null && best.value.first >= 2) {
                insights += WeeklyInsight.PeakFocusWindow(
                    startHour = best.key,
                    endHour = (best.key + 2).coerceAtMost(24),
                    sessionCount = best.value.first,
                )
            }
        }

        // 2. Typical (median) completed session length (requires >= 5 meaningful sessions)
        if (insights.size < MAX_INSIGHTS && valid.size >= MIN_SESSIONS_FOR_PATTERN) {
            val sorted = valid.map { it.durationMinutes }.sorted()
            val median = sorted[sorted.size / 2]
            insights += WeeklyInsight.TypicalSessionLength(
                medianMinutes = median,
                sessionCount = valid.size,
            )
        }

        // 3. Most active weekday (requires activity on >= 3 distinct days)
        if (insights.size < MAX_INSIGHTS && activeDays.size >= MIN_DISTINCT_DAYS) {
            val byDay = valid.groupBy { LocalDate.parse(it.localDate).dayOfWeek }
                .mapValues { (_, list) -> list.sumOf { it.durationMinutes } }
            val top = byDay.entries.maxWithOrNull(compareBy<Map.Entry<DayOfWeek, Int>> { it.value }.thenBy { -it.key.value })
            if (top != null) {
                insights += WeeklyInsight.MostActiveDay(
                    dayOfWeek = top.key,
                    totalMinutes = top.value,
                )
            }
        }

        return WeeklyReflectionSummary(
            totalFocusMinutes = totalMinutes,
            validSessionCount = valid.size,
            activeDaysCount = activeDays.size,
            insights = insights.take(MAX_INSIGHTS),
        )
    }
}
