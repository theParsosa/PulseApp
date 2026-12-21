package com.pulse.domain.text

import com.pulse.domain.date.JalaliCalendar
import com.pulse.domain.model.RecurrenceRule
import com.pulse.domain.model.RecurrenceType
import com.pulse.domain.model.TaskPriority
import java.time.DayOfWeek
import java.time.LocalDate

data class ParsedTaskInput(
    val cleanTitle: String,
    val scheduledDate: LocalDate? = null,
    val scheduledTime: String? = null,
    val estimatedMinutes: Int? = null,
    val priority: TaskPriority? = null,
    val recurrence: RecurrenceRule? = null,
) {
    val hasAnyExtraction: Boolean
        get() = scheduledDate != null ||
            scheduledTime != null ||
            estimatedMinutes != null ||
            priority != null ||
            recurrence != null
}

/**
 * Rich colloquial & formal Persian task NLP parser.
 *
 * Supports:
 * - Durations: "۴۵ دقیقه", "یک ساعت و نیم", "۲ ساعت و بیست دقیقه", "ربع ساعت", "30m"
 * - Clock times: "ساعت ۷ صبح", "۳ بعد از ظهر", "۸ و ربع شب", "یه ربع به ۵ عصر", "ده دقیقه به ۹", "14:30"
 * - Fuzzy times: "صبح زود", "صبح", "ظهر", "عصر", "غروب", "شب", "آخر شب", "نصف شب", "فردا شب"
 * - Relative & weekday dates: "امروز", "فردا", "پس‌فردا", "۳ روز دیگه", "هفته بعد", "جمعه آینده"
 * - Jalali dates: "۲۳ آذر", "۱۵ بهمن ۱۴۰۵", "اول دی", "آخر ماه", "1405/10/06", "10/6"
 * - Recurrence: "هر روز", "یک روز در میان", "هر ۲ هفته", "شنبه و سه‌شنبه", "جمعه‌ها", "هر جمعه",
 *   "روزهای زوج/فرد/کاری", "آخر هفته‌ها", "۲۳ ام هر ماه", "اول هر ماه", "آخر هر ماه", "ماهانه"
 * - Priority: "فوری", "ضروری", "حتماً", "مهم", "اختیاری", "اگه شد", "p1"
 */
object PersianTaskNlpParser {

    private val PERSIAN_TO_ASCII = mapOf(
        '۰' to '0', '۱' to '1', '۲' to '2', '۳' to '3', '۴' to '4',
        '۵' to '5', '۶' to '6', '۷' to '7', '۸' to '8', '۹' to '9',
        '٠' to '0', '١' to '1', '٢' to '2', '٣' to '3', '٤' to '4',
        '٥' to '5', '٦' to '6', '٧' to '7', '٨' to '8', '٩' to '9',
    )

    private val WEEKDAY_SPECS = listOf(
        DayOfWeek.SATURDAY to """شنبه""",
        DayOfWeek.SUNDAY to """یک[\s\u200c]*شنبه""",
        DayOfWeek.MONDAY to """دو[\s\u200c]*شنبه""",
        DayOfWeek.TUESDAY to """سه[\s\u200c]*شنبه""",
        DayOfWeek.WEDNESDAY to """چهار[\s\u200c]*شنبه""",
        DayOfWeek.THURSDAY to """پنج[\s\u200c]*شنبه""",
        DayOfWeek.FRIDAY to """جمعه""",
    )

    private val JALALI_MONTH_SPECS = listOf(
        1 to """فروردین""",
        2 to """اردیبهشت""",
        3 to """خرداد""",
        4 to """تیر""",
        5 to """مرداد""",
        6 to """شهریور""",
        7 to """مهر""",
        8 to """آبان""",
        9 to """آذر""",
        10 to """دی""",
        11 to """بهمن""",
        12 to """اسفند""",
    )

    private val WORD_NUMBERS = mapOf(
        "یک" to 1, "یه" to 1, "اول" to 1, "نخست" to 1,
        "دو" to 2, "دوم" to 2,
        "سه" to 3, "سوم" to 3,
        "چهار" to 4, "چهارم" to 4,
        "پنج" to 5, "پنجم" to 5,
        "شش" to 6, "شیش" to 6, "ششم" to 6,
        "هفت" to 7, "هفتم" to 7,
        "هشت" to 8, "هشتم" to 8,
        "نه" to 9, "نهم" to 9,
        "ده" to 10, "دهم" to 10,
        "یازده" to 11, "یازدهم" to 11,
        "دوازده" to 12, "دوازدهم" to 12,
        "پانزده" to 15, "پونزده" to 15,
        "بیست" to 20,
        "بیست و پنج" to 25,
        "سی" to 30,
        "چهل" to 40,
        "چهل و پنج" to 45,
        "پنجاه" to 50,
        "شصت" to 60,
    )

    private val NUMBER_WORDS_PATTERN =
        """\d+|بیست\s+و\s+پنج|چهل\s+و\s+پنج|یک|یه|دو|سه|چهار|پنج|شش|شیش|هفت|هشت|نه|ده|یازده|دوازده|پانزده|پونزده|بیست|سی|چهل|پنجاه|شصت"""

