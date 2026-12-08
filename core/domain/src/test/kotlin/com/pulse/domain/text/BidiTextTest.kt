package com.pulse.domain.text

import org.junit.Assert.assertEquals
import org.junit.Test

class BidiTextTest {
    @Test
    fun `isolates embedded English medical terms inside Persian sentence`() {
        val input = "مرور فصل Neurology - Stroke (D12)"
        val expected = "مرور فصل \u2066Neurology - Stroke (D12)\u2069"
        assertEquals(expected, input.bidiIsolate())
    }

    @Test
    fun `leaves pure Persian string unchanged`() {
        val input = "برنامه مطالعه امروز"
        assertEquals(input, input.bidiIsolate())
    }

    @Test
    fun `isolates standalone English title`() {
        val input = "Imaging & Coma"
        assertEquals("\u2066Imaging & Coma\u2069", input.bidiIsolate())
    }
}
