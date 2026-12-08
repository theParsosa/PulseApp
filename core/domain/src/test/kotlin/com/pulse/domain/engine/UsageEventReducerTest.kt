package com.pulse.domain.engine

import org.junit.Assert.assertEquals
import org.junit.Test

class UsageEventReducerTest {
    @Test
    fun `pairs foreground resume and pause events accurately within day window`() {
        val events = listOf(
            RawUsageEvent("com.instagram.android", "Instagram", UsageEventType.RESUMED, 100_000L),
            RawUsageEvent("com.instagram.android", "Instagram", UsageEventType.PAUSED, 700_000L), // 10 min
            RawUsageEvent("org.telegram.messenger", "Telegram", UsageEventType.RESUMED, 800_000L),
            RawUsageEvent("org.telegram.messenger", "Telegram", UsageEventType.STOPPED, 1_100_000L), // 5 min
            RawUsageEvent("com.pulse.study", "Pulse", UsageEventType.RESUMED, 1_200_000L), // ignored
        )

        val summary = UsageEventReducer.summarize(
            localDate = "2026-12-08",
            events = events,
            distractedPackages = setOf("com.instagram.android", "org.telegram.messenger"),
            windowStartMs = 0L,
            windowEndMs = 2_000_000L,
        )

        assertEquals(15, summary.totalDistractionMinutes)
        assertEquals(10, summary.breakdown.first { it.packageName == "com.instagram.android" }.foregroundMinutes)
        assertEquals(5, summary.breakdown.first { it.packageName == "org.telegram.messenger" }.foregroundMinutes)
    }
}