    private val PERIOD_PATTERN =
        """صبح\s*زود|صبح|بامداد|ظهر|بعد[\s\u200c]*از[\s\u200c]*ظهر|عصر|غروب|نصف[\s\u200c]*شب|نیمه[\s\u200c]*شب|آخر[\s\u200c]*شب|شب"""

    fun parse(rawInput: String, today: LocalDate = LocalDate.now()): ParsedTaskInput {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return ParsedTaskInput(cleanTitle = "")

        val state = ParseState(working = normalizeInput(trimmed), today = today)

        extractRecurrence(state)
        extractDuration(state)
        extractTime(state)
        extractDate(state)
        extractFuzzyTimeOfDay(state)
        extractPriority(state)

        val hasExtraction = state.date != null ||
            state.time != null ||
            state.minutes != null ||
            state.priority != null ||
            state.recurrence != null
        val cleaned = if (hasExtraction) cleanLeftoverTitle(state.working) else trimmed
        return ParsedTaskInput(
            cleanTitle = if (cleaned.isNotEmpty()) cleaned else trimmed,
            scheduledDate = state.date,
            scheduledTime = state.time,
            estimatedMinutes = state.minutes,
            priority = state.priority,
            recurrence = state.recurrence,
        )
    }

    private class ParseState(
        var working: String,
        val today: LocalDate,
        var date: LocalDate? = null,
        var time: String? = null,
        var minutes: Int? = null,
        var priority: TaskPriority? = null,
        var recurrence: RecurrenceRule? = null,
    )

    private fun extractDuration(s: ParseState) {
        // 1a. "X ساعت و Y دقیقه" / "X ساعت و نیم" / "X ساعت و ربع"
        val hourPlusMinRx = Regex(
            """(?<!\S)($NUMBER_WORDS_PATTERN)\s*ساعت\s*(?:و|،)?\s*($NUMBER_WORDS_PATTERN|نیم|ربع)\s*(?:دقیقه|مین)?(?!\S)""",
        )
        hourPlusMinRx.findAll(s.working).firstOrNull { m ->
            !Regex("""(?:^|\s)هر\s+$""").containsMatchIn(s.working.substring(0, m.range.first))
        }?.let { m ->
            val h = parsePersianNumber(m.groupValues[1]) ?: 1
            val extraToken = m.groupValues[2].trim()
            val extraMin = when (extraToken) {
                "نیم" -> 30
                "ربع" -> 15
                else -> parsePersianNumber(extraToken) ?: 0
            }
            s.minutes = (h * 60 + extraMin).coerceIn(5, 360)
            s.working = s.working.replaceRange(m.range, " ")
            return
        }

        // 1b. "ربع ساعت" / "نیم ساعت" / "سه ربع ساعت"
        val quarterHourRx = Regex("""(?<!\S)(?:یک|یه)?\s*ربع\s*ساعت(?!\S)""")
        val threeQuarterRx = Regex("""(?<!\S)سه\s*ربع\s*ساعت(?!\S)""")
        val halfHourRx = Regex("""(?<!\S)نیم\s*ساعت(?!\S)""")
        when {
            threeQuarterRx.containsMatchIn(s.working) -> {
                s.minutes = 45
                s.working = threeQuarterRx.replace(s.working, " ")
                return
            }
            halfHourRx.containsMatchIn(s.working) -> {
                s.minutes = 30
                s.working = halfHourRx.replace(s.working, " ")
                return
            }
            quarterHourRx.containsMatchIn(s.working) -> {
                s.minutes = 15
                s.working = quarterHourRx.replace(s.working, " ")
                return
            }
        }

        // 1c. "X ساعت" / "2h" / "1.5h" (skip when preceded by "هر" so "هر ۶ ساعت" is parsed as recurrence)
        val hoursRx = Regex("""(?<!\S)($NUMBER_WORDS_PATTERN)\s*ساعت(?!\S)""")
        hoursRx.findAll(s.working).firstOrNull { m ->
            !Regex("""(?:^|\s)هر\s+$""").containsMatchIn(s.working.substring(0, m.range.first))
        }?.let { m ->
            val h = parsePersianNumber(m.groupValues[1]) ?: 1
            s.minutes = (h * 60).coerceIn(5, 360)
            s.working = s.working.replaceRange(m.range, " ")
            return
        }
        val shortHoursRx = Regex("""(?<!\S)(\d+(?:\.\d+)?)\s*(?:h|hr|hrs)(?!\S)""", RegexOption.IGNORE_CASE)
        shortHoursRx.find(s.working)?.let { m ->
            val h = m.groupValues[1].toDoubleOrNull()
            if (h != null && h in 0.25..6.0) {
                s.minutes = (h * 60).toInt().coerceIn(5, 360)
                s.working = s.working.replaceRange(m.range, " ")
                return
            }
        }

        // 1d. "۴۵ دقیقه" / "بیست دقیقه" / "45m" / "30min"
        val minutesRx = Regex("""(?<!\S)($NUMBER_WORDS_PATTERN)\s*(?:دقیقه|مین)(?!\S)""")
        minutesRx.find(s.working)?.let { m ->
            val mins = parsePersianNumber(m.groupValues[1])
            if (mins != null && mins in 5..360) {
                s.minutes = mins
                s.working = s.working.replaceRange(m.range, " ")
                return
            }
        }
        val shortMinutesRx = Regex("""(?<!\S)(\d{1,3})\s*(?:m|min)(?!\S)""", RegexOption.IGNORE_CASE)
        shortMinutesRx.find(s.working)?.let { m ->
            val mins = m.groupValues[1].toIntOrNull()
            if (mins != null && mins in 5..360) {
                s.minutes = mins
                s.working = s.working.replaceRange(m.range, " ")
            }
        }
    }

