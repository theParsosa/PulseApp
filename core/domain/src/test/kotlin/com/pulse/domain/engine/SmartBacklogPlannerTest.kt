package com.pulse.domain.engine

import com.pulse.domain.model.PlanPhase
import com.pulse.domain.model.PlanDay
import com.pulse.domain.model.PlanManifest
import com.pulse.domain.model.StudyTask
import com.pulse.domain.model.StudyTier
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class SmartBacklogPlannerTest {
    @Test
    fun `distributes backlog across under-capacity days instead of cramming today`() {
        val manifest = PlanManifest(
            version = 1,
            phases = listOf(PlanPhase("p1", "Phase 1", 1, 15)),
            days = listOf(
                PlanDay(1, "2026-12-01", 60, "p1", false, null),
                PlanDay(2, "2026-12-09", 60, "p1", false, null), // today: already full
                PlanDay(3, "2026-12-10", 120, "p1", false, null), // tomorrow: free capacity
                PlanDay(4, "2026-12-11", 0, "p1", true, "Exam"), // exam day: skipped
            ),
            tasks = listOf(
                StudyTask(1, 1, "Neurology", "Note 1", 40, StudyTier.FLOOR),
                StudyTask(2, 1, "Neurology", "Note 2", 40, StudyTier.TARGET),
                StudyTask(3, 2, "Neurology", "Dementia P1", 60, StudyTier.FLOOR),
            ),
            exams = emptyList(),
            checksum = "test",
        )

        val recs = SmartBacklogPlanner.plan(
            backlogTasks = manifest.tasks.filter { it.dayNumber == 1 },
            todayDate = LocalDate.parse("2026-12-09"),
            manifest = manifest,
            progress = emptyMap(),
            overrides = emptyMap(),
        )

        assertEquals(2, recs.size)
        assertEquals("2026-12-10", recs[0].recommendedDate)
        assertEquals(BacklogFit.CLEAN, recs[0].fit)
        assertEquals("2026-12-10", recs[1].recommendedDate)
        assertEquals(BacklogFit.CLEAN, recs[1].fit)
    }
}
