package com.pulse.domain.engine

import java.time.LocalDate
import java.time.LocalTime

/**
 * Deterministically selects the quiet "Next Action" suggestion for Today.
 * Pure domain logic with zero network/AI dependency and injected time/date.
 */
object NextActionSelector {
    /**
     * Returns all eligible pending occurrences ordered by actionability:
     * 1. Scheduled tasks whose start time has arrived (or is within the current minute).
     * 2. Explicit priority (highest first).
     * 3. Manual sortOrder, then createdAt, then stable item id.
     *
     * Future-timed tasks whose scheduled time has not arrived yet are excluded when
     * non-future alternatives exist.
     */
    fun rankedCandidates(
        candidates: List<ResolvedStudyOccurrence>,
        selectedDate: LocalDate,
        today: LocalDate,
        nowTime: LocalTime,
    ): List<ResolvedStudyOccurrence> {
        if (selectedDate != today) return emptyList()
        val eligible = candidates.filter { occ ->
            !occ.done && occ.item.deletedAt == null && !occ.item.isArchived
        }
        if (eligible.isEmpty()) return emptyList()

        val actionableNow = eligible.filter { occ ->
            val scheduled = occ.item.scheduledTime?.let { parseTime(it) }
            scheduled == null || !scheduled.isAfter(nowTime)
        }
        val pool = if (actionableNow.isNotEmpty()) actionableNow else emptyList()
        if (pool.isEmpty()) return emptyList()

        return pool.sortedWith(
            compareBy<ResolvedStudyOccurrence> { occ ->
                val scheduled = occ.item.scheduledTime?.let { parseTime(it) }
                if (scheduled != null) 0 else 1
            }
                .thenBy { it.item.priority.ordinal }
                .thenBy { it.item.sortOrder }
                .thenBy { it.item.createdAt }
                .thenBy { it.item.id },
        )
    }

    fun select(
        candidates: List<ResolvedStudyOccurrence>,
        selectedDate: LocalDate,
        today: LocalDate,
        nowTime: LocalTime,
        cycleIndex: Int = 0,
    ): ResolvedStudyOccurrence? {
        val ranked = rankedCandidates(candidates, selectedDate, today, nowTime)
        if (ranked.isEmpty()) return null
        val safeIdx = ((cycleIndex % ranked.size) + ranked.size) % ranked.size
        return ranked[safeIdx]
    }

    private fun parseTime(raw: String): LocalTime? = runCatching {
        LocalTime.parse(raw.trim())
    }.getOrNull()
}
