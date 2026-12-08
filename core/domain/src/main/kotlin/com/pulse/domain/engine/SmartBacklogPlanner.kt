package com.pulse.domain.engine

import com.pulse.domain.model.DayOverride
import com.pulse.domain.model.PlanDay
import com.pulse.domain.model.PlanManifest
import com.pulse.domain.model.StudyTask
import com.pulse.domain.model.TaskProgress
import com.pulse.domain.text.toPersianDurationCompact
import java.time.DayOfWeek
import java.time.LocalDate

enum class BacklogFit { CLEAN, STRETCH }

data class BacklogRecommendation(
    val task: StudyTask,
    val sourceDate: String,
    val recommendedDate: String,
    val recommendedDayNumber: Int,
    val fit: BacklogFit,
    val overMinutes: Int,
    val reasonFa: String,
)

/**
 * Distributes overdue tasks cleanly across upcoming under-capacity / Friday buffer days
 * instead of cramming everything into today (ported from the web app's planCarryover).
 */
object SmartBacklogPlanner {
    private const val LOOKAHEAD_DAYS = 14L

    fun plan(
        backlogTasks: List<StudyTask>,
        todayDate: LocalDate,
        manifest: PlanManifest,
        progress: Map<Int, TaskProgress>,
        overrides: Map<String, DayOverride>,
    ): List<BacklogRecommendation> {
        if (backlogTasks.isEmpty()) return emptyList()

        val dayByNum = manifest.days.associateBy { it.dayNumber }
        val dayByDate = manifest.days.associateBy { it.localDate }
        val todayIso = todayDate.toString()
        val maxIso = todayDate.plusDays(LOOKAHEAD_DAYS).toString()

        val candidateDays: List<PlanDay> = manifest.days
            .filter { it.localDate in todayIso..maxIso && !it.isExamDay }
            .sortedBy { it.localDate }

        if (candidateDays.isEmpty()) return emptyList()

        // Current uncompleted minutes per effective date.
        val simLoad = mutableMapOf<String, Int>()
        for (t in manifest.tasks) {
            if (progress[t.id]?.completed == true) continue
            val planned = dayByNum[t.dayNumber]?.localDate ?: continue
            val eff = resolveEffectiveTaskDate(t.id, planned, overrides)
            simLoad[eff] = (simLoad[eff] ?: 0) + t.minutes
        }

        val sortedBacklog = backlogTasks.sortedWith(compareBy({ it.dayNumber }, { it.id }))
        val results = mutableListOf<BacklogRecommendation>()

        for (task in sortedBacklog) {
            val planned = dayByNum[task.dayNumber]?.localDate ?: continue
            val sourceDate = resolveEffectiveTaskDate(task.id, planned, overrides)

            var bestClean: PlanDay? = null
            var bestCleanScore = Float.POSITIVE_INFINITY
            var bestStretch: PlanDay? = null
            var bestStretchOver = Int.MAX_VALUE

            for ((offset, day) in candidateDays.withIndex()) {
                val load = simLoad[day.localDate] ?: 0
                val nextLoad = load + task.minutes
                if (nextLoad <= day.capMinutes) {
                    val isFriday = LocalDate.parse(day.localDate).dayOfWeek == DayOfWeek.FRIDAY
                    val urgency = offset * 2.5f
                    val friBonus = if (isFriday) -4f else 0f
                    val lightBonus = if (load < 240) -2f else 0f
                    val score = urgency + friBonus + lightBonus
                    if (score < bestCleanScore) {
                        bestCleanScore = score
                        bestClean = day
                    }
                } else {
                    val over = nextLoad - day.capMinutes
                    if (over < bestStretchOver) {
                        bestStretchOver = over
                        bestStretch = day
                    }
                }
            }

            if (bestClean != null) {
                simLoad[bestClean.localDate] = (simLoad[bestClean.localDate] ?: 0) + task.minutes
                results += BacklogRecommendation(
                    task = task,
                    sourceDate = sourceDate,
                    recommendedDate = bestClean.localDate,
                    recommendedDayNumber = bestClean.dayNumber,
                    fit = BacklogFit.CLEAN,
                    overMinutes = 0,
                    reasonFa = "جایگذاری امن در ظرفیت",
                )
            } else {
                val dest = bestStretch ?: candidateDays.first()
                val over = ((simLoad[dest.localDate] ?: 0) + task.minutes - dest.capMinutes).coerceAtLeast(0)
                simLoad[dest.localDate] = (simLoad[dest.localDate] ?: 0) + task.minutes
                results += BacklogRecommendation(
                    task = task,
                    sourceDate = sourceDate,
                    recommendedDate = dest.localDate,
                    recommendedDayNumber = dest.dayNumber,
                    fit = BacklogFit.STRETCH,
                    overMinutes = over,
                    reasonFa = "سرریز سقف +${over.toPersianDurationCompact()}",
                )
            }
        }
        return results
    }
}
