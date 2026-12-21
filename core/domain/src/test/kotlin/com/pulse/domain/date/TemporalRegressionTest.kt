package com.pulse.domain.date

import com.pulse.domain.engine.RecurrenceEngine
import com.pulse.domain.model.RecurrenceRule
import com.pulse.domain.model.RecurrenceType
import com.pulse.domain.model.StudyItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class TemporalRegressionTest {
    @Test
    fun `leap year detection matches known Jalali leap years`() {
        assertTrue(JalaliCalendar.isLeapYear(1399))
        assertTrue(JalaliCalendar.isLeapYear(1403))
        assertFalse(JalaliCalendar.isLeapYear(1404))
        assertFalse(JalaliCalendar.isLeapYear(1405))
        assertFalse(JalaliCalendar.isLeapYear(1406))
        assertTrue(JalaliCalendar.isLeapYear(1408))
    }

    @Test
    fun `isValid rejects invalid Esfand and out-of-range months`() {
        assertTrue(JalaliCalendar.isValid(1403, 12, 30)) // leap year
        assertFalse(JalaliCalendar.isValid(1404, 12, 30)) // non-leap year
        assertFalse(JalaliCalendar.isValid(1405, 7, 31)) // Mehr has 30 days
        assertTrue(JalaliCalendar.isValid(1405, 6, 31)) // Shahrivar has 31 days
        assertFalse(JalaliCalendar.isValid(1405, 0, 1))
        assertFalse(JalaliCalendar.isValid(1405, 13, 1))
    }

    @Test
    fun `monthly recurrence anchored on day 31 clamps to month end and returns to 31`() {
        val anchor = JalaliCalendar.toLocalDate(1405, 6, 31) // Shahrivar 31
        val item = StudyItem(
            id = "m31",
            title = "بستن گزارش ماه",
            scheduledDate = anchor.toString(),
            recurrence = RecurrenceRule(type = RecurrenceType.MONTHLY, dayOfMonth = 31),
        )

        // Mehr (30 days) clamps to 30
        assertFalse(RecurrenceEngine.occursOn(item, JalaliCalendar.toLocalDate(1405, 7, 29)))
        assertTrue(RecurrenceEngine.occursOn(item, JalaliCalendar.toLocalDate(1405, 7, 30)))

        // Non-leap Esfand 1405 (29 days) clamps to 29
        assertFalse(RecurrenceEngine.occursOn(item, JalaliCalendar.toLocalDate(1405, 12, 28)))
        assertTrue(RecurrenceEngine.occursOn(item, JalaliCalendar.toLocalDate(1405, 12, 29)))

        // Farvardin 1406 (31 days) returns to original anchor day 31
        assertFalse(RecurrenceEngine.occursOn(item, JalaliCalendar.toLocalDate(1406, 1, 29)))
        assertFalse(RecurrenceEngine.occursOn(item, JalaliCalendar.toLocalDate(1406, 1, 30)))
        assertTrue(RecurrenceEngine.occursOn(item, JalaliCalendar.toLocalDate(1406, 1, 31)))
    }

    @Test
    fun `year transition from Esfand to Farvardin is contiguous`() {
        val lastNonLeap = JalaliCalendar.toLocalDate(1405, 12, 29)
        val nowruz1406 = JalaliCalendar.toLocalDate(1406, 1, 1)
        assertEquals(lastNonLeap.plusDays(1), nowruz1406)

        val lastLeap = JalaliCalendar.toLocalDate(1403, 12, 30)
        val nowruz1404 = JalaliCalendar.toLocalDate(1404, 1, 1)
        assertEquals(lastLeap.plusDays(1), nowruz1404)
    }

    @Test
    fun `skipOccurrence hides only skipped date without altering series anchor`() {
        val start = LocalDate.of(2026, 6, 1)
        val item = StudyItem(
            id = "daily-1",
            title = "پیاده‌روی",
            scheduledDate = start.toString(),
            recurrence = RecurrenceRule(type = RecurrenceType.DAILY),
        )
        val skippedDay = start.plusDays(2)
        val afterSkip = RecurrenceEngine.skipOccurrence(item, skippedDay)

        assertEquals(start.toString(), afterSkip.scheduledDate)
        assertTrue(RecurrenceEngine.occursOn(afterSkip, start))
        assertTrue(RecurrenceEngine.occursOn(afterSkip, start.plusDays(1)))
        assertFalse(RecurrenceEngine.occursOn(afterSkip, skippedDay))
        assertTrue(RecurrenceEngine.occursOn(afterSkip, start.plusDays(3)))

        val restored = RecurrenceEngine.unskipOccurrence(afterSkip, skippedDay)
        assertTrue(RecurrenceEngine.occursOn(restored, skippedDay))
    }
}
