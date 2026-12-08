package com.pulse.domain.engine

import com.pulse.domain.model.DayOverride
import com.pulse.domain.model.PlanDay
import com.pulse.domain.model.PlanManifest
import com.pulse.domain.model.PlanPhase
import com.pulse.domain.model.StudyTask
import com.pulse.domain.model.StudyTier
import com.pulse.domain.model.TaskProgress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class DailyPlanEngineTest {
    private val manifest = PlanManifest(
        checksum = "chk1",
        phases = listOf(PlanPhase("p1", "Hospital + Neuro", 1, 18)),
        days = listOf(
            PlanDay(12, "2026-12-08", capMinutes = 100, phaseId = "p1"),
            PlanDay(13, "2026-12-09", capMinutes = 465, phaseId = "p1"),
        ),
        tasks = listOf(
            StudyTask(22, 12, "Neurology", "Imaging & Coma", 47, StudyTier.FLOOR),
            StudyTask(23, 12, "Neurology", "Coma & Confusional", 52, StudyTier.TARGET),
            StudyTask(75, 12, "Neurology", "Seizure & Syncope", 36, StudyTier.STRETCH),
        ),
    )

    @Test
    fun `floor shield filters out target and stretch tasks and detects 100 percent floor completion`() {
        val progress = mapOf(
            22 to TaskProgress(22, completed = true, completedAt = 1000L, actualMinutes = 47, updatedAt = 1000L),
        )
        val summary = DailyPlanEngine.computeDayView(
            targetDate = LocalDate.of(2026, 12, 8),
            manifest = manifest,
            progress = progress,
            overrides = emptyMap(),
            floorShieldOnly = true,
        )
        assertEquals(listOf(22), summary.visibleTasks.map { it.id })
        assertTrue(summary.isFloorComplete)
        assertEquals(47, summary.completedFloorMinutes)
        assertEquals(47, summary.totalFloorMinutes)
    }

    @Test
    fun `day override moves task to target local date`() {
        val overrides = mapOf(
            "2026-12-08" to DayOverride(
                localDate = "2026-12-08",
                movedTasks = mapOf(23 to "2026-12-09"),
                updatedAt = 2000L,
            )
        )
        val dec8 = DailyPlanEngine.computeDayView(LocalDate.of(2026, 12, 8), manifest, emptyMap(), overrides, false)
        val dec9 = DailyPlanEngine.computeDayView(LocalDate.of(2026, 12, 9), manifest, emptyMap(), overrides, false)
        assertEquals(listOf(22, 75), dec8.visibleTasks.map { it.id })
        assertEquals(listOf(23), dec9.visibleTasks.map { it.id })
    }
}