    private fun extractTime(s: ParseState) {
        // 2a. "یه ربع به 5 عصر" / "یک ربع به ۹ صبح" / "10 دقیقه به 8 شب"
        val toHourRx = Regex(
            """(?<!\S)(?:(?:یک|یه)\s*ربع|($NUMBER_WORDS_PATTERN)\s*(?:دقیقه|مین)?)\s*به\s*($NUMBER_WORDS_PATTERN)(?:\s*($PERIOD_PATTERN))?(?!\S)""",
        )
        toHourRx.find(s.working)?.let { m ->
            val minusMin = if (m.groupValues[1].isEmpty()) 15 else (parsePersianNumber(m.groupValues[1]) ?: 0)
            val baseHourRaw = parsePersianNumber(m.groupValues[2]) ?: -1
            val period = m.groupValues[3].replace(Regex("""[\s\u200c]+"""), "")
            if (baseHourRaw in 1..23 && minusMin in 1..59) {
                var adjustedHour = adjustHourForPeriod(baseHourRaw, period)
                adjustedHour = if (adjustedHour == 0) 23 else adjustedHour - 1
                val minute = 60 - minusMin
                s.time = "%02d:%02d".format(adjustedHour, minute)
                s.working = s.working.replaceRange(m.range, " ")
                return
            }
        }

        // 2b. "ساعت ..." (digits OR word numbers, with optional :MM / و نیم / و ربع / و XX دقیقه + optional period)
        val explicitHourRx = Regex(
            """(?<!\S)(?:ساعت|س)\s*($NUMBER_WORDS_PATTERN)(?::(\d{2})|\s*و\s*(نیم|ربع|$NUMBER_WORDS_PATTERN)(?:\s*(?:دقیقه|مین))?)?(?:\s*($PERIOD_PATTERN))?(?!\S)""",
        )
        // 2c. Without "ساعت" but WITH explicit period ("3 بعد از ظهر", "هفت و نیم صبح", "10:30 شب", "نه شب")
        val periodHourRx = Regex(
            """(?<!\S)($NUMBER_WORDS_PATTERN)(?::(\d{2})|\s*و\s*(نیم|ربع|$NUMBER_WORDS_PATTERN)(?:\s*(?:دقیقه|مین))?)?\s*($PERIOD_PATTERN)(?!\S)""",
        )
        // 2d. Standalone 24h / colon time ("14:30", "08:15")
        val colon24hRx = Regex("""(?<!\S)([01]?\d|2[0-3]):([0-5]\d)(?!\S)""")

        val matched = explicitHourRx.find(s.working) ?: periodHourRx.find(s.working)
        if (matched != null) {
            val rawHour = parsePersianNumber(matched.groupValues[1]) ?: -1
            val colonMin = matched.groupValues[2]
            val afterVa = matched.groupValues[3].trim()
            val minute = when {
                colonMin.isNotEmpty() -> colonMin.toIntOrNull() ?: 0
                afterVa == "نیم" -> 30
                afterVa == "ربع" -> 15
                afterVa.isNotEmpty() -> parsePersianNumber(afterVa) ?: 0
                else -> 0
            }
            val period = matched.groupValues[4].replace(Regex("""[\s\u200c]+"""), "")
            if (rawHour in 0..23 && minute in 0..59) {
                val hour = adjustHourForPeriod(rawHour, period)
                s.time = "%02d:%02d".format(hour, minute)
                s.working = s.working.replaceRange(matched.range, " ")
                return
            }
        }

        colon24hRx.find(s.working)?.let { m ->
            val hour = m.groupValues[1].toIntOrNull() ?: -1
            val minute = m.groupValues[2].toIntOrNull() ?: -1
            if (hour in 0..23 && minute in 0..59) {
                s.time = "%02d:%02d".format(hour, minute)
                s.working = s.working.replaceRange(m.range, " ")
            }
        }
    }

