package com.pulse.domain.text

import org.junit.Assert.assertEquals
import org.junit.Test

class TaskLocalizationTest {
    @Test
    fun `translates numbered and static task titles with Persian digits`() {
        assertEquals("معاینه‌ی نورولوژیک — بخش ۱", "Neurological Exam P1".toPersianTaskTitle())
        assertEquals("تصویربرداری و کما", "Imaging & Coma".toPersianTaskTitle())
        assertEquals("دمانس — بخش ۲", "Dementia P2".toPersianTaskTitle())
        assertEquals("ویس ۳ · خونریزی گوارشی (GIB) ۱", "Note 3 · خونریزی گوارشی (GIB) ۱".toPersianTaskTitle())
    }

    @Test
    fun `translates phase titles`() {
        assertEquals("امتحانات بیمارستان + نورولوژی", "1 Hospital + Neuro".toPersianPhaseTitle())
    }
}
