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

    @Test
    fun `distributeUniversal respects today capacity and priority order`() {
        val today = LocalDate.of(2026, 12, 21)
        fun occ(id: String, min: Int, priority: com.pulse.domain.model.TaskPriority) = ResolvedStudyOccurrence(
            item = com.pulse.domain.model.StudyItem(
                id = id,
                title = "Task $id",
                estimatedMinutes = min,
                priority = priority,
            ),
            subject = null,
            occurrenceDate = today.toString(),
            occurrenceKey = "ONCE",
            done = false,
            actualMinutes = 0,
        )

        val items = listOf(
            occ("low", 45, com.pulse.domain.model.TaskPriority.P4),
            occ("p1", 45, com.pulse.domain.model.TaskPriority.P1),
            occ("p2", 45, com.pulse.domain.model.TaskPriority.P2),
        )
        val result = SmartBacklogPlanner.distributeUniversal(
            items = items,
            todayDate = today,
            todayCapacityMinutes = 60,
        )
        assertEquals(today.toString(), result["p1"])
        assertEquals(today.plusDays(1).toString(), result["p2"])
        assertEquals(today.plusDays(1).toString(), result["low"])
    }
}
