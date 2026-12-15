package com.pulse.domain.date

import com.pulse.domain.text.toPersianDigits
import java.time.LocalDate
import kotlin.math.floor

data class HijriDate(
    val year: Int,
    val month: Int,
    val day: Int,
) {
    val monthName: String get() = HIJRI_MONTHS.getOrElse(month - 1) { "" }

    fun formatShortPersian(): String = "${day.toPersianDigits()} $monthName"

    fun formatLongPersian(): String = "${day.toPersianDigits()} $monthName ${year.toPersianDigits()}"

    companion object {
        private val HIJRI_MONTHS = listOf(
            "محرم", "صفر", "ربیع‌الاول", "ربیع‌الثانی",
            "جمادی‌الاول", "جمادی‌الثانی", "رجب", "شعبان",
            "رمضان", "شوال", "ذی‌القعده", "ذی‌الحجه",
        )
    }
}

object HijriCalendar {
    /**
     * Converts a Gregorian [LocalDate] to an astronomical/Kuwaiti tabular [HijriDate].
     */
    fun fromLocalDate(date: LocalDate): HijriDate {
        val jd = toJulianDay(date.year, date.monthValue, date.dayOfMonth)
        var l = jd - 1948440 + 10632
        val n = floor((l - 1) / 10631.0).toInt()
        l = l - 10631 * n + 354
        val j = (floor((10985 - l) / 5316.0).toInt()) *
            (floor((50 * l) / 17719.0).toInt()) +
            (floor(l / 5670.0).toInt()) *
            (floor((43 * l) / 15238.0).toInt())
        l = l - (floor((30 - j) / 15.0).toInt()) *
            (floor((17719 * j) / 50.0).toInt()) -
            (floor(j / 16.0).toInt()) *
            (floor((15238 * j) / 43.0).toInt()) + 29
        val month = floor((24 * l) / 709.0).toInt()
        val day = l - floor((709 * month) / 24.0).toInt()
        val year = 30 * n + j - 30
        return HijriDate(year = year, month = month.coerceIn(1, 12), day = day.coerceIn(1, 30))
    }

    private fun toJulianDay(y: Int, m: Int, d: Int): Int {
        val a = (14 - m) / 12
        val yAdj = y + 4800 - a
        val mAdj = m + 12 * a - 3
        return d + (153 * mAdj + 2) / 5 + 365 * yAdj + yAdj / 4 - yAdj / 100 + yAdj / 400 - 32045
    }
}

object GregorianPersianFormatter {
    private val MONTHS_FA = listOf(
        "ژانویه", "فوریه", "مارس", "آوریل", "مه", "ژوئن",
        "ژوئیه", "اوت", "سپتامبر", "اکتبر", "نوامبر", "دسامبر",
    )

    private val MONTHS_SHORT_EN = listOf(
        "Jan", "Feb", "Mar", "Apr", "May", "Jun",
        "Jul", "Aug", "Sep", "Oct", "Nov", "Dec",
    )

    fun formatPersian(date: LocalDate): String {
        val m = MONTHS_FA.getOrElse(date.monthValue - 1) { "" }
        return "${date.dayOfMonth.toPersianDigits()} $m ${date.year.toPersianDigits()}"
    }

    fun formatCompactEn(date: LocalDate): String {
        val m = MONTHS_SHORT_EN.getOrElse(date.monthValue - 1) { "" }
        return "${date.dayOfMonth} $m ${date.year}"
    }
}
