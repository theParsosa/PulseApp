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

        fun monthName(month: Int): String = MONTH_NAMES[(month - 1).coerceIn(0, 11)]
    }
}

object JalaliCalendar {
    private val GREGORIAN_DAYS_IN_MONTH = intArrayOf(0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334)

    fun isLeapYear(jy: Int): Boolean {
        val breaks = intArrayOf(-61, 9, 38, 199, 426, 686, 756, 818, 1111, 1181, 1210, 1635, 2060, 2097, 2192, 2262, 2324, 2394, 2456, 3178)
        var bl = breaks.size
        var jp = breaks[0]
        var jump = 0
        for (i in 1 until bl) {
            val jm = breaks[i]
            jump = jm - jp
            if (jy < jm) break
            jp = jm
        }
        var n = jy - jp
        if (jump - n < 6) n = n - jump + ((jump + 4) / 33) * 33
        var leap = (((n + 1) % 33) - 1) % 4
        if (leap == -1) leap = 4
        return leap == 0
    }

    fun monthLength(jy: Int, jm: Int): Int = when {
        jm in 1..6 -> 31
        jm in 7..11 -> 30
        jm == 12 -> if (isLeapYear(jy)) 30 else 29
        else -> 30
    }

    fun isValid(jy: Int, jm: Int, jd: Int): Boolean {
        if (jm !in 1..12) return false
        return jd in 1..monthLength(jy, jm)
    }

    fun toLocalDate(jy: Int, jm: Int, jd: Int): LocalDate {
        val gyBase = jy + 1595
        var days = -355668 + (365 * gyBase) + ((gyBase / 33) * 8) + (((gyBase % 33) + 3) / 4) + jd +
            if (jm < 7) (jm - 1) * 31 else ((jm - 7) * 30) + 186
        var gy = 400 * (days / 146097)
        days %= 146097
        if (days > 36524) {
            gy += 100 * (--days / 36524)
            days %= 36524
            if (days >= 365) days++
        }
        gy += 4 * (days / 1461)
        days %= 1461
        if (days > 365) {
            gy += (days - 1) / 365
            days = (days - 1) % 365
        }
        var gd = days + 1
        val isGLeap = (gy % 4 == 0 && gy % 100 != 0) || (gy % 400 == 0)
        val gDaysInMonth = intArrayOf(0, 31, if (isGLeap) 29 else 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31)
        var gm = 0
        while (gm < 13 && gd > gDaysInMonth[gm]) {
            gd -= gDaysInMonth[gm]
            gm++
        }
        return LocalDate.of(gy, gm, gd)
    }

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
