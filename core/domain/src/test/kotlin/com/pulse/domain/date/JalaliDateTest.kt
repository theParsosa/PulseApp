package com.pulse.domain.date

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class JalaliDateTest {
    @Test
    fun `converts 2026-12-08 to 1405 Azar 17`() {
        val jalali = JalaliCalendar.fromLocalDate(LocalDate.of(2026, 12, 8))
        assertEquals(1405, jalali.year)
        assertEquals(9, jalali.month)
        assertEquals(17, jalali.day)
        assertEquals("۱۷ آذر ۱۴۰۵", jalali.formatLongPersian())
        assertEquals("۱۷ آذر", jalali.formatShortPersian())
    }

    @Test
    fun `converts Nowruz 2026-03-21 to 1405 Farvardin 1`() {
        val jalali = JalaliCalendar.fromLocalDate(LocalDate.of(2026, 3, 21))
        assertEquals(1405, jalali.year)
        assertEquals(1, jalali.month)
        assertEquals(1, jalali.day)
    }

    @Test
    fun `converts 2027-01-01 to 1405 Dey 11`() {
        val jalali = JalaliCalendar.fromLocalDate(LocalDate.of(2027, 1, 1))
        assertEquals(1405, jalali.year)
        assertEquals(10, jalali.month)
        assertEquals(11, jalali.day)
    }

    @Test
    fun `round trips every date in 1404 to 1406 cleanly`() {
        for (jy in 1404..1406) {
            for (jm in 1..12) {
                val len = JalaliCalendar.monthLength(jy, jm)
                for (jd in 1..len) {
                    val g = JalaliCalendar.toLocalDate(jy, jm, jd)
                    val back = JalaliCalendar.fromLocalDate(g)
                    assertEquals(JalaliDate(jy, jm, jd), back)
                }
            }
        }
    }
}
