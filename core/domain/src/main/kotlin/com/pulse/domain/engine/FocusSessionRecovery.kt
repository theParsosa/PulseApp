package com.pulse.domain.engine

/**
 * Durable snapshot of an active focus/Pomodoro session used to reconstruct
 * state accurately after ordinary process death, clock changes, or reboot.
 */
data class FocusSessionSnapshot(
    val sessionId: String,
    val taskId: Int?,
    val itemId: String?,
    val occurrenceKey: String?,
    val taskTitle: String,
    val subject: String,
    val isPaused: Boolean,
    val isPomodoroMode: Boolean,
    val pomodoroPhaseName: String,
    val pomodoroRound: Int,
    val pomodoroTotalRounds: Int,
    val workMinutes: Int,
    val shortBreakMinutes: Int,
    val longBreakMinutes: Int,
    val totalSeconds: Int,
    val remainingSecondsAtSave: Int,
    val startedAtWallMs: Long,
    val segmentStartElapsedMs: Long,
    val segmentStartWallMs: Long,
    val bootCount: Int,
    val revision: Long = 0L,
)

enum class RecoveryReason {
    DEVICE_REBOOT,
    CLOCK_ANOMALY,
    CORRUPT_SNAPSHOT,
}

sealed interface FocusRecoveryOutcome {
    data object NoSession : FocusRecoveryOutcome

    data class ResumeRunning(
        val snapshot: FocusSessionSnapshot,
        val remainingSeconds: Int,
    ) : FocusRecoveryOutcome

    data class RestorePaused(
        val snapshot: FocusSessionSnapshot,
        val remainingSeconds: Int,
    ) : FocusRecoveryOutcome

    data class CompleteElapsed(
        val snapshot: FocusSessionSnapshot,
        val sessionLogId: String,
        val completedDurationMinutes: Int,
        val endedAtWallMs: Long,
        val isWorkPhase: Boolean,
    ) : FocusRecoveryOutcome

    data class RequiresUserRecovery(
        val snapshot: FocusSessionSnapshot,
        val trustworthyElapsedMinutes: Int,
        val reason: RecoveryReason,
    ) : FocusRecoveryOutcome
}

object FocusSessionRecovery {
    private const val PHASE_WORK = "WORK"

    /**
     * Generates a deterministic StudySession id for idempotent completion logging.
     */
    fun deterministicLogId(
        sessionId: String,
        isPomodoroMode: Boolean,
        pomodoroRound: Int,
        pomodoroPhaseName: String,
    ): String {
        return if (isPomodoroMode) {
            "focus_${sessionId}_r${pomodoroRound}_${pomodoroPhaseName}"
        } else {
            "focus_$sessionId"
        }
    }

    /**
     * Validates whether a notification/receiver command targets the currently active session.
     * Null actionSessionId is permitted only for legacy/internal UI commands.
     */
    fun isActionValidForSession(
        activeSessionId: String?,
        actionSessionId: String?,
    ): Boolean {
        if (activeSessionId.isNullOrBlank()) return false
        if (actionSessionId == null) return true
        return activeSessionId == actionSessionId
    }

    /**
     * Evaluates a persisted session snapshot against current monotonic & wall clocks.
     * Uses monotonic elapsed time on the same boot so manual wall-clock shifts cannot
     * inflate or produce negative durations.
     */
    fun evaluate(
        snapshot: FocusSessionSnapshot?,
        currentWallMs: Long,
        currentElapsedMs: Long,
        currentBootCount: Int,
    ): FocusRecoveryOutcome {
        if (snapshot == null) return FocusRecoveryOutcome.NoSession
        if (snapshot.sessionId.isBlank() || snapshot.totalSeconds <= 0 || snapshot.remainingSecondsAtSave < 0) {
            return FocusRecoveryOutcome.RequiresUserRecovery(
                snapshot = snapshot,
                trustworthyElapsedMinutes = 0,
                reason = RecoveryReason.CORRUPT_SNAPSHOT,
            )
        }

        // Paused sessions do not accumulate elapsed time while stopped.
        if (snapshot.isPaused) {
            val safeRemaining = snapshot.remainingSecondsAtSave.coerceIn(0, snapshot.totalSeconds)
            return FocusRecoveryOutcome.RestorePaused(
                snapshot = snapshot,
                remainingSeconds = safeRemaining,
            )
        }

        // Reboot invalidates monotonic elapsed anchor; ask user instead of guessing.
        if (snapshot.bootCount >= 0 && currentBootCount >= 0 && snapshot.bootCount != currentBootCount) {
            val savedElapsedSec = (snapshot.totalSeconds - snapshot.remainingSecondsAtSave).coerceAtLeast(0)
            return FocusRecoveryOutcome.RequiresUserRecovery(
                snapshot = snapshot,
                trustworthyElapsedMinutes = savedElapsedSec / 60,
                reason = RecoveryReason.DEVICE_REBOOT,
            )
        }

        val elapsedSinceSaveMs = currentElapsedMs - snapshot.segmentStartElapsedMs
        if (elapsedSinceSaveMs < 0L) {
            val savedElapsedSec = (snapshot.totalSeconds - snapshot.remainingSecondsAtSave).coerceAtLeast(0)
            return FocusRecoveryOutcome.RequiresUserRecovery(
                snapshot = snapshot,
                trustworthyElapsedMinutes = savedElapsedSec / 60,
                reason = RecoveryReason.CLOCK_ANOMALY,
            )
        }

        val elapsedSinceSaveSec = (elapsedSinceSaveMs / 1000L).toInt()
        val remaining = (snapshot.remainingSecondsAtSave - elapsedSinceSaveSec).coerceAtLeast(0)

        if (remaining > 0) {
            return FocusRecoveryOutcome.ResumeRunning(
                snapshot = snapshot,
                remainingSeconds = remaining,
            )
        }

        val totalCompletedMinutes = if (snapshot.isPomodoroMode && snapshot.pomodoroPhaseName == PHASE_WORK) {
            snapshot.workMinutes.coerceAtLeast(1)
        } else {
            (snapshot.totalSeconds.coerceAtLeast(60)) / 60
        }
        val cappedEndWall = snapshot.segmentStartWallMs + (snapshot.remainingSecondsAtSave.toLong() * 1000L)
        val endedAtWall = if (currentWallMs in snapshot.segmentStartWallMs..cappedEndWall) {
            currentWallMs
        } else {
            cappedEndWall.coerceAtLeast(snapshot.startedAtWallMs)
        }
        val isWorkPhase = !snapshot.isPomodoroMode || snapshot.pomodoroPhaseName == PHASE_WORK

        return FocusRecoveryOutcome.CompleteElapsed(
            snapshot = snapshot,
            sessionLogId = deterministicLogId(
                sessionId = snapshot.sessionId,
                isPomodoroMode = snapshot.isPomodoroMode,
                pomodoroRound = snapshot.pomodoroRound,
                pomodoroPhaseName = snapshot.pomodoroPhaseName,
            ),
            completedDurationMinutes = totalCompletedMinutes,
            endedAtWallMs = endedAtWall,
            isWorkPhase = isWorkPhase,
        )
    }
}
