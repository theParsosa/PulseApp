package com.pulse.domain.text

/**
 * Formats a duration in minutes to natural Persian:
 * - < 60: "۴۷ دقیقه"
 * - exact hours: "۲ ساعت"
 * - hours + minutes: "۱ ساعت و ۳۰ دقیقه"
 */
fun Int.toPersianDuration(): String {
    val safe = coerceAtLeast(0)
    if (safe < 60) return "${safe.toPersianDigits()} دقیقه"
    val hours = safe / 60
    val mins = safe % 60
    return if (mins == 0) {
        "${hours.toPersianDigits()} ساعت"
    } else {
        "${hours.toPersianDigits()} ساعت و ${mins.toPersianDigits()} دقیقه"
    }
}

/** Compact duration label for tight chips/badges (e.g. "۴۷د", "۲س", "۱س ۳۰د"). */
fun Int.toPersianDurationCompact(): String {
    val safe = coerceAtLeast(0)
    if (safe < 60) return "${safe.toPersianDigits()}د"
    val hours = safe / 60
    val mins = safe % 60
    return if (mins == 0) {
        "${hours.toPersianDigits()}س"
    } else {
        "${hours.toPersianDigits()}س ${mins.toPersianDigits()}د"
    }
}