    private fun extractRecurrence(s: ParseState) {
        // 3a. "اول هر ماه" / "آخر هر ماه" / "۲۳ ام هر ماه"
        val firstOfMonthRx = Regex("""(?<!\S)اول\s*هر\s*ماه(?!\S)""")
        val endOfMonthRx = Regex("""(?<!\S)(?:آخر|اواخر)\s*هر\s*ماه(?!\S)""")
        val monthlyDayRx = Regex("""(?<!\S)($NUMBER_WORDS_PATTERN)\s*(?:ام|م|مین)?\s*هر\s*ماه(?!\S)""")
        val monthlyRx = Regex("""(?<!\S)(?:هر\s*ماه|ماهانه|ماهیانه)(?!\S)""")

        when {
            firstOfMonthRx.containsMatchIn(s.working) -> {
                s.recurrence = RecurrenceRule(type = RecurrenceType.MONTHLY, dayOfMonth = 1)
                if (s.date == null) s.date = nextJalaliDayOfMonth(s.today, 1)
                s.working = firstOfMonthRx.replace(s.working, " ")
                return
            }
            endOfMonthRx.containsMatchIn(s.working) -> {
                s.recurrence = RecurrenceRule(type = RecurrenceType.MONTHLY, dayOfMonth = 31)
                if (s.date == null) s.date = nextJalaliDayOfMonth(s.today, 31)
                s.working = endOfMonthRx.replace(s.working, " ")
                return
            }
            monthlyDayRx.containsMatchIn(s.working) -> {
                val m = monthlyDayRx.find(s.working)!!
                val dom = parsePersianNumber(m.groupValues[1])
                if (dom != null && dom in 1..31) {
                    s.recurrence = RecurrenceRule(type = RecurrenceType.MONTHLY, dayOfMonth = dom)
                    if (s.date == null) s.date = nextJalaliDayOfMonth(s.today, dom)
                    s.working = s.working.replaceRange(m.range, " ")
                    return
                }
            }
            monthlyRx.containsMatchIn(s.working) -> {
                val dom = JalaliCalendar.fromLocalDate(s.today).day
                s.recurrence = RecurrenceRule(type = RecurrenceType.MONTHLY, dayOfMonth = dom)
                if (s.date == null) s.date = s.today
                s.working = monthlyRx.replace(s.working, " ")
                return
            }
        }

        // 3b. Interval patterns: "هر ۶ ساعت", "یک روز در میان", "هر ۲ هفته", "هر ۳ روز"
        val everyNHoursRx = Regex("""(?<!\S)هر\s*($NUMBER_WORDS_PATTERN)\s*ساعت(?:\s*(?:یک|یه)\s*بار)?(?!\S)""")
        val everyOtherDayRx = Regex("""(?<!\S)(?:یک|یه)\s*روز\s*در\s*(?:میان|میون)(?!\S)""")
        val everyNWeeksRx = Regex("""(?<!\S)(?:هر\s*($NUMBER_WORDS_PATTERN)\s*هفته(?:\s*(?:یک|یه)\s*بار)?|($NUMBER_WORDS_PATTERN)\s*هفته\s*(?:یک|یه)\s*بار)(?!\S)""")
        val everyNDaysRx = Regex("""(?<!\S)هر\s*($NUMBER_WORDS_PATTERN)\s*روز(?:\s*(?:یک|یه)\s*بار)?(?!\S)""")

        when {
            everyNHoursRx.containsMatchIn(s.working) -> {
                val m = everyNHoursRx.find(s.working)!!
                val h = (parsePersianNumber(m.groupValues[1]) ?: 4).coerceIn(1, 24)
                s.recurrence = RecurrenceRule(type = RecurrenceType.DAILY, intervalHours = h)
                if (s.date == null) s.date = s.today
                s.working = s.working.replaceRange(m.range, " ")
                return
            }
            everyOtherDayRx.containsMatchIn(s.working) -> {
                s.recurrence = RecurrenceRule(type = RecurrenceType.INTERVAL_DAYS, intervalDays = 2)
                if (s.date == null) s.date = s.today
                s.working = everyOtherDayRx.replace(s.working, " ")
                return
            }
            everyNWeeksRx.containsMatchIn(s.working) -> {
                val m = everyNWeeksRx.find(s.working)!!
                val numToken = m.groupValues[1].ifEmpty { m.groupValues[2] }
                val weeks = (parsePersianNumber(numToken) ?: 2).coerceIn(1, 12)
                s.recurrence = if (weeks == 1) {
                    RecurrenceRule(type = RecurrenceType.WEEKLY)
                } else {
                    RecurrenceRule(type = RecurrenceType.INTERVAL_DAYS, intervalDays = weeks * 7)
                }
                if (s.date == null) s.date = s.today
                s.working = s.working.replaceRange(m.range, " ")
                return
            }
            everyNDaysRx.containsMatchIn(s.working) -> {
                val m = everyNDaysRx.find(s.working)!!
                val n = (parsePersianNumber(m.groupValues[1]) ?: 2).coerceIn(2, 60)
                s.recurrence = RecurrenceRule(type = RecurrenceType.INTERVAL_DAYS, intervalDays = n)
                if (s.date == null) s.date = s.today
                s.working = s.working.replaceRange(m.range, " ")
                return
            }
        }

        // 3c. Plural / "هر" weekdays & multi-weekday lists ("هر جمعه", "شنبه‌ها", "شنبه و سه‌شنبه", "هر دوشنبه و پنجشنبه")
        val allWeekdayPatterns = WEEKDAY_SPECS.joinToString("|") { "(?:${it.second})" }
        val pluralOrEveryWeekdayRx = Regex("""(?<!\S)(?:هر\s*(?:$allWeekdayPatterns)|(?:$allWeekdayPatterns)[\s\u200c]*ها)(?!\S)""")
        val hasRecurringWeekdayCue = pluralOrEveryWeekdayRx.containsMatchIn(s.working)
        val multiWeekdayRx = Regex(
            """(?<!\S)(?:هر\s*)?(?:$allWeekdayPatterns)(?:[\s\u200c]*ها)?(?:\s*(?:و|،)\s*(?:هر\s*)?(?:$allWeekdayPatterns)(?:[\s\u200c]*ها)?)+(?!\S)""",
        )

        val multiMatch = multiWeekdayRx.find(s.working)
        if (multiMatch != null) {
            val pickedDays = extractWeekdaysFromChunk(multiMatch.value)
            if (pickedDays.isNotEmpty()) {
                s.recurrence = RecurrenceRule(type = RecurrenceType.SPECIFIC_DAYS, daysOfWeek = pickedDays)
                if (s.date == null) s.date = nextMatchingWeekday(s.today, pickedDays)
                s.working = s.working.replaceRange(multiMatch.range, " ")
                return
            }
        }
        if (hasRecurringWeekdayCue) {
            val m = pluralOrEveryWeekdayRx.find(s.working)!!
            val pickedDays = extractWeekdaysFromChunk(m.value)
            if (pickedDays.isNotEmpty()) {
                s.recurrence = RecurrenceRule(type = RecurrenceType.SPECIFIC_DAYS, daysOfWeek = pickedDays)
                if (s.date == null) s.date = nextMatchingWeekday(s.today, pickedDays)
                s.working = s.working.replaceRange(m.range, " ")
                return
            }
        }

        // 3d. Even/odd/weekdays/weekends/daily/weekly
        val evenDaysRx = Regex("""(?<!\S)(?:روزهای|روزای)\s*زوج(?!\S)""")
        val oddDaysRx = Regex("""(?<!\S)(?:روزهای|روزای)\s*فرد(?!\S)""")
        val weekendsRx = Regex("""(?<!\S)آخر\s*هفته[\s\u200c]*ها(?!\S)""")
        val weekdaysRx = Regex("""(?<!\S)روزهای\s*(?:هفته|کاری)(?!\S)|(?<!\S)شنبه\s*تا\s*چهار[\s\u200c]*شنبه(?!\S)""")
        val dailyRx = Regex("""(?<!\S)هر\s*روز(?!\S)|(?<!\S)روزانه(?!\S)""")
        val weeklyRx = Regex("""(?<!\S)(?:هر\s*هفته|هفتگی)(?!\S)""")

        when {
            evenDaysRx.containsMatchIn(s.working) -> {
                val days = setOf(DayOfWeek.SATURDAY.value, DayOfWeek.MONDAY.value, DayOfWeek.WEDNESDAY.value)
                s.recurrence = RecurrenceRule(type = RecurrenceType.SPECIFIC_DAYS, daysOfWeek = days)
                if (s.date == null) s.date = s.today
                s.working = evenDaysRx.replace(s.working, " ")
            }
            oddDaysRx.containsMatchIn(s.working) -> {
                val days = setOf(DayOfWeek.SUNDAY.value, DayOfWeek.TUESDAY.value, DayOfWeek.THURSDAY.value)
                s.recurrence = RecurrenceRule(type = RecurrenceType.SPECIFIC_DAYS, daysOfWeek = days)
                if (s.date == null) s.date = s.today
                s.working = oddDaysRx.replace(s.working, " ")
            }
            weekendsRx.containsMatchIn(s.working) -> {
                val days = setOf(DayOfWeek.THURSDAY.value, DayOfWeek.FRIDAY.value)
                s.recurrence = RecurrenceRule(type = RecurrenceType.SPECIFIC_DAYS, daysOfWeek = days)
                if (s.date == null) s.date = nextMatchingWeekday(s.today, days)
                s.working = weekendsRx.replace(s.working, " ")
            }
            weekdaysRx.containsMatchIn(s.working) -> {
                s.recurrence = RecurrenceRule(type = RecurrenceType.WEEKDAYS)
                if (s.date == null) s.date = s.today
                s.working = weekdaysRx.replace(s.working, " ")
            }
            dailyRx.containsMatchIn(s.working) -> {
                s.recurrence = RecurrenceRule(type = RecurrenceType.DAILY)
                if (s.date == null) s.date = s.today
                s.working = dailyRx.replace(s.working, " ")
            }
            weeklyRx.containsMatchIn(s.working) -> {
                s.recurrence = RecurrenceRule(type = RecurrenceType.WEEKLY)
                if (s.date == null) s.date = s.today
                s.working = weeklyRx.replace(s.working, " ")
            }
        }
    }

