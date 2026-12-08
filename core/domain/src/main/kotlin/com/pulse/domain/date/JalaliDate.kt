package com.pulse.domain.date

import com.pulse.domain.text.toPersianDigits
import java.time.LocalDate

data class JalaliDate(
    val year: Int,
    val month: Int,
    val day: Int,
) {
    val monthName: String
        get() = MONTH_NAMES[month - 1]

    fun formatShortPersian(): String = "${day.toPersianDigits()} $monthName"

    fun formatLongPersian(): String = "${day.toPersianDigits()} $monthName ${year.toPersianDigits()}"

    companion object {
        private val MONTH_NAMES = listOf(
            "فروردین", "اردیبهشت", "خرداد",
            "تیر", "مرداد", "شهریور",
            "مهر", "آبان", "آذر",
            "دی", "بهمن", "اسفند",
        )
    }
}

object JalaliCalendar {
    private val GREGORIAN_DAYS_IN_MONTH = intArrayOf(0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334)

    fun fromLocalDate(date: LocalDate): JalaliDate {
        val gy = date.year
        val gm = date.monthValue
        val gd = date.dayOfMonth

        val gy2 = if (gm > 2) gy + 1 else gy
        var days = 355666 + (365 * gy) + ((gy2 + 3) / 4) - ((gy2 + 99) / 100) + ((gy2 + 399) / 400) + gd + GREGORIAN_DAYS_IN_MONTH[gm - 1]
        var jy = -1595 + (33 * (days / 12053))
        days %= 12053
        jy += 4 * (days / 1461)
        days %= 1461
        if (days > 365) {
            jy += (days - 1) / 365
            days = (days - 1) % 365
        }
        val jm: Int
        val jd: Int
        if (days < 186) {
            jm = 1 + (days / 31)
            jd = 1 + (days % 31)
        } else {
            jm = 7 + ((days - 186) / 30)
            jd = 1 + ((days - 186) % 30)
        }
        return JalaliDate(year = jy, month = jm, day = jd)
    }

    fun formatShort(date: LocalDate): String = fromLocalDate(date).formatShortPersian()
}
