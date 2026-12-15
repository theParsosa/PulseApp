package com.pulse.domain.engine

import com.pulse.domain.model.ItemCompletion
import com.pulse.domain.model.RecurrenceRule
import com.pulse.domain.model.RecurrenceType
import com.pulse.domain.model.StudyItem
import com.pulse.domain.model.TaskPriority
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class UniversalPlanEngineTest {
    @Test
    fun `recurring completion is per date and never piles up as overdue`() {
        val today = LocalDate.of(2026, 12, 15)
        val yesterday = today.minusDays(1)
        val tomorrow = today.plusDays(1)

        val habit = StudyItem(
            id = "habit_1",
            title = "Vocab Review",
            estimatedMinutes = 20,
            priority = TaskPriority.ESSENTIAL,
            scheduledDate = yesterday.toString(),
            recurrence = RecurrenceRule(type = RecurrenceType.DAILY),
        )
        val oldOneOff = StudyItem(
            id = "oneoff_old",
            title = "Read Chapter 1",
            estimatedMinutes = 40,
            scheduledDate = yesterday.toString(),
        )
        val inboxItem = StudyItem(
            id = "inbox_1",
            title = "Organize notes",
            estimatedMinutes = 15,
            scheduledDate = null,
        )

        val completions = mapOf(
            ("habit_1" to today.toString()) to ItemCompletion(
                itemId = "habit_1",
                occurrenceDate = today.toString(),
                done = true,
            )
        )
        val items = listOf(habit, oldOneOff, inboxItem)

        val todayView = UniversalPlanEngine.computeDaySnapshot(today, items, completions, emptyMap())
        assertEquals(1, todayView.scheduledItems.size)
        assertTrue(todayView.scheduledItems.first().done)
        assertEquals(1, todayView.overdueItems.size)
        assertEquals("oneoff_old", todayView.overdueItems.first().item.id)
        assertEquals(1, todayView.inboxCount)

        val tomorrowView = UniversalPlanEngine.computeDaySnapshot(tomorrow, items, completions, emptyMap())
        assertEquals(1, tomorrowView.scheduledItems.size)
        assertFalse(tomorrowView.scheduledItems.first().done)

        val allItems = UniversalPlanEngine.computeTimeframeItems(PlanTimeframe.ALL_AND_INBOX, today, items, completions)
        assertEquals(3, allItems.size)
    }
}
