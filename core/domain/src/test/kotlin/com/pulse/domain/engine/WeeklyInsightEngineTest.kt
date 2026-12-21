package com.pulse.domain.engine

import com.pulse.domain.model.StudySession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId

class WeeklyInsightEngineTest {
    private val zone = ZoneId.of("Asia/Tehran")
    private val start = LocalDate.of(2026, 12, 12) // Sat
    private val end = LocalDate.of(2026, 12, 18) // Fri

    private fun session(
        id: String,
        day: LocalDate,
        hour: Int,
        minutes: Int,
    ): StudySession {
        val startMs = day.atTime(hour, 15).atZone(zone).toInstant().toEpochMilli()
        return StudySession(
            id = id,
            taskId = null,
            subject = "Work",
            localDate = day.toString(),
            durationMinutes = minutes,
            startedAt = startMs,
            endedAt = startMs + minutes * 60_000L,
            updatedAt = startMs,
        )
    }

    @Test
    fun `sparse data produces zero insights`() {
        val result = WeeklyInsightEngine.analyze(
            sessions = listOf(
                session("1", start, 9, 25),
                session("2", start.plusDays(1), 10, 30),
            ),
            weekStart = start,
            weekEnd = end,
            zoneId = zone,
        )
        assertEquals(55, result.totalFocusMinutes)
        assertEquals(2, result.activeDaysCount)
        assertTrue(result.insights.isEmpty())
    }

    @Test
    fun `sufficient multi-day sessions produce deterministic peak window and median`() {
        val sessions = listOf(
            session("1", start, 9, 25),
            session("2", start, 10, 30),
            session("3", start.plusDays(1), 9, 25),
            session("4", start.plusDays(2), 14, 40),
            session("5", start.plusDays(3), 9, 30),
            session("tiny", start.plusDays(3), 22, 2), // ignored (< 5 min)
        )
        val result = WeeklyInsightEngine.analyze(sessions, start, end, zone)
        assertEquals(150, result.totalFocusMinutes)
        assertEquals(5, result.validSessionCount)
        assertEquals(4, result.activeDaysCount)
        assertEquals(2, result.insights.size)

        val peak = result.insights[0] as WeeklyInsight.PeakFocusWindow
        assertEquals(8, peak.startHour)
        assertEquals(10, peak.endHour)
        assertEquals(3, peak.sessionCount)

        val median = result.insights[1] as WeeklyInsight.TypicalSessionLength
        assertEquals(30, median.medianMinutes)
    }

    @Test
    fun `most active day is emitted when peak window has no repeated bucket`() {
        val sessions = listOf(
            session("1", start, 6, 20),
            session("2", start.plusDays(1), 10, 20),
            session("3", start.plusDays(2), 14, 20),
            session("4", start.plusDays(2), 18, 50),
            session("5", start.plusDays(3), 22, 20),
        )
        val result = WeeklyInsightEngine.analyze(sessions, start, end, zone)
        assertEquals(2, result.insights.size)
        val active = result.insights.filterIsInstance<WeeklyInsight.MostActiveDay>().single()
        assertEquals(DayOfWeek.MONDAY, active.dayOfWeek)
        assertEquals(70, active.totalMinutes)
    }
}