    private fun extractDate(s: ParseState) {
        // 4a. Numeric Jalali dates: "1405/10/06" or "10/6" or "1405-10-06"
        val fullNumericJalaliRx = Regex("""(?<!\S)(14\d{2}|13\d{2})[/\-](\d{1,2})[/\-](\d{1,2})(?!\S)""")
        fullNumericJalaliRx.find(s.working)?.let { m ->
            val jy = m.groupValues[1].toIntOrNull()
            val jm = m.groupValues[2].toIntOrNull()
            val jd = m.groupValues[3].toIntOrNull()
            if (jy != null && jm in 1..12 && jd != null && jd in 1..JalaliCalendar.monthLength(jy, jm!!)) {
                s.date = JalaliCalendar.toLocalDate(jy, jm, jd)
                s.working = s.working.replaceRange(m.range, " ")
                return
            }
        }
        val shortNumericJalaliRx = Regex("""(?<!\S)(\d{1,2})/(\d{1,2})(?!\S)""")
        shortNumericJalaliRx.find(s.working)?.let { m ->
            val jm = m.groupValues[1].toIntOrNull()
            val jd = m.groupValues[2].toIntOrNull()
            if (jm in 1..12 && jd in 1..31) {
                s.date = nextJalaliDate(s.today, jm!!, jd!!)
                s.working = s.working.replaceRange(m.range, " ")
                return
            }
        }

        // 4b. Named Jalali dates: "۲۳ آذر", "۱۵ بهمن ۱۴۰۵", "اول دی", "آخر اسفند"
        val monthPattern = JALALI_MONTH_SPECS.joinToString("|") { it.second }
        val namedJalaliRx = Regex(
            """(?<!\S)(آخر|$NUMBER_WORDS_PATTERN)\s*(?:ام|م|مین)?\s*($monthPattern)(?:[\s\u200c]*ماه)?(?:\s*(14\d{2}|13\d{2}))?(?!\S)""",
        )
        namedJalaliRx.find(s.working)?.let { m ->
            val dayToken = m.groupValues[1].trim()
            val monthToken = m.groupValues[2].trim()
            val explicitYear = m.groupValues[3].toIntOrNull()
            val jm = JALALI_MONTH_SPECS.firstOrNull { Regex(it.second).matches(monthToken) }?.first
            if (jm != null) {
                val baseYear = explicitYear ?: JalaliCalendar.fromLocalDate(s.today).year
                val jd = if (dayToken == "آخر") {
                    JalaliCalendar.monthLength(baseYear, jm)
                } else {
                    parsePersianNumber(dayToken)
                }
                if (jd != null && jd in 1..31) {
                    s.date = if (explicitYear != null) {
                        val clamped = jd.coerceAtMost(JalaliCalendar.monthLength(explicitYear, jm))
                        JalaliCalendar.toLocalDate(explicitYear, jm, clamped)
                    } else {
                        nextJalaliDate(s.today, jm, jd)
                    }
                    s.working = s.working.replaceRange(m.range, " ")
                    return
                }
            }
        }

        // 4c. Relative offsets: "۳ روز دیگه", "۲ هفته بعد", "۱ ماه دیگه"
        val daysAheadRx = Regex("""(?<!\S)($NUMBER_WORDS_PATTERN)\s*روز\s*(?:دیگه|دیگر|بعد|آینده)(?!\S)""")
        val weeksAheadRx = Regex("""(?<!\S)($NUMBER_WORDS_PATTERN)\s*هفته\s*(?:دیگه|دیگر|بعد|آینده)(?!\S)""")
        val monthsAheadRx = Regex("""(?<!\S)($NUMBER_WORDS_PATTERN)\s*ماه\s*(?:دیگه|دیگر|بعد|آینده)(?!\S)""")

        when {
            daysAheadRx.containsMatchIn(s.working) -> {
                val m = daysAheadRx.find(s.working)!!
                val d = (parsePersianNumber(m.groupValues[1]) ?: 1).coerceIn(1, 365)
                s.date = s.today.plusDays(d.toLong())
                s.working = s.working.replaceRange(m.range, " ")
                return
            }
            weeksAheadRx.containsMatchIn(s.working) -> {
                val m = weeksAheadRx.find(s.working)!!
                val w = (parsePersianNumber(m.groupValues[1]) ?: 1).coerceIn(1, 52)
                s.date = s.today.plusWeeks(w.toLong())
                s.working = s.working.replaceRange(m.range, " ")
                return
            }
            monthsAheadRx.containsMatchIn(s.working) -> {
                val m = monthsAheadRx.find(s.working)!!
                val mo = (parsePersianNumber(m.groupValues[1]) ?: 1).coerceIn(1, 12)
                s.date = s.today.plusMonths(mo.toLong())
                s.working = s.working.replaceRange(m.range, " ")
                return
            }
        }

        // 4d. Simple relative dates: "پس‌فردا", "فردا", "امشب", "امروز", "آخر هفته", "آخر ماه", "هفته بعد", "ماه بعد"
        val afterTomorrowRx = Regex("""(?<!\S)پس[\s\u200c]*فردا(?!\S)""")
        val tomorrowRx = Regex("""(?<!\S)فردا(?!\S)""")
        val tonightRx = Regex("""(?<!\S)امشب(?!\S)""")
        val todayRx = Regex("""(?<!\S)امروز(?!\S)""")
        val thisWeekendRx = Regex("""(?<!\S)آخر\s*هفته(?!\S)""")
        val endOfThisMonthRx = Regex("""(?<!\S)آخر\s*ماه(?!\S)""")
        val nextWeekRx = Regex("""(?<!\S)هفته[\s\u200c]*(?:آینده|بعد)(?!\S)""")
        val nextMonthRx = Regex("""(?<!\S)ماه[\s\u200c]*(?:آینده|بعد)(?!\S)""")

        when {
            afterTomorrowRx.containsMatchIn(s.working) -> {
                s.date = s.today.plusDays(2)
                s.working = afterTomorrowRx.replace(s.working, " ")
            }
            tomorrowRx.containsMatchIn(s.working) -> {
                s.date = s.today.plusDays(1)
                s.working = tomorrowRx.replace(s.working, " ")
            }
            tonightRx.containsMatchIn(s.working) -> {
                s.date = s.today
                if (s.time == null) s.time = "21:00"
                s.working = tonightRx.replace(s.working, " ")
            }
            todayRx.containsMatchIn(s.working) -> {
                s.date = s.today
                s.working = todayRx.replace(s.working, " ")
            }
            thisWeekendRx.containsMatchIn(s.working) -> {
                s.date = nextMatchingWeekday(s.today, setOf(DayOfWeek.THURSDAY.value))
                s.working = thisWeekendRx.replace(s.working, " ")
            }
            endOfThisMonthRx.containsMatchIn(s.working) -> {
                val j = JalaliCalendar.fromLocalDate(s.today)
                s.date = JalaliCalendar.toLocalDate(j.year, j.month, JalaliCalendar.monthLength(j.year, j.month))
                s.working = endOfThisMonthRx.replace(s.working, " ")
            }
            nextWeekRx.containsMatchIn(s.working) -> {
                s.date = s.today.plusDays(7)
                s.working = nextWeekRx.replace(s.working, " ")
            }
            nextMonthRx.containsMatchIn(s.working) -> {
                val j = JalaliCalendar.fromLocalDate(s.today)
                val ny = if (j.month == 12) j.year + 1 else j.year
                val nm = if (j.month == 12) 1 else j.month + 1
                s.date = JalaliCalendar.toLocalDate(ny, nm, 1)
                s.working = nextMonthRx.replace(s.working, " ")
            }
            else -> {
                // 4e. Single weekday with optional qualifier ("جمعه آینده", "شنبه بعدی", "این دوشنبه", "جمعه")
                for ((dow, pattern) in WEEKDAY_SPECS) {
                    val rx = Regex("""(?<!\S)(?:(همین|این)\s+)?($pattern)(?:\s+(آینده|بعدی|بعد|هفته\s*بعد))?(?!\S)""")
                    val m = rx.find(s.working)
                    if (m != null) {
                        var cursor = s.today
                        while (cursor.dayOfWeek != dow) {
                            cursor = cursor.plusDays(1)
                        }
                        val nextQual = m.groupValues[3]
                        if (nextQual.isNotEmpty() && cursor == s.today) {
                            cursor = cursor.plusDays(7)
                        } else if (nextQual.contains("هفته")) {
                            cursor = cursor.plusDays(7)
                        }
                        s.date = cursor
                        s.working = s.working.replaceRange(m.range, " ")
                        break
                    }
                }
            }
        }
    }

