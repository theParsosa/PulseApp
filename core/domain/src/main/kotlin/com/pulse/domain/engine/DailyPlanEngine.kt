package com.pulse.domain.engine

import com.pulse.domain.model.DayOverride
import com.pulse.domain.model.PlanDay
import com.pulse.domain.model.PlanManifest
import com.pulse.domain.model.StudyTask
import com.pulse.domain.model.StudyTier
import com.pulse.domain.model.SubjectSummary
import com.pulse.domain.model.TaskProgress
import java.time.LocalDate

data class DailyViewSummary(
    val planDay: PlanDay?,
    val effectiveCapMinutes: Int,
    val visibleTasks: List<StudyTask>,
    val allTasksForDay: List<StudyTask>,
    val totalMinutes: Int,
    val completedMinutes: Int,
    val totalFloorMinutes: Int,
    val completedFloorMinutes: Int,
    val isFloorComplete: Boolean,
)

data class BurnupPoint(
    val dayNumber: Int,
    val localDate: String,
    val plannedCumulativeMinutes: Int,
    val completedCumulativeMinutes: Int,
)

object DailyPlanEngine {
    fun computeDayView(
        targetDate: LocalDate,
        manifest: PlanManifest,
        progress: Map<Int, TaskProgress>,
        overrides: Map<String, DayOverride>,
        floorShieldOnly: Boolean,
    ): DailyViewSummary {
        val dateIso = targetDate.toString()
        val dayByNumber = manifest.days.associateBy { it.dayNumber }
        val planDay = manifest.days.firstOrNull { it.localDate == dateIso }
        val activeOverrides = overrides.values.filter { it.deletedAt == null }

        val allTasksForDay = manifest.tasks.filter { task ->
            val planned = dayByNumber[task.dayNumber]?.localDate ?: return@filter false
            resolveEffectiveTaskDate(task.id, planned, overrides) == dateIso
        }.sortedWith(compareBy<StudyTask> { it.tier.ordinal }.thenBy { it.id })

        val floorTasks = allTasksForDay.filter { it.tier == StudyTier.FLOOR }
        val totalFloorMin = floorTasks.sumOf { it.minutes }
        val completedFloorMin = floorTasks.filter { progress[it.id]?.completed == true }.sumOf { it.minutes }
        val isFloorComplete = floorTasks.isNotEmpty() && floorTasks.all { progress[it.id]?.completed == true }

        val visibleTasks = if (floorShieldOnly) floorTasks else allTasksForDay
        val totalMin = allTasksForDay.sumOf { it.minutes }
        val completedMin = allTasksForDay.filter { progress[it.id]?.completed == true }.sumOf { it.minutes }

        val customCap = overrides[dateIso]?.takeIf { it.deletedAt == null }?.customCapMinutes
        val effectiveCap = customCap ?: planDay?.capMinutes ?: 0

        return DailyViewSummary(
            planDay = planDay,
            effectiveCapMinutes = effectiveCap,
            visibleTasks = visibleTasks,
            allTasksForDay = allTasksForDay,
            totalMinutes = totalMin,
            completedMinutes = completedMin,
            totalFloorMinutes = totalFloorMin,
            completedFloorMinutes = completedFloorMin,
            isFloorComplete = isFloorComplete,
        )
    }

    fun computeBurnup(
        manifest: PlanManifest,
        progress: Map<Int, TaskProgress>,
        overrides: Map<String, DayOverride>,
    ): List<BurnupPoint> {
        val dayByNumber = manifest.days.associateBy { it.dayNumber }
        val tasksByDate = manifest.tasks.groupBy { task ->
            val planned = dayByNumber[task.dayNumber]?.localDate.orEmpty()
            if (planned.isEmpty()) planned else resolveEffectiveTaskDate(task.id, planned, overrides)
        }

        var plannedCum = 0
        var completedCum = 0
        return manifest.days.sortedBy { it.dayNumber }.map { day ->
            val dayTasks = tasksByDate[day.localDate].orEmpty()
            plannedCum += dayTasks.sumOf { it.minutes }
            completedCum += dayTasks.filter { progress[it.id]?.completed == true }.sumOf { it.minutes }
            BurnupPoint(
                dayNumber = day.dayNumber,
                localDate = day.localDate,
                plannedCumulativeMinutes = plannedCum,
                completedCumulativeMinutes = completedCum,
            )
        }
    }

    fun computeSubjectSummaries(
        manifest: PlanManifest,
        progress: Map<Int, TaskProgress>,
    ): List<SubjectSummary> = manifest.tasks
        .groupBy { it.subject }
        .entries
        .sortedByDescending { (_, tasks) -> tasks.sumOf { it.minutes } }
        .map { (subject, tasks) ->
            val doneTasks = tasks.filter { progress[it.id]?.completed == true }
            SubjectSummary(
                subject = subject,
                totalMinutes = tasks.sumOf { it.minutes },
                completedMinutes = doneTasks.sumOf { it.minutes },
                totalTasks = tasks.size,
                completedTasks = doneTasks.size,
            )
        }
}

/**
 * Where a task actually lives after day overrides. A move is recorded on the date the task
 * was moved *from*, so follow the chain planned -> moved -> moved again. Revisiting a date
 * (moved back) stops there.
 */
fun resolveEffectiveTaskDate(
    taskId: Int,
    plannedDate: String,
    overrides: Map<String, DayOverride>,
): String {
    var d = plannedDate
    val seen = hashSetOf(d)
    while (true) {
        val next = overrides[d]?.takeIf { it.deletedAt == null }?.movedTasks?.get(taskId) ?: return d
        if (!seen.add(next)) return next
        d = next
    }
}
