package com.pulse.domain.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FocusSessionRecoveryTest {
    private fun baseSnapshot(
        isPaused: Boolean = false,
        isPomodoro: Boolean = false,
        phase: String = "WORK",
        totalSec: Int = 25 * 60,
        remainingSec: Int = 25 * 60,
        bootCount: Int = 7,
    ) = FocusSessionSnapshot(
        sessionId = "sess-1",
        taskId = 42,
        itemId = "item-42",
        occurrenceKey = "2026-12-21",
        taskTitle = "گزارش ماهانه",
        subject = "Work",
        isPaused = isPaused,
        isPomodoroMode = isPomodoro,
        pomodoroPhaseName = phase,
        pomodoroRound = 2,
        pomodoroTotalRounds = 4,
        workMinutes = 25,
        shortBreakMinutes = 5,
        longBreakMinutes = 15,
        totalSeconds = totalSec,
        remainingSecondsAtSave = remainingSec,
        startedAtWallMs = 1_000_000L,
        segmentStartElapsedMs = 50_000L,
        segmentStartWallMs = 1_000_000L,
        bootCount = bootCount,
        revision = 1L,
    )

    @Test
    fun `null snapshot returns NoSession`() {
        val result = FocusSessionRecovery.evaluate(null, 1_000_000L, 50_000L, 7)
        assertEquals(FocusRecoveryOutcome.NoSession, result)
    }

    @Test
    fun `running session on same boot resumes with monotonic remaining time`() {
        val result = FocusSessionRecovery.evaluate(
            snapshot = baseSnapshot(remainingSec = 1500),
            currentWallMs = 1_000_000L - 3600_000L, // wall clock moved backwards manually
            currentElapsedMs = 50_000L + 300_000L, // 5 minutes elapsed monotonically
            currentBootCount = 7,
        )
        assertTrue(result is FocusRecoveryOutcome.ResumeRunning)
        assertEquals(1200, (result as FocusRecoveryOutcome.ResumeRunning).remainingSeconds)
    }

    @Test
    fun `paused session ignores elapsed time`() {
        val result = FocusSessionRecovery.evaluate(
            snapshot = baseSnapshot(isPaused = true, remainingSec = 900),
            currentWallMs = 5_000_000L,
            currentElapsedMs = 999_000L,
            currentBootCount = 7,
        )
        assertTrue(result is FocusRecoveryOutcome.RestorePaused)
        assertEquals(900, (result as FocusRecoveryOutcome.RestorePaused).remainingSeconds)
    }

    @Test
    fun `elapsed session completes once with deterministic log id`() {
        val result = FocusSessionRecovery.evaluate(
            snapshot = baseSnapshot(isPomodoro = true, phase = "WORK", remainingSec = 600),
            currentWallMs = 9_999_999L,
            currentElapsedMs = 50_000L + 1_200_000L,
            currentBootCount = 7,
        )
        assertTrue(result is FocusRecoveryOutcome.CompleteElapsed)
        val completed = result as FocusRecoveryOutcome.CompleteElapsed
        assertEquals("focus_sess-1_r2_WORK", completed.sessionLogId)
        assertEquals(25, completed.completedDurationMinutes)
        assertTrue(completed.isWorkPhase)
        assertEquals(1_600_000L, completed.endedAtWallMs)
    }

    @Test
    fun `elapsed pomodoro break does not log work session`() {
        val result = FocusSessionRecovery.evaluate(
            snapshot = baseSnapshot(isPomodoro = true, phase = "SHORT_BREAK", totalSec = 300, remainingSec = 300),
            currentWallMs = 2_000_000L,
            currentElapsedMs = 50_000L + 400_000L,
            currentBootCount = 7,
        )
        assertTrue(result is FocusRecoveryOutcome.CompleteElapsed)
        assertFalse((result as FocusRecoveryOutcome.CompleteElapsed).isWorkPhase)
    }

    @Test
    fun `reboot triggers RequiresUserRecovery with trustworthy duration`() {
        val result = FocusSessionRecovery.evaluate(
            snapshot = baseSnapshot(totalSec = 1500, remainingSec = 900, bootCount = 7),
            currentWallMs = 5_000_000L,
            currentElapsedMs = 10_000L,
            currentBootCount = 8,
        )
        assertTrue(result is FocusRecoveryOutcome.RequiresUserRecovery)
        val rec = result as FocusRecoveryOutcome.RequiresUserRecovery
        assertEquals(RecoveryReason.DEVICE_REBOOT, rec.reason)
        assertEquals(10, rec.trustworthyElapsedMinutes)
    }

    @Test
    fun `negative monotonic delta triggers clock anomaly recovery`() {
        val result = FocusSessionRecovery.evaluate(
            snapshot = baseSnapshot(totalSec = 1500, remainingSec = 1200, bootCount = 7),
            currentWallMs = 5_000_000L,
            currentElapsedMs = 10_000L,
            currentBootCount = 7,
        )
        assertTrue(result is FocusRecoveryOutcome.RequiresUserRecovery)
        assertEquals(RecoveryReason.CLOCK_ANOMALY, (result as FocusRecoveryOutcome.RequiresUserRecovery).reason)
    }

    @Test
    fun `stale notification action for older session is rejected`() {
        assertFalse(FocusSessionRecovery.isActionValidForSession("sess-2", "sess-1"))
        assertTrue(FocusSessionRecovery.isActionValidForSession("sess-2", "sess-2"))
        assertTrue(FocusSessionRecovery.isActionValidForSession("sess-2", null))
        assertFalse(FocusSessionRecovery.isActionValidForSession(null, "sess-2"))
    }
}