    private fun extractFuzzyTimeOfDay(s: ParseState) {
        val timeOfDayRules = listOf(
            Regex("""(?<!\S)(?:صبح\s*زود|اول\s*صبح|کله\s*سحر)(?!\S)""") to "06:30",
            Regex("""(?<!\S)بامداد(?!\S)""") to "05:30",
            Regex("""(?<!\S)صبح(?!\S)""") to "08:00",
            Regex("""(?<!\S)سر\s*ظهر(?!\S)""") to "12:00",
            Regex("""(?<!\S)ظهر(?!\S)""") to "12:30",
            Regex("""(?<!\S)(?:بعد[\s\u200c]*از[\s\u200c]*ظهر|عصر)(?!\S)""") to "17:00",
            Regex("""(?<!\S)غروب(?!\S)""") to "18:30",
            Regex("""(?<!\S)(?:نصف[\s\u200c]*شب|نیمه[\s\u200c]*شب)(?!\S)""") to "00:00",
            Regex("""(?<!\S)آخر[\s\u200c]*شب(?!\S)""") to "22:30",
            Regex("""(?<!\S)شب(?!\S)""") to "21:00",
        )
        for ((rx, guessedTime) in timeOfDayRules) {
            if (rx.containsMatchIn(s.working)) {
                if (s.time == null) s.time = guessedTime
                s.working = rx.replace(s.working, " ")
            }
        }
    }

