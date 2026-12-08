package com.pulse.domain.engine

import com.pulse.domain.model.DistractionAppStat
import com.pulse.domain.model.DistractionSummary

enum class UsageEventType {
    RESUMED,
    PAUSED,
    STOPPED,
}

data class RawUsageEvent(
    val packageName: String,
    val appLabel: String,
    val type: UsageEventType,
    val timestampMs: Long,
)

object UsageEventReducer {
    fun summarize(
        localDate: String,
        events: List<RawUsageEvent>,
        distractedPackages: Set<String>,
        windowStartMs: Long,
        windowEndMs: Long,
    ): DistractionSummary {
        val sorted = events
            .asSequence()
            .filter { it.packageName in distractedPackages }
            .sortedBy { it.timestampMs }
            .toList()

        val activeStart = mutableMapOf<String, Long>()
        val labels = mutableMapOf<String, String>()
        val totalsMs = mutableMapOf<String, Long>()

        for (ev in sorted) {
            labels[ev.packageName] = ev.appLabel
            val clamped = ev.timestampMs.coerceIn(windowStartMs, windowEndMs)
            when (ev.type) {
                UsageEventType.RESUMED -> activeStart[ev.packageName] = clamped
                UsageEventType.PAUSED, UsageEventType.STOPPED -> {
                    val start = activeStart.remove(ev.packageName) ?: continue
                    if (clamped > start) {
                        totalsMs[ev.packageName] = (totalsMs[ev.packageName] ?: 0L) + (clamped - start)
                    }
                }
            }
        }

        for ((pkg, start) in activeStart) {
            if (windowEndMs > start) {
                totalsMs[pkg] = (totalsMs[pkg] ?: 0L) + (windowEndMs - start)
            }
        }

        val breakdown = totalsMs.entries
            .map { (pkg, ms) ->
                DistractionAppStat(
                    packageName = pkg,
                    appLabel = labels[pkg] ?: pkg,
                    foregroundMinutes = (ms / 60_000L).toInt(),
                )
            }
            .filter { it.foregroundMinutes > 0 }
            .sortedByDescending { it.foregroundMinutes }

        return DistractionSummary(
            localDate = localDate,
            totalDistractionMinutes = breakdown.sumOf { it.foregroundMinutes },
            breakdown = breakdown,
        )
    }
}
