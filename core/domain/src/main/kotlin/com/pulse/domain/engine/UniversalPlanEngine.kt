package com.pulse.domain.engine

import com.pulse.domain.model.DayOverride
import com.pulse.domain.model.ItemCompletion
import com.pulse.domain.model.StudyItem
import com.pulse.domain.model.StudyPlan
import com.pulse.domain.model.StudySession
import com.pulse.domain.model.Subject
import com.pulse.domain.model.TaskPriority
import java.time.LocalDate

enum class PlanTimeframe {
    TODAY,
    WEEK,
    MONTH,
    ALL_AND_INBOX,
}

data class ResolvedStudyOccurrence(
    val item: StudyItem,
    val subject: Subject?,
    val occurrenceDate: String,
    val occurrenceKey: String,
    val done: Boolean,
    val actualMinutes: Int,
)

data class UniversalDayView(
    val date: LocalDate,
    val scheduledItems: List<ResolvedStudyOccurrence>,
    val overdueItems: List<ResolvedStudyOccurrence>,
    val inboxCount: Int,
    val plannedMinutes: Int,
    val completedMinutes: Int,
    val essentialTotalMinutes: Int,
    val essentialCompletedMinutes: Int,
    val dailyCapMinutes: Int,
) {
    val isEssentialComplete: Boolean
        get() = essentialTotalMinutes > 0 && essentialCompletedMinutes >= essentialTotalMinutes

    val progressFraction: Float
        get() = if (plannedMinutes <= 0) 0f else (completedMinutes.toFloat() / plannedMinutes).coerceIn(0f, 1f)
}

data class UniversalSubjectStat(
    val subject: Subject,
    val totalTasks: Int,
    val completedTasks: Int,
    val totalMinutes: Int,
    val completedMinutes: Int,
    val focusMinutes: Int,
) {
    val progressFraction: Float
        get() = if (totalMinutes <= 0) 0f else (completedMinutes.toFloat() / totalMinutes).coerceIn(0f, 1f)
}

object UniversalPlanEngine {
    fun computeDaySnapshot(
        date: LocalDate,
        items: List<StudyItem>,
        completions: Map<Pair<String, String>, ItemCompletion>,
        subjects: Map<String, Subject>,
        dayOverride: DayOverride? = null,
        defaultDailyCapMinutes: Int = 240,
    ): UniversalDayView {
        val dateIso = date.toString()
        val activeItems = items.filter { it.deletedAt == null && !it.isArchived }

        val scheduled = activeItems
            .filter { RecurrenceEngine.occursOn(it, date) }
            .map { item ->
                val key = RecurrenceEngine.occurrenceKey(item, date)
                val comp = completions[item.id to key]?.takeIf { it.deletedAt == null }
                ResolvedStudyOccurrence(
                    item = item,
                    subject = item.subjectId?.let { subjects[it] },
                    occurrenceDate = dateIso,
                    occurrenceKey = key,
                    done = comp?.done == true,
                    actualMinutes = comp?.actualMinutes ?: 0,
                )
            }
            .sortedWith(
                compareBy<ResolvedStudyOccurrence> { it.done }
                    .thenBy { it.item.priority.ordinal }
                    .thenBy { it.item.sortOrder }
                    .thenBy { it.item.createdAt }
            )

        // Recurring items never pile up into overdue backlog.
        val overdue = activeItems
            .filter { item ->
                !item.isRecurring &&
                    item.scheduledDate != null &&
                    item.scheduledDate < dateIso &&
                    completions[item.id to ItemCompletion.ONCE]?.takeIf { it.deletedAt == null }?.done != true
            }
            .map { item ->
                ResolvedStudyOccurrence(
                    item = item,
                    subject = item.subjectId?.let { subjects[it] },
                    occurrenceDate = item.scheduledDate!!,
                    occurrenceKey = ItemCompletion.ONCE,
                    done = false,
                    actualMinutes = completions[item.id to ItemCompletion.ONCE]?.actualMinutes ?: 0,
                )
            }
            .sortedWith(compareBy<ResolvedStudyOccurrence> { it.item.scheduledDate }.thenBy { it.item.priority.ordinal })

        val inboxCount = activeItems.count { item ->
            !item.isRecurring &&
                item.scheduledDate == null &&
                completions[item.id to ItemCompletion.ONCE]?.takeIf { it.deletedAt == null }?.done != true
        }

        val plannedMin = scheduled.sumOf { it.item.estimatedMinutes }
        val completedMin = scheduled.filter { it.done }.sumOf { it.item.estimatedMinutes }
        val essentialItems = scheduled.filter { it.item.priority == TaskPriority.ESSENTIAL }
        val essentialTotal = essentialItems.sumOf { it.item.estimatedMinutes }
        val essentialDone = essentialItems.filter { it.done }.sumOf { it.item.estimatedMinutes }
        val effectiveCap = dayOverride?.takeIf { it.deletedAt == null }?.customCapMinutes ?: defaultDailyCapMinutes

        return UniversalDayView(
            date = date,
            scheduledItems = scheduled,
            overdueItems = overdue,
            inboxCount = inboxCount,
            plannedMinutes = plannedMin,
            completedMinutes = completedMin,
            essentialTotalMinutes = essentialTotal,
            essentialCompletedMinutes = essentialDone,
            dailyCapMinutes = effectiveCap,
        )
    }