    private fun extractPriority(s: ParseState) {
        val p1Rx = Regex("""(?<!\S)(?:فوری|خیلی\s*مهم|حیاتی|الزامی|حتما|حتماً|واجب|p1|!1|!!)(?!\S)""", RegexOption.IGNORE_CASE)
        val p2Rx = Regex("""(?<!\S)(?:ضروری|مهم|اولویت\s*بالا|p2|!2)(?!\S)""", RegexOption.IGNORE_CASE)
        val p3Rx = Regex("""(?<!\S)(?:متوسط|p3|!3)(?!\S)""", RegexOption.IGNORE_CASE)
        val p4Rx = Regex("""(?<!\S)(?:اختیاری|اگه\s*شد|اگر\s*شد|فرعی|بونوس|کم[\s\u200c]*اهمیت|p4|!4)(?!\S)""", RegexOption.IGNORE_CASE)
        when {
            p1Rx.containsMatchIn(s.working) -> {
                s.priority = TaskPriority.P1
                s.working = p1Rx.replace(s.working, " ")
            }
            p2Rx.containsMatchIn(s.working) -> {
                s.priority = TaskPriority.P2
                s.working = p2Rx.replace(s.working, " ")
            }
            p3Rx.containsMatchIn(s.working) -> {
                s.priority = TaskPriority.P3
                s.working = p3Rx.replace(s.working, " ")
            }
            p4Rx.containsMatchIn(s.working) -> {
                s.priority = TaskPriority.P4
                s.working = p4Rx.replace(s.working, " ")
            }
        }
    }

