package com.pulse.domain.engine

import com.pulse.domain.model.StudyItem
import com.pulse.domain.model.TaskPriority
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class NextActionSelectorTest {
    private val today = LocalDate.of(2026, 12, 21)

    private fun occ(
        id: String,
        priority: TaskPriority = TaskPriority.NORMAL,
        scheduledTime: String? = null,
        done: Boolean = false,
        sortOrder: Int = 0,
    ) = ResolvedStudyOccurrence(
        item = StudyItem(
            id = id,
            title = "Task $id",
            priority = priority,
            scheduledTime = scheduledTime,
            sortOrder = sortOrder,
        ),
        subject = null,
        occurrenceDate = today.toString(),
        occurrenceKey = "ONCE",
        done = done,
        actualMinutes = 0,
    )

    @Test
    fun `returns null when viewing non-today date`() {
        val result = NextActionSelector.select(
            candidates = listOf(occ("a")),
            selectedDate = today.plusDays(1),
            today = today,
            nowTime = LocalTime.of(10, 0),
        )
        assertNull(result)
    }

    @Test
    fun `excludes future timed tasks and completed tasks`() {
        val result = NextActionSelector.select(
            candidates = listOf(
                occ("done", done = true, priority = TaskPriority.ESSENTIAL),
                occ("future", scheduledTime = "18:00", priority = TaskPriority.ESSENTIAL),
                occ("ready", scheduledTime = "09:30", priority = TaskPriority.NORMAL),
                occ("untimed", priority = TaskPriority.P2),
            ),
            selectedDate = today,
            today = today,
            nowTime = LocalTime.of(10, 0),
        )
        assertEquals("ready", result?.item?.id)
    }

    @Test
    fun `prefers higher priority among untimed tasks and supports cycling`() {
        val list = listOf(
            occ("low", priority = TaskPriority.NORMAL, sortOrder = 0),
            occ("high", priority = TaskPriority.P2, sortOrder = 1),
            occ("ess", priority = TaskPriority.ESSENTIAL, sortOrder = 2),
        )
        val now = LocalTime.of(10, 0)
        assertEquals("ess", NextActionSelector.select(list, today, today, now, cycleIndex = 0)?.item?.id)
        assertEquals("high", NextActionSelector.select(list, today, today, now, cycleIndex = 1)?.item?.id)
        assertEquals("low", NextActionSelector.select(list, today, today, now, cycleIndex = 2)?.item?.id)
        assertEquals("ess", NextActionSelector.select(list, today, today, now, cycleIndex = 3)?.item?.id)
    }

    @Test
    fun `returns null when only future timed tasks remain`() {
        val result = NextActionSelector.select(
            candidates = listOf(occ("evening", scheduledTime = "20:00")),
            selectedDate = today,
            today = today,
            nowTime = LocalTime.of(10, 0),
        )
        assertNull(result)
    }
}
