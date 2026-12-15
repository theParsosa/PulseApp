package com.pulse.domain.engine

import com.pulse.domain.date.IranianHolidays
import com.pulse.domain.model.PlanDay
import com.pulse.domain.model.PlanManifest
import com.pulse.domain.model.PlanPhase
import com.pulse.domain.model.StudySession
import com.pulse.domain.model.StudyTask
import com.pulse.domain.model.StudyTier
import com.pulse.domain.model.TaskProgress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class StudyRhythmAndHolidayTest {

    @Test
    fun `iranian holidays marks fridays and 22 bahman 1405 as red days`() {
        // 2027-02-11 is 22 Bahman 1405 (Thursday)
        val bahman22 = LocalDate.of(2027, 2, 11)
        assertTrue(IranianHolidays.isRedDay(bahman22))
        assertNotNull(IranianHolidays.officialHolidayTitle(bahman22))

        // 2026-12-18 is Friday (27 Azar 1405)
        val friday = LocalDate.of(2026, 12, 18)
        assertTrue(IranianHolidays.isRedDay(friday))

        // 2026-12-14 is Monday (23 Azar 1405 - normal day)
        val normalMonday = LocalDate.of(2026, 12, 14)
        assertFalse(IranianHolidays.isRedDay(normalMonday))
    }

    @Test
    fun `rhythm engine computes 7-day focus totals and peak 2h window`() {
        val today = LocalDate.of(2026, 12, 14)
        val hour18Epoch = today.atTime(18, 15).toInstant(ZoneOffset.UTC).toEpochMilli()
        val sessions = listOf(
            StudySession(
                id = "s1",
                taskId = 1,
                subject = "Psychiatry",
                localDate = today.toString(),
                durationMinutes = 45,
                startedAt = hour18Epoch,
                endedAt = hour18Epoch + 45 * 60_000L,
                updatedAt = hour18Epoch,
            ),
            StudySession(
                id = "s2",
                taskId = 2,
                subject = "Neurology",
                localDate = today.minusDays(1).toString(),
                durationMinutes = 30,
                startedAt = today.minusDays(1).atTime(10, 0).toInstant(ZoneOffset.UTC).toEpochMilli(),
                endedAt = today.minusDays(1).atTime(10, 30).toInstant(ZoneOffset.UTC).toEpochMilli(),
                updatedAt = hour18Epoch,
            ),
        )
        val manifest = PlanManifest(
            version = 3,
            checksum = "0123456789abcdef",
            phases = listOf(PlanPhase("p1", "Phase 1", 1, 1)),
            days = listOf(PlanDay(dayNumber = 1, localDate = today.toString(), capMinutes = 60, phaseId = "p1")),
            tasks = listOf(StudyTask(id = 1, dayNumber = 1, subject = "Psychiatry", title = "Topic", minutes = 45, tier = StudyTier.FLOOR)),
        )
        val progress = mapOf(1 to TaskProgress(1, completed = true, completedAt = hour18Epoch, updatedAt = hour18Epoch))

        val report = StudyRhythmEngine.compute(today, manifest, progress, sessions, ZoneOffset.UTC)

        assertEquals(7, report.last7DaysFocus.size)
        assertEquals(75, report.weekFocusTotalMinutes)
        assertEquals("18 تا 20", report.peakWindowLabel)
        assertEquals(8, report.heatmapWeeks.size)
        assertTrue(report.activeDayCount >= 2)
    }
}
