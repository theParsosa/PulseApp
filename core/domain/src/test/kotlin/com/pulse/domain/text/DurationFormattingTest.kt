package com.pulse.domain.text

import org.junit.Assert.assertEquals
import org.junit.Test

class DurationFormattingTest {
    @Test
    fun `formats under 60 minutes in minutes`() {
        assertEquals("۰ دقیقه", 0.toPersianDuration())
        assertEquals("۴۷ دقیقه", 47.toPersianDuration())
    }

    @Test
    fun `formats exact hours without trailing minutes`() {
        assertEquals("۱ ساعت", 60.toPersianDuration())
        assertEquals("۲ ساعت", 120.toPersianDuration())
    }

    @Test
    fun `formats hours and remaining minutes`() {
        assertEquals("۱ ساعت و ۳۰ دقیقه", 90.toPersianDuration())
        assertEquals("۷ ساعت و ۲۷ دقیقه", 447.toPersianDuration())
    }
}
