package com.pulse.system

import android.content.Context
import android.provider.Settings
import com.pulse.domain.engine.FocusSessionSnapshot

/**
 * Lightweight durable store for the single active focus/Pomodoro session.
 * Written ONLY on lifecycle transitions (start, pause, resume, add time, phase advance, finish/stop)
 * — never on per-second ticks.
 */
object FocusTimerStore {
    private const val PREFS_NAME = "pulse_active_focus_session"

    private const val KEY_HAS_SESSION = "has_session"
    private const val KEY_SESSION_ID = "session_id"
    private const val KEY_TASK_ID = "task_id"
    private const val KEY_ITEM_ID = "item_id"
    private const val KEY_OCCURRENCE_KEY = "occurrence_key"
    private const val KEY_TASK_TITLE = "task_title"
    private const val KEY_SUBJECT = "subject"
    private const val KEY_IS_PAUSED = "is_paused"
    private const val KEY_IS_POMODORO = "is_pomodoro"
    private const val KEY_PHASE = "phase"
    private const val KEY_ROUND = "round"
    private const val KEY_TOTAL_ROUNDS = "total_rounds"
    private const val KEY_WORK_MIN = "work_min"
    private const val KEY_SHORT_BREAK_MIN = "short_break_min"
    private const val KEY_LONG_BREAK_MIN = "long_break_min"
    private const val KEY_TOTAL_SEC = "total_sec"
    private const val KEY_REMAINING_SEC = "remaining_sec"
    private const val KEY_STARTED_AT_WALL = "started_at_wall"
    private const val KEY_SEG_START_ELAPSED = "seg_start_elapsed"
    private const val KEY_SEG_START_WALL = "seg_start_wall"
    private const val KEY_BOOT_COUNT = "boot_count"
    private const val KEY_REVISION = "revision"

    fun currentBootCount(context: Context): Int = runCatching {
        Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, -1)
    }.getOrDefault(-1)

    fun save(context: Context, snapshot: FocusSessionSnapshot) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putBoolean(KEY_HAS_SESSION, true)
            .putString(KEY_SESSION_ID, snapshot.sessionId)
            .putInt(KEY_TASK_ID, snapshot.taskId ?: -1)
            .putString(KEY_ITEM_ID, snapshot.itemId)
            .putString(KEY_OCCURRENCE_KEY, snapshot.occurrenceKey)
            .putString(KEY_TASK_TITLE, snapshot.taskTitle)
            .putString(KEY_SUBJECT, snapshot.subject)
            .putBoolean(KEY_IS_PAUSED, snapshot.isPaused)
            .putBoolean(KEY_IS_POMODORO, snapshot.isPomodoroMode)
            .putString(KEY_PHASE, snapshot.pomodoroPhaseName)
            .putInt(KEY_ROUND, snapshot.pomodoroRound)
            .putInt(KEY_TOTAL_ROUNDS, snapshot.pomodoroTotalRounds)
            .putInt(KEY_WORK_MIN, snapshot.workMinutes)
            .putInt(KEY_SHORT_BREAK_MIN, snapshot.shortBreakMinutes)
            .putInt(KEY_LONG_BREAK_MIN, snapshot.longBreakMinutes)
            .putInt(KEY_TOTAL_SEC, snapshot.totalSeconds)
            .putInt(KEY_REMAINING_SEC, snapshot.remainingSecondsAtSave)
            .putLong(KEY_STARTED_AT_WALL, snapshot.startedAtWallMs)
            .putLong(KEY_SEG_START_ELAPSED, snapshot.segmentStartElapsedMs)
            .putLong(KEY_SEG_START_WALL, snapshot.segmentStartWallMs)
            .putInt(KEY_BOOT_COUNT, snapshot.bootCount)
            .putLong(KEY_REVISION, snapshot.revision)
            .apply()
    }

    fun load(context: Context): FocusSessionSnapshot? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(KEY_HAS_SESSION, false)) return null
        val sessionId = prefs.getString(KEY_SESSION_ID, null).orEmpty()
        return FocusSessionSnapshot(
            sessionId = sessionId,
            taskId = prefs.getInt(KEY_TASK_ID, -1).takeIf { it >= 0 },
            itemId = prefs.getString(KEY_ITEM_ID, null),
            occurrenceKey = prefs.getString(KEY_OCCURRENCE_KEY, null),
            taskTitle = prefs.getString(KEY_TASK_TITLE, "").orEmpty(),
            subject = prefs.getString(KEY_SUBJECT, "General").orEmpty(),
            isPaused = prefs.getBoolean(KEY_IS_PAUSED, false),
            isPomodoroMode = prefs.getBoolean(KEY_IS_POMODORO, false),
            pomodoroPhaseName = prefs.getString(KEY_PHASE, PomodoroPhase.WORK.name) ?: PomodoroPhase.WORK.name,
            pomodoroRound = prefs.getInt(KEY_ROUND, 1).coerceAtLeast(1),
            pomodoroTotalRounds = prefs.getInt(KEY_TOTAL_ROUNDS, 4).coerceAtLeast(1),
            workMinutes = prefs.getInt(KEY_WORK_MIN, 25).coerceAtLeast(1),
            shortBreakMinutes = prefs.getInt(KEY_SHORT_BREAK_MIN, 5).coerceAtLeast(1),
            longBreakMinutes = prefs.getInt(KEY_LONG_BREAK_MIN, 15).coerceAtLeast(1),
            totalSeconds = prefs.getInt(KEY_TOTAL_SEC, 0),
            remainingSecondsAtSave = prefs.getInt(KEY_REMAINING_SEC, 0),
            startedAtWallMs = prefs.getLong(KEY_STARTED_AT_WALL, 0L),
            segmentStartElapsedMs = prefs.getLong(KEY_SEG_START_ELAPSED, 0L),
            segmentStartWallMs = prefs.getLong(KEY_SEG_START_WALL, 0L),
            bootCount = prefs.getInt(KEY_BOOT_COUNT, -1),
            revision = prefs.getLong(KEY_REVISION, 0L),
        )
    }

    fun clear(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .apply()
    }
}
