package com.pulse.domain.text

private const val LRI = "\u2066"
private const val PDI = "\u2069"

// Matches Latin/digit runs (including internal spaces, hyphens, &, /, ., :, parentheses)
// anchored by at least one ASCII letter.
private val LATIN_RUN_REGEX =
    Regex("""[A-Za-z][A-Za-z0-9\s\-_/+&.,:()]*[A-Za-z0-9)]|[A-Za-z]""")

fun String.bidiIsolate(): String {
    if (isEmpty() || none { it in 'A'..'Z' || it in 'a'..'z' }) return this
    return LATIN_RUN_REGEX.replace(this) { match ->
        val raw = match.value
        val leading = raw.takeWhile { it == ' ' }
        val trailing = raw.takeLastWhile { it == ' ' }
        val core = raw.trim()
        if (core.isEmpty()) raw else "$leading$LRI$core$PDI$trailing"
    }
}

fun Int.toPersianDigits(): String = toString().toPersianDigits()

fun String.toPersianDigits(): String = buildString(length) {
    for (ch in this@toPersianDigits) {
        append(
            when (ch) {
                in '0'..'9' -> ('۰'.code + (ch - '0')).toChar()
                else -> ch
            }
        )
    }
}
