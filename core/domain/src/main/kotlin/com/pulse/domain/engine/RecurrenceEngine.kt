package com.pulse.domain.engine

import com.pulse.domain.date.JalaliCalendar
import com.pulse.domain.model.ItemCompletion
import com.pulse.domain.model.RecurrenceType
import com.pulse.domain.model.StudyItem
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit

object RecurrenceEngine {
    private val STUDY_WEEKDAYS = setOf(
        DayOfWeek.SATURDAY,
        DayOfWeek.SUNDAY,
        DayOfWeek.MONDAY,
        DayOfWeek.TUESDAY,
        DayOfWeek.WEDNESDAY,
    )

    fun occursOn(item: StudyItem, date: LocalDate): Boolean {
        if (item.deletedAt != null || item.isArchived) return false
        val rule = item.recurrence
        if (rule == null || rule.type == RecurrenceType.NONE) {
            return item.scheduledDate == date.toString()
        }
        val anchorDate = item.scheduledDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return false
        if (date.isBefore(anchorDate)) return false
        if (rule.endDate != null) {
            val end = runCatching { LocalDate.parse(rule.endDate) }.getOrNull()
            if (end != null && date.isAfter(end)) return false
        }
        if (date.toString() in rule.skippedDates) return false
        return when (rule.type) {
            RecurrenceType.NONE -> item.scheduledDate == date.toString()
            RecurrenceType.DAILY -> true
            RecurrenceType.WEEKDAYS -> date.dayOfWeek in STUDY_WEEKDAYS
            RecurrenceType.SPECIFIC_DAYS -> date.dayOfWeek.value in rule.daysOfWeek
            RecurrenceType.WEEKLY -> date.dayOfWeek == anchorDate.dayOfWeek
            RecurrenceType.MONTHLY -> {
                val targetDom = (rule.dayOfMonth ?: JalaliCalendar.fromLocalDate(anchorDate).day).coerceIn(1, 31)
                val jDate = JalaliCalendar.fromLocalDate(date)
                val monthLen = JalaliCalendar.monthLength(jDate.year, jDate.month)
                jDate.day == targetDom.coerceAtMost(monthLen)
            }
            RecurrenceType.INTERVAL_DAYS -> {
                val interval = rule.intervalDays.coerceAtLeast(1).toLong()
                ChronoUnit.DAYS.between(anchorDate, date) % interval == 0L
            }
        }
    }

    fun occurrenceKey(item: StudyItem, date: LocalDate): String =
        if (item.isRecurring) date.toString() else ItemCompletion.ONCE

    /** Returns a copy of [item] with [date] skipped without altering the series anchor. */
    fun skipOccurrence(item: StudyItem, date: LocalDate): StudyItem {
        val rule = item.recurrence ?: return item
        if (rule.type == RecurrenceType.NONE) return item
        return item.copy(
            recurrence = rule.copy(skippedDates = rule.skippedDates + date.toString()),
        )
    }

    /** Reverses [skipOccurrence] for [date]. */
    fun unskipOccurrence(item: StudyItem, date: LocalDate): StudyItem {
        val rule = item.recurrence ?: return item
        if (date.toString() !in rule.skippedDates) return item
        return item.copy(
            recurrence = rule.copy(skippedDates = rule.skippedDates - date.toString()),
        )
    }
}