    fun computeTimeframeItems(
        scope: PlanTimeframe,
        anchorDate: LocalDate,
        items: List<StudyItem>,
        completions: Map<Pair<String, String>, ItemCompletion>,
        subjects: Map<String, Subject> = emptyMap(),
    ): List<ResolvedStudyOccurrence> {
        val activeItems = items.filter { it.deletedAt == null && !it.isArchived }
        return when (scope) {
            PlanTimeframe.TODAY -> computeDaySnapshot(anchorDate, activeItems, completions, subjects).scheduledItems
            PlanTimeframe.WEEK -> {
                val irWd = (anchorDate.dayOfWeek.value + 1) % 7
                val start = anchorDate.minusDays(irWd.toLong())
                val dates = (0L..6L).map { start.plusDays(it) }
                resolveForDates(dates, activeItems, completions, subjects)
            }
            PlanTimeframe.MONTH -> {
                val j = com.pulse.domain.date.JalaliCalendar.fromLocalDate(anchorDate)
                val len = com.pulse.domain.date.JalaliCalendar.monthLength(j.year, j.month)
                val start = com.pulse.domain.date.JalaliCalendar.toLocalDate(j.year, j.month, 1)
                val dates = (0L until len.toLong()).map { start.plusDays(it) }
                resolveForDates(dates, activeItems, completions, subjects)
            }
            PlanTimeframe.ALL_AND_INBOX -> activeItems.map { item ->
                val dateKey = item.scheduledDate ?: ""
                val occKey = if (item.isRecurring) anchorDate.toString() else ItemCompletion.ONCE
                val comp = completions[item.id to occKey]?.takeIf { it.deletedAt == null }
                ResolvedStudyOccurrence(
                    item = item,
                    subject = item.subjectId?.let { subjects[it] },
                    occurrenceDate = dateKey,
                    occurrenceKey = occKey,
                    done = comp?.done == true,
                    actualMinutes = comp?.actualMinutes ?: 0,
                )
            }.sortedWith(
                compareBy<ResolvedStudyOccurrence> { it.done }
                    .thenBy { it.item.scheduledDate == null }
                    .thenBy { it.item.scheduledDate ?: "9999-12-31" }
                    .thenBy { it.item.priority.ordinal }
            )
        }
    }

