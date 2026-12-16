package com.pulse.domain.text

private const val LRI = "\u2066"
private const val PDI = "\u2069"

// Matches Latin/digit runs (including internal spaces, hyphens, &, /, ., :, parentheses)
// anchored by at least one ASCII letter.
private val LATIN_RUN_REGEX =
    Regex("""[A-Za-z][A-Za-z0-9\s\-_/+&.,:()]*[A-Za-z0-9)]|[A-Za-z]""")

/**
 * Wraps Latin runs in LRI/PDI. Idempotent: text already inside an LRI…PDI
 * isolate (manual or from a previous call) is passed through untouched.
 */
fun String.bidiIsolate(): String {
    if (isEmpty() || none { it in 'A'..'Z' || it in 'a'..'z' }) return this
    if (LRI[0] !in this) return isolateLatinRuns(this)
    val out = StringBuilder(length + 8)
    val plain = StringBuilder()
    var depth = 0
    for (ch in this) {
        when {
            ch == LRI[0] -> {
                if (depth == 0) {
                    out.append(isolateLatinRuns(plain.toString()))
                    plain.clear()
                }
                depth++
                out.append(ch)
            }
            ch == PDI[0] && depth > 0 -> {
                depth--
                out.append(ch)
            }
            depth > 0 -> out.append(ch)
            else -> plain.append(ch)
        }
    }
    out.append(isolateLatinRuns(plain.toString()))
    return out.toString()
}

private fun isolateLatinRuns(text: String): String {
    if (text.none { it in 'A'..'Z' || it in 'a'..'z' }) return text
    return LATIN_RUN_REGEX.replace(text) { match ->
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
