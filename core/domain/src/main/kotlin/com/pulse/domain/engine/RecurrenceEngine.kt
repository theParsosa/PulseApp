package com.pulse.domain.engine

import com.pulse.domain.date.JalaliCalendar
import com.pulse.domain.model.ItemCompletion
import com.pulse.domain.model.RecurrenceType
import com.pulse.domain.model.StudyItem
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit

enum class RecurrenceEditScope {
    THIS_ONLY,
    THIS_AND_FUTURE,
    ALL,
}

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

    /** Applies a 3-scope delete to a recurring [item] at [occurrenceDate]. */
    fun applyScopedDelete(
        item: StudyItem,
        occurrenceDate: LocalDate,
        scope: RecurrenceEditScope,
        nowMs: Long,
    ): StudyItem {
        val rule = item.recurrence
        if (rule == null || rule.type == RecurrenceType.NONE || scope == RecurrenceEditScope.ALL) {
            return item.copy(deletedAt = nowMs, updatedAt = nowMs)
        }
        return when (scope) {
            RecurrenceEditScope.THIS_ONLY -> skipOccurrence(item, occurrenceDate).copy(updatedAt = nowMs)
            RecurrenceEditScope.THIS_AND_FUTURE -> {
                val anchor = item.scheduledDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                if (anchor == null || !occurrenceDate.isAfter(anchor)) {
                    item.copy(deletedAt = nowMs, updatedAt = nowMs)
                } else {
                    item.copy(
                        recurrence = rule.copy(endDate = occurrenceDate.minusDays(1).toString()),
                        updatedAt = nowMs,
                    )
                }
            }
            RecurrenceEditScope.ALL -> item.copy(deletedAt = nowMs, updatedAt = nowMs)
        }
    }

    /** Applies a 3-scope edit to a recurring [original] item at [occurrenceDate]. */
    fun applyScopedEdit(
        original: StudyItem,
        edited: StudyItem,
        occurrenceDate: LocalDate,
        scope: RecurrenceEditScope,
        newItemId: String,
        nowMs: Long,
    ): List<StudyItem> {
        val rule = original.recurrence
        if (rule == null || rule.type == RecurrenceType.NONE || scope == RecurrenceEditScope.ALL) {
            return listOf(edited.copy(updatedAt = nowMs))
        }
        return when (scope) {
            RecurrenceEditScope.THIS_ONLY -> listOf(
                skipOccurrence(original, occurrenceDate).copy(updatedAt = nowMs),
                edited.copy(
                    id = newItemId,
                    recurrence = null,
                    scheduledDate = occurrenceDate.toString(),
                    createdAt = nowMs,
                    updatedAt = nowMs,
                ),
            )
            RecurrenceEditScope.THIS_AND_FUTURE -> {
                val anchor = original.scheduledDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                if (anchor == null || !occurrenceDate.isAfter(anchor)) {
                    listOf(edited.copy(updatedAt = nowMs))
                } else {
                    listOf(
                        original.copy(
                            recurrence = rule.copy(endDate = occurrenceDate.minusDays(1).toString()),
                            updatedAt = nowMs,
                        ),
                        edited.copy(
                            id = newItemId,
                            scheduledDate = occurrenceDate.toString(),
                            createdAt = nowMs,
                            updatedAt = nowMs,
                        ),
                    )
                }
            }
            RecurrenceEditScope.ALL -> listOf(edited.copy(updatedAt = nowMs))
        }
    }
}
