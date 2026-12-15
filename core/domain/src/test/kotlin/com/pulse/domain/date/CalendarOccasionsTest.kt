package com.pulse.domain.date

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class CalendarOccasionsTest {

    @Test
    fun `hijri calendar converts known dates within expected range`() {
        val h = HijriCalendar.fromLocalDate(LocalDate.of(2026, 12, 15))
        assertEquals(1448, h.year)
        assertTrue(h.month in 1..12)
        assertTrue(h.day in 1..30)
        assertTrue(h.monthName.isNotBlank())
    }

    @Test
    fun `occasionsOn filters by enabled categories cleanly`() {
        // March 14 = Pi Day (WORLD_FAMOUS) + Einstein birth / Hawking death (ON_THIS_DAY_BIO)
        val piDay = LocalDate.of(2026, 3, 14)
        val worldOnly = CalendarOccasions.occasionsOn(piDay, setOf(OccasionCategory.WORLD_FAMOUS))
        assertTrue(worldOnly.any { it.category == OccasionCategory.WORLD_FAMOUS })
        assertTrue(worldOnly.none { it.category == OccasionCategory.ON_THIS_DAY_BIO })

        val bioOnly = CalendarOccasions.occasionsOn(piDay, setOf(OccasionCategory.ON_THIS_DAY_BIO))
        assertTrue(bioOnly.any { it.title.contains("اینشتین") })
        assertTrue(bioOnly.none { it.category == OccasionCategory.WORLD_FAMOUS })
    }
}
