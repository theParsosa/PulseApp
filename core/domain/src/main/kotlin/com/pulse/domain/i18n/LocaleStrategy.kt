package com.pulse.domain.i18n

import com.pulse.domain.date.JalaliCalendar
import com.pulse.domain.text.toPersianDigits
import com.pulse.domain.text.toPersianDuration
import com.pulse.domain.text.toPersianDurationCompact
import java.time.LocalDate

interface CalendarFormatter {
    fun formatFullDate(date: LocalDate): String
    fun formatShortDate(date: LocalDate): String
    fun formatMonthYear(date: LocalDate): String
    fun formatWeekday(date: LocalDate): String
    fun formatDigits(input: String): String
    fun formatDuration(minutes: Int, compact: Boolean = false): String
}

object PersianJalaliCalendarFormatter : CalendarFormatter {
    private val WEEKDAYS = listOf("شنبه", "یکشنبه", "دوشنبه", "سه‌شنبه", "چهارشنبه", "پنجشنبه", "جمعه")

    override fun formatFullDate(date: LocalDate): String =
        JalaliCalendar.fromLocalDate(date).formatLongPersian()

    override fun formatShortDate(date: LocalDate): String =
        JalaliCalendar.fromLocalDate(date).formatShortPersian()

    override fun formatMonthYear(date: LocalDate): String {
        val j = JalaliCalendar.fromLocalDate(date)
        return "${j.monthName} ${j.year.toPersianDigits()}"
    }

    override fun formatWeekday(date: LocalDate): String {
        val irIdx = (date.dayOfWeek.value + 1) % 7
        return WEEKDAYS[irIdx]
    }

    override fun formatDigits(input: String): String = input.toPersianDigits()

    override fun formatDuration(minutes: Int, compact: Boolean): String =
        if (compact) minutes.toPersianDurationCompact() else minutes.toPersianDuration()
}
