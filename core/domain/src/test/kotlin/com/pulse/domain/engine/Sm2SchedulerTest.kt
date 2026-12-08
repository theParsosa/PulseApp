package com.pulse.domain.engine

import com.pulse.domain.model.ErrorCard
import com.pulse.domain.model.ReviewRating
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class Sm2SchedulerTest {
    private val baseCard = ErrorCard(
        id = "err-1",
        subject = "Neurology",
        question = "Stroke thrombolysis window",
        note = "4.5 hours",
        dueDate = "2026-12-08",
        updatedAt = 1000L,
    )

    @Test
    fun `good rating advances interval from 1 to 6 on second repetition`() {
        val today = LocalDate.of(2026, 12, 8)
        val first = Sm2Scheduler.review(baseCard, ReviewRating.GOOD, today, 2000L)
        assertEquals(1, first.intervalDays)
        assertEquals(1, first.reps)
        assertEquals("2026-12-09", first.dueDate)

        val second = Sm2Scheduler.review(first, ReviewRating.GOOD, today.plusDays(1), 3000L)
        assertEquals(6, second.intervalDays)
        assertEquals(2, second.reps)
        assertEquals("2026-12-15", second.dueDate)
    }

    @Test
    fun `again rating resets reps and schedules next day`() {
        val reviewed = baseCard.copy(reps = 3, intervalDays = 10, easeFactor = 2.5)
        val reset = Sm2Scheduler.review(reviewed, ReviewRating.AGAIN, LocalDate.of(2026, 12, 8), 5000L)
        assertEquals(0, reset.reps)
        assertEquals(1, reset.intervalDays)
        assertEquals("2026-12-09", reset.dueDate)
        assertTrue(reset.easeFactor >= 1.3)
    }
}