    private fun resolveForDates(
        dates: List<LocalDate>,
        activeItems: List<StudyItem>,
        completions: Map<Pair<String, String>, ItemCompletion>,
        subjects: Map<String, Subject>,
    ): List<ResolvedStudyOccurrence> = buildList {
        for (d in dates) {
            val iso = d.toString()
            for (item in activeItems) {
                if (!RecurrenceEngine.occursOn(item, d)) continue
                val key = RecurrenceEngine.occurrenceKey(item, d)
                val comp = completions[item.id to key]?.takeIf { it.deletedAt == null }
                add(
                    ResolvedStudyOccurrence(
                        item = item,
                        subject = item.subjectId?.let { subjects[it] },
                        occurrenceDate = iso,
                        occurrenceKey = key,
                        done = comp?.done == true,
                        actualMinutes = comp?.actualMinutes ?: 0,
                    )
                )
            }
        }
    }

    fun computeUniversalBurnup(
        today: LocalDate,
        activePlan: StudyPlan?,
        items: List<StudyItem>,
        completions: Map<Pair<String, String>, ItemCompletion>,
    ): List<BurnupPoint> {
        val activeItems = items.filter { it.deletedAt == null && !it.isArchived }
        val (start, end) = if (activePlan != null) {
            val s = runCatching { LocalDate.parse(activePlan.startDate) }.getOrElse { today.minusDays(13) }
            val e = runCatching { LocalDate.parse(activePlan.endDate) }.getOrElse { today }
            s to e
        } else {
            today.minusDays(13) to today
        }
        val totalDays = java.time.temporal.ChronoUnit.DAYS.between(start, end).toInt().coerceIn(0, 120)
        var plannedCum = 0
        var completedCum = 0
        return (0..totalDays).map { idx ->
            val d = start.plusDays(idx.toLong())
            val dayItems = activeItems.filter { RecurrenceEngine.occursOn(it, d) }
            plannedCum += dayItems.sumOf { it.estimatedMinutes }
            completedCum += dayItems.filter {
                val key = RecurrenceEngine.occurrenceKey(it, d)
                completions[it.id to key]?.takeIf { c -> c.deletedAt == null }?.done == true
            }.sumOf { it.estimatedMinutes }
            BurnupPoint(
                dayNumber = idx + 1,
                localDate = d.toString(),
                plannedCumulativeMinutes = plannedCum,
                completedCumulativeMinutes = completedCum,
            )
        }
    }

    fun computeSubjectStats(
        items: List<StudyItem>,
        completions: Map<Pair<String, String>, ItemCompletion>,
        sessions: List<StudySession>,
        subjects: List<Subject>,
    ): List<UniversalSubjectStat> {
        val activeItems = items.filter { it.deletedAt == null && !it.isArchived }
        val activeSessions = sessions.filter { it.deletedAt == null && it.durationMinutes > 0 }
        return subjects
            .filter { it.deletedAt == null && !it.isArchived }
            .sortedBy { it.sortOrder }
            .mapNotNull { subj ->
                val subItems = activeItems.filter { it.subjectId == subj.id }
                val focusMin = activeSessions.filter {
                    it.subject == subj.name || it.subject == subj.id
                }.sumOf { it.durationMinutes }
                if (subItems.isEmpty() && focusMin == 0) return@mapNotNull null
                val doneItems = subItems.filter { item ->
                    if (item.isRecurring) {
                        completions.entries.any { (k, v) -> k.first == item.id && v.deletedAt == null && v.done }
                    } else {
                        completions[item.id to ItemCompletion.ONCE]?.takeIf { it.deletedAt == null }?.done == true
                    }
                }
                UniversalSubjectStat(
                    subject = subj,
                    totalTasks = subItems.size,
                    completedTasks = doneItems.size,
                    totalMinutes = subItems.sumOf { it.estimatedMinutes },
                    completedMinutes = doneItems.sumOf { it.estimatedMinutes },
                    focusMinutes = focusMin,
                )
            }
    }
}
