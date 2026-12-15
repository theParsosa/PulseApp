package com.pulse.domain.engine

import com.pulse.domain.model.ItemCompletion
import com.pulse.domain.model.RecurrenceRule
import com.pulse.domain.model.RecurrenceType
import com.pulse.domain.model.StudyItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class RecurrenceEngineTest {
    private fun baseItem(
        scheduledDate: String? = "2026-12-12", // Saturday
        rule: RecurrenceRule? = null,
        archived: Boolean = false,
        deletedAt: Long? = null,
    ) = StudyItem(
        id = "item_1",
        title = "Test",
        scheduledDate = scheduledDate,
        recurrence = rule,
        isArchived = archived,
        deletedAt = deletedAt,
    )

    @Test
    fun `daily recurrence honors anchor, endDate, archive and delete`() {
        val item = baseItem(
            scheduledDate = "2026-12-12",
            rule = RecurrenceRule(type = RecurrenceType.DAILY, endDate = "2026-12-15"),
        )
        assertFalse(RecurrenceEngine.occursOn(item, LocalDate.of(2026, 12, 11)))
        assertTrue(RecurrenceEngine.occursOn(item, LocalDate.of(2026, 12, 12)))
        assertTrue(RecurrenceEngine.occursOn(item, LocalDate.of(2026, 12, 15)))
        assertFalse(RecurrenceEngine.occursOn(item, LocalDate.of(2026, 12, 16)))

        assertFalse(RecurrenceEngine.occursOn(item.copy(isArchived = true), LocalDate.of(2026, 12, 13)))
        assertFalse(RecurrenceEngine.occursOn(item.copy(deletedAt = 1L), LocalDate.of(2026, 12, 13)))
    }

    @Test
    fun `weekdays recurrence matches Iranian Sat through Wed only`() {
        val item = baseItem(
            scheduledDate = "2026-12-12", // Sat
            rule = RecurrenceRule(type = RecurrenceType.WEEKDAYS),
        )
        assertTrue(RecurrenceEngine.occursOn(item, LocalDate.of(2026, 12, 12))) // Sat
        assertTrue(RecurrenceEngine.occursOn(item, LocalDate.of(2026, 12, 13))) // Sun
        assertTrue(RecurrenceEngine.occursOn(item, LocalDate.of(2026, 12, 14))) // Mon
        assertTrue(RecurrenceEngine.occursOn(item, LocalDate.of(2026, 12, 15))) // Tue
        assertTrue(RecurrenceEngine.occursOn(item, LocalDate.of(2026, 12, 16))) // Wed
        assertFalse(RecurrenceEngine.occursOn(item, LocalDate.of(2026, 12, 17))) // Thu
        assertFalse(RecurrenceEngine.occursOn(item, LocalDate.of(2026, 12, 18))) // Fri
    }

    @Test
    fun `specific days zoj-fard, weekly and interval days work cleanly`() {
        val zoj = baseItem(
            scheduledDate = "2026-12-12",
            rule = RecurrenceRule(
                type = RecurrenceType.SPECIFIC_DAYS,
                daysOfWeek = setOf(
                    DayOfWeek.SATURDAY.value,
                    DayOfWeek.MONDAY.value,
                    DayOfWeek.WEDNESDAY.value,
                ),
            ),
        )
        assertTrue(RecurrenceEngine.occursOn(zoj, LocalDate.of(2026, 12, 12))) // Sat
        assertFalse(RecurrenceEngine.occursOn(zoj, LocalDate.of(2026, 12, 13))) // Sun
        assertTrue(RecurrenceEngine.occursOn(zoj, LocalDate.of(2026, 12, 14))) // Mon

        val every3 = baseItem(
            scheduledDate = "2026-12-12",
            rule = RecurrenceRule(type = RecurrenceType.INTERVAL_DAYS, intervalDays = 3),
        )
        assertTrue(RecurrenceEngine.occursOn(every3, LocalDate.of(2026, 12, 12)))
        assertFalse(RecurrenceEngine.occursOn(every3, LocalDate.of(2026, 12, 14)))
        assertTrue(RecurrenceEngine.occursOn(every3, LocalDate.of(2026, 12, 15)))

        assertEquals("2026-12-15", RecurrenceEngine.occurrenceKey(every3, LocalDate.of(2026, 12, 15)))
        assertEquals(ItemCompletion.ONCE, RecurrenceEngine.occurrenceKey(baseItem(), LocalDate.of(2026, 12, 15)))
    }
}