    private fun extractWeekdaysFromChunk(chunk: String): Set<Int> {
        // Match longer prefixed names first and erase matched spans so bare "شنبه"
        // never matches as a substring inside "یکشنبه" .. "پنجشنبه".
        val out = linkedSetOf<Int>()
        var remaining = chunk
        val orderedSpecs = WEEKDAY_SPECS.sortedByDescending { it.second.length }
        for ((dow, pattern) in orderedSpecs) {
            val rx = Regex("""(?<![\p{L}\u200c])(?:$pattern)(?![\p{L}])""")
            if (rx.containsMatchIn(remaining)) {
                out.add(dow.value)
                remaining = rx.replace(remaining, " ")
            }
        }
        return out
    }

    private fun nextMatchingWeekday(from: LocalDate, targetDays: Set<Int>): LocalDate {
        var cursor = from
        for (i in 0..7) {
            if (cursor.dayOfWeek.value in targetDays) return cursor
            cursor = cursor.plusDays(1)
        }
        return from
    }

    private fun nextJalaliDayOfMonth(from: LocalDate, dayOfMonth: Int): LocalDate {
        var cursor = from
        for (i in 0..35) {
            val j = JalaliCalendar.fromLocalDate(cursor)
            val target = dayOfMonth.coerceAtMost(JalaliCalendar.monthLength(j.year, j.month))
            if (j.day == target) return cursor
            cursor = cursor.plusDays(1)
        }
        return from
    }

    private fun nextJalaliDate(from: LocalDate, month: Int, day: Int): LocalDate {
        val jNow = JalaliCalendar.fromLocalDate(from)
        val clampedCurrent = day.coerceAtMost(JalaliCalendar.monthLength(jNow.year, month))
        val candidate = JalaliCalendar.toLocalDate(jNow.year, month, clampedCurrent)
        if (!candidate.isBefore(from)) return candidate
        val nextYear = jNow.year + 1
        val clampedNext = day.coerceAtMost(JalaliCalendar.monthLength(nextYear, month))
        return JalaliCalendar.toLocalDate(nextYear, month, clampedNext)
    }

    private fun adjustHourForPeriod(hour: Int, period: String): Int = when {
        period.isEmpty() -> hour
        period.contains("صبح") || period.contains("بامداد") -> if (hour == 12) 0 else hour
        period.contains("ظهر") && !period.contains("بعد") -> if (hour in 1..11 && hour < 7) hour + 12 else hour
        period.contains("عصر") || period.contains("بعدازظهر") || period.contains("غروب") -> {
            if (hour in 1..11) hour + 12 else hour
        }
        period.contains("نصفشب") || period.contains("نیمهشب") -> if (hour == 12) 0 else hour
        period.contains("شب") -> if (hour in 1..11) hour + 12 else hour
        else -> hour
    }

    private fun parsePersianNumber(token: String): Int? {
        val normalized = token.trim().replace(Regex("""\s+"""), " ")
        return normalized.toIntOrNull() ?: WORD_NUMBERS[normalized]
    }

    private fun normalizeInput(input: String): String = buildString(input.length) {
        for (ch in input) {
            append(
                when (ch) {
                    'ي', 'ئ' -> if (ch == 'ي') 'ی' else ch
                    'ك' -> 'ک'
                    else -> PERSIAN_TO_ASCII[ch] ?: ch
                },
            )
        }
    }

    private fun cleanLeftoverTitle(raw: String): String {
        var s = raw.replace(Regex("""\s{2,}"""), " ").trim(' ', '،', '-', '·', ':', '؛')
        // Strip dangling Persian prepositions/conjunctions only at boundaries
        val boundaryGlue = Regex("""^(?:در|برای|تا|از|به|روی|و)\s+|\s+(?:در|برای|تا|از|به|روی|و)$""")
        repeat(2) {
            s = boundaryGlue.replace(s, "").trim(' ', '،', '-', '·', ':', '؛')
        }
        return s
    }
}
