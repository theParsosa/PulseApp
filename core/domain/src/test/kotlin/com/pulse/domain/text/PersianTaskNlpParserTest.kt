package com.pulse.domain.text

import com.pulse.domain.model.RecurrenceType
import com.pulse.domain.model.TaskPriority
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class PersianTaskNlpParserTest {
    private val today = LocalDate.of(2026, 12, 15) // Tuesday

    @Test
    fun `parses colloquial study task with tomorrow and explicit morning hour`() {
        val parsed = PersianTaskNlpParser.parse("خوندن شیمی فردا ساعت ۷ صبح", today)
        assertEquals("خوندن شیمی", parsed.cleanTitle)
        assertEquals(today.plusDays(1), parsed.scheduledDate)
        assertEquals("07:00", parsed.scheduledTime)
    }

    @Test
    fun `parses recurring habit with fuzzy morning hint`() {
        val parsed = PersianTaskNlpParser.parse("مسواک زدن هر روز صبح", today)
        assertEquals("مسواک زدن", parsed.cleanTitle)
        assertEquals(RecurrenceType.DAILY, parsed.recurrence?.type)
        assertEquals("08:00", parsed.scheduledTime)
    }

    @Test
    fun `parses even days evening duration and urgency`() {
        val parsed = PersianTaskNlpParser.parse("تمرین الگوریتم روزهای زوج ساعت ۷ و نیم شب ۴۵ دقیقه فوری", today)
        assertEquals("تمرین الگوریتم", parsed.cleanTitle)
        assertEquals(RecurrenceType.SPECIFIC_DAYS, parsed.recurrence?.type)
        assertEquals(
            setOf(DayOfWeek.SATURDAY.value, DayOfWeek.MONDAY.value, DayOfWeek.WEDNESDAY.value),
            parsed.recurrence?.daysOfWeek,
        )
        assertEquals("19:30", parsed.scheduledTime)
        assertEquals(45, parsed.estimatedMinutes)
        assertEquals(TaskPriority.ESSENTIAL, parsed.priority)
    }

    @Test
    fun `plain title leaves fields untouched`() {
        val parsed = PersianTaskNlpParser.parse("خرید دفترچه یادداشت", today)
        assertEquals("خرید دفترچه یادداشت", parsed.cleanTitle)
        assertNull(parsed.scheduledDate)
        assertNull(parsed.scheduledTime)
        assertNull(parsed.recurrence)
    }

    @Test
    fun `parses every friday recurrence`() {
        val parsed = PersianTaskNlpParser.parse("مرور هفتگی هر جمعه", today)
        assertEquals("مرور هفتگی", parsed.cleanTitle)
        assertEquals(RecurrenceType.SPECIFIC_DAYS, parsed.recurrence?.type)
        assertEquals(setOf(DayOfWeek.FRIDAY.value), parsed.recurrence?.daysOfWeek)
        assertEquals(DayOfWeek.FRIDAY, parsed.scheduledDate?.dayOfWeek)
    }

    @Test
    fun `parses monthly day of month in persian`() {
        val parsed = PersianTaskNlpParser.parse("پرداخت اجاره ۲۳ ام هر ماه", today)
        assertEquals("پرداخت اجاره", parsed.cleanTitle)
        assertEquals(RecurrenceType.MONTHLY, parsed.recurrence?.type)
        assertEquals(23, parsed.recurrence?.dayOfMonth)
    }

    @Test
    fun `parses afternoon hour without explicit saat keyword`() {
        val parsed = PersianTaskNlpParser.parse("کلاس زبان فردا ۳ بعد از ظهر", today)
        assertEquals("کلاس زبان", parsed.cleanTitle)
        assertEquals(today.plusDays(1), parsed.scheduledDate)
        assertEquals("15:00", parsed.scheduledTime)
    }

    @Test
    fun `parses quarter-to and quarter-past colloquial times`() {
        val p1 = PersianTaskNlpParser.parse("جلسه تیم یه ربع به ۵ عصر", today)
        assertEquals("جلسه تیم", p1.cleanTitle)
        assertEquals("16:45", p1.scheduledTime)

        val p2 = PersianTaskNlpParser.parse("مطالعه ۸ و ربع شب", today)
        assertEquals("مطالعه", p2.cleanTitle)
        assertEquals("20:15", p2.scheduledTime)
    }

    @Test
    fun `parses compound duration and quarter hour`() {
        val p1 = PersianTaskNlpParser.parse("حل تست یک ساعت و بیست دقیقه", today)
        assertEquals("حل تست", p1.cleanTitle)
        assertEquals(80, p1.estimatedMinutes)

        val p2 = PersianTaskNlpParser.parse("مرور فلش‌کارت ربع ساعت", today)
        assertEquals("مرور فلش‌کارت", p2.cleanTitle)
        assertEquals(15, p2.estimatedMinutes)
    }

    @Test
    fun `parses multi-weekday and plural weekday recurrences`() {
        val p1 = PersianTaskNlpParser.parse("باشگاه شنبه و سه‌شنبه ساعت ۶ عصر", today)
        assertEquals("باشگاه", p1.cleanTitle)
        assertEquals(RecurrenceType.SPECIFIC_DAYS, p1.recurrence?.type)
        assertEquals(setOf(DayOfWeek.SATURDAY.value, DayOfWeek.TUESDAY.value), p1.recurrence?.daysOfWeek)
        assertEquals("18:00", p1.scheduledTime)

        val p2 = PersianTaskNlpParser.parse("استراحت فعال جمعه‌ها", today)
        assertEquals("استراحت فعال", p2.cleanTitle)
        assertEquals(RecurrenceType.SPECIFIC_DAYS, p2.recurrence?.type)
        assertEquals(setOf(DayOfWeek.FRIDAY.value), p2.recurrence?.daysOfWeek)
    }

    @Test
    fun `parses every other day, biweekly, and first or last of month`() {
        val p1 = PersianTaskNlpParser.parse("مرور لغات یک روز در میان", today)
        assertEquals(RecurrenceType.INTERVAL_DAYS, p1.recurrence?.type)
        assertEquals(2, p1.recurrence?.intervalDays)

        val p2 = PersianTaskNlpParser.parse("آزمون شبیه‌ساز هر ۲ هفته", today)
        assertEquals(RecurrenceType.INTERVAL_DAYS, p2.recurrence?.type)
        assertEquals(14, p2.recurrence?.intervalDays)

        val p3 = PersianTaskNlpParser.parse("بستن حساب اول هر ماه", today)
        assertEquals(RecurrenceType.MONTHLY, p3.recurrence?.type)
        assertEquals(1, p3.recurrence?.dayOfMonth)
    }

    @Test
    fun `parses explicit jalali named and numeric dates and relative days`() {
        val p1 = PersianTaskNlpParser.parse("امتحان روان‌پزشکی ۶ دی ۱۴۰۵", today)
        assertEquals("امتحان روان‌پزشکی", p1.cleanTitle)
        assertEquals(LocalDate.of(2026, 12, 27), p1.scheduledDate)

        val p2 = PersianTaskNlpParser.parse("تحویل پروژه 1405/10/06 14:30 حتماً", today)
        assertEquals("تحویل پروژه", p2.cleanTitle)
        assertEquals(LocalDate.of(2026, 12, 27), p2.scheduledDate)
        assertEquals("14:30", p2.scheduledTime)
        assertEquals(TaskPriority.ESSENTIAL, p2.priority)

        val p3 = PersianTaskNlpParser.parse("تماس با دکتر ۳ روز دیگه", today)
        assertEquals("تماس با دکتر", p3.cleanTitle)
        assertEquals(today.plusDays(3), p3.scheduledDate)
    }

    @Test
    fun `preserves numeric titles and handles half-space and arabic digits`() {
        val numericTitle = PersianTaskNlpParser.parse("گزارش فصل ۳", today)
        assertEquals("گزارش فصل ۳", numericTitle.cleanTitle)
        assertNull(numericTitle.scheduledDate)
        assertNull(numericTitle.scheduledTime)

        val pasFardaJoiner = PersianTaskNlpParser.parse("پس‌فردا جلسه با تیم Android", today)
        assertEquals(today.plusDays(2), pasFardaJoiner.scheduledDate)
        assertEquals("جلسه با تیم Android", pasFardaJoiner.cleanTitle)

        val pasFardaSpace = PersianTaskNlpParser.parse("پس فردا نیم ساعت پیاده‌روی", today)
        assertEquals(today.plusDays(2), pasFardaSpace.scheduledDate)
        assertEquals(30, pasFardaSpace.estimatedMinutes)

        val hourAndHalf = PersianTaskNlpParser.parse("مرور Kotlin Flow یک ساعت و نیم", today)
        assertEquals(90, hourAndHalf.estimatedMinutes)

        val arabicDigits = PersianTaskNlpParser.parse("جلسه فردا ١٥:٣٠", today)
        assertEquals(today.plusDays(1), arabicDigits.scheduledDate)
        assertEquals("15:30", arabicDigits.scheduledTime)
    }

    @Test
    fun `parses sunday and tuesday without accidentally adding saturday`() {
        val parsed = PersianTaskNlpParser.parse("خوردن موز هر یکشنبه و سه شنبه", today)
        assertEquals("خوردن موز", parsed.cleanTitle)
        assertEquals(RecurrenceType.SPECIFIC_DAYS, parsed.recurrence?.type)
        assertEquals(
            setOf(DayOfWeek.SUNDAY.value, DayOfWeek.TUESDAY.value),
            parsed.recurrence?.daysOfWeek,
        )

        val wedThu = PersianTaskNlpParser.parse("ورزش هر چهارشنبه و پنجشنبه", today)
        assertEquals(
            setOf(DayOfWeek.WEDNESDAY.value, DayOfWeek.THURSDAY.value),
            wedThu.recurrence?.daysOfWeek,
        )
    }

    @Test
    fun `parses hourly interval recurrence like every 6 hours`() {
        val p1 = PersianTaskNlpParser.parse("خوردن قرص هر ۶ ساعت", today)
        assertEquals("خوردن قرص", p1.cleanTitle)
        assertEquals(RecurrenceType.DAILY, p1.recurrence?.type)
        assertEquals(6, p1.recurrence?.intervalHours)

        val p2 = PersianTaskNlpParser.parse("نوشیدن آب هر 2 ساعت یک بار", today)
        assertEquals("نوشیدن آب", p2.cleanTitle)
        assertEquals(2, p2.recurrence?.intervalHours)
    }
}
