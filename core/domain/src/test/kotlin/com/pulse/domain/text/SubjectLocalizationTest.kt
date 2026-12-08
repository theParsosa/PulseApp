package com.pulse.domain.text

import org.junit.Assert.assertEquals
import org.junit.Test

class SubjectLocalizationTest {
    @Test
    fun `maps known plan subjects to Persian`() {
        assertEquals("نورولوژی", "Neurology".toPersianSubject())
        assertEquals("زنان و زایمان", "OB/GYN".toPersianSubject())
        assertEquals("داخلی - قلب", "IM - Cardiology".toPersianSubject())
        assertEquals("همه", "All".toPersianSubject())
    }

    @Test
    fun `falls back to original string for custom subjects`() {
        assertEquals("Custom Topic", "Custom Topic".toPersianSubject())
    }
}
