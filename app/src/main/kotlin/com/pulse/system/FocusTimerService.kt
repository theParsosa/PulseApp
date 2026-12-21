package com.pulse.system

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.media.AudioManager
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.pulse.MainActivity
import com.pulse.R
import com.pulse.data.preferences.PulsePreferences
import com.pulse.data.sync.PulseRepository
import com.pulse.domain.engine.FocusRecoveryOutcome
import com.pulse.domain.engine.FocusSessionRecovery
import com.pulse.domain.engine.FocusSessionSnapshot
import com.pulse.domain.model.StudySession
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject
import java.time.LocalDate
import java.util.UUID

enum class PomodoroPhase {
    WORK,
    SHORT_BREAK,
    LONG_BREAK,
}

data class TimerServiceState(
    val sessionId: String? = null,
    val isRunning: Boolean = false,
    val isPaused: Boolean = false,
    val taskId: Int? = null,
    val itemId: String? = null,
    val occurrenceKey: String? = null,
    val taskTitle: String = "",
    val subject: String = "",
    val remainingSeconds: Int = 25 * 60,
    val totalSeconds: Int = 25 * 60,
    val isPomodoroMode: Boolean = false,
    val pomodoroPhase: PomodoroPhase = PomodoroPhase.WORK,
    val pomodoroRound: Int = 1,
    val pomodoroTotalRounds: Int = 4,
    val workMinutes: Int = 25,
    val shortBreakMinutes: Int = 5,
    val longBreakMinutes: Int = 15,
)

class FocusTimerService : Service() {
    private val repository: PulseRepository by inject()
    private val prefs: PulsePreferences by inject()
    private val audio: PulseAudioEngine by inject()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var tickJob: Job? = null
    private var startedAtMs: Long = 0L
    private var targetEndElapsedMs: Long = 0L
    private var revision: Long = 0L
    private var noisyRegistered = false
    private val loggedSessionKeys = mutableSetOf<String>()

    private val noisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
                audio.pauseAmbient()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        runCatching {
            ContextCompat.registerReceiver(
                this,
                noisyReceiver,
                IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
            noisyRegistered = true
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ensureChannel()
        val action = intent?.action
        val actionSessionId = intent?.getStringExtra(EXTRA_SESSION_ID)

        if (action == null) {
            restoreFromStore()
            return if (_timerState.value.isRunning) START_STICKY else START_NOT_STICKY
        }

        // If a recreated process receives a notification/alarm action before in-memory state is loaded, restore first.
        if (!_timerState.value.isRunning && action !in setOf(ACTION_START, ACTION_START_POMODORO, ACTION_STOP)) {
            restoreFromStore()
        }

        // Reject stale notification/alarm actions targeting an older session.
        if (action !in setOf(ACTION_START, ACTION_START_POMODORO, ACTION_STOP) &&
            actionSessionId != null &&
            !FocusSessionRecovery.isActionValidForSession(_timerState.value.sessionId, actionSessionId)
        ) {
            return if (_timerState.value.isRunning) START_STICKY else START_NOT_STICKY
        }

        when (action) {
            ACTION_START -> {
                val taskId = intent.getIntExtra(EXTRA_TASK_ID, -1).takeIf { it >= 0 }
                val itemId = intent.getStringExtra(EXTRA_ITEM_ID)
                val occurrenceKey = intent.getStringExtra(EXTRA_OCCURRENCE_KEY)
                val title = intent.getStringExtra(EXTRA_TASK_TITLE) ?: getString(R.string.focus_default_title)
                val subject = intent.getStringExtra(EXTRA_SUBJECT) ?: "General"
                val minutes = intent.getIntExtra(EXTRA_MINUTES, 25).coerceAtLeast(1)
                startTimer(taskId, itemId, occurrenceKey, title, subject, minutes * 60)
            }
            ACTION_START_POMODORO -> {
                val taskId = intent.getIntExtra(EXTRA_TASK_ID, -1).takeIf { it >= 0 }
                val itemId = intent.getStringExtra(EXTRA_ITEM_ID)
                val occurrenceKey = intent.getStringExtra(EXTRA_OCCURRENCE_KEY)
                val title = intent.getStringExtra(EXTRA_TASK_TITLE) ?: "پومودورو"
                val subject = intent.getStringExtra(EXTRA_SUBJECT) ?: "General"
                val workMin = intent.getIntExtra(EXTRA_WORK_MIN, 25).coerceIn(5, 120)
                val shortMin = intent.getIntExtra(EXTRA_SHORT_BREAK_MIN, 5).coerceIn(1, 45)
                val longMin = intent.getIntExtra(EXTRA_LONG_BREAK_MIN, 15).coerceIn(5, 60)
                val rounds = intent.getIntExtra(EXTRA_TOTAL_ROUNDS, 4).coerceIn(2, 6)
                startPomodoro(taskId, itemId, occurrenceKey, title, subject, workMin, shortMin, longMin, rounds)
            }
            ACTION_SKIP_BREAK -> skipBreakToNextWork()
            ACTION_PAUSE_RESUME -> togglePause()
            ACTION_ADD_1_MIN -> addMinutes(1)
            ACTION_ADD_5_MIN -> addMinutes(5)
            ACTION_SYNC_AMBIENT -> syncAmbientWithSettings()
            ACTION_BOUNDARY_REACHED -> handleBoundaryReached()
            ACTION_DONE -> finishAndLog(playFinishBell = false)
            ACTION_STOP -> stopSelfCleanly()
        }
        return if (_timerState.value.isRunning) START_STICKY else START_NOT_STICKY
    }

    private fun restoreFromStore() {
        val snapshot = FocusTimerStore.load(this) ?: return
        val outcome = FocusSessionRecovery.evaluate(
            snapshot = snapshot,
            currentWallMs = System.currentTimeMillis(),
            currentElapsedMs = SystemClock.elapsedRealtime(),
            currentBootCount = FocusTimerStore.currentBootCount(this),
        )
        when (outcome) {
            FocusRecoveryOutcome.NoSession -> return
            is FocusRecoveryOutcome.ResumeRunning -> {
                val s = outcome.snapshot
                val phase = runCatching { PomodoroPhase.valueOf(s.pomodoroPhaseName) }.getOrDefault(PomodoroPhase.WORK)
                startedAtMs = s.startedAtWallMs
                revision = s.revision
                _timerState.value = TimerServiceState(
                    sessionId = s.sessionId,
                    isRunning = true,
                    isPaused = false,
                    taskId = s.taskId,
                    itemId = s.itemId,
                    occurrenceKey = s.occurrenceKey,
                    taskTitle = s.taskTitle,
                    subject = s.subject,
                    remainingSeconds = outcome.remainingSeconds,
                    totalSeconds = s.totalSeconds,
                    isPomodoroMode = s.isPomodoroMode,
                    pomodoroPhase = phase,
                    pomodoroRound = s.pomodoroRound,
                    pomodoroTotalRounds = s.pomodoroTotalRounds,
                    workMinutes = s.workMinutes,
                    shortBreakMinutes = s.shortBreakMinutes,
                    longBreakMinutes = s.longBreakMinutes,
                )
                resetTargetEndAndAlarm(outcome.remainingSeconds)
                promoteForeground()
                startTicker()
            }
            is FocusRecoveryOutcome.RestorePaused -> {
                val s = outcome.snapshot
                val phase = runCatching { PomodoroPhase.valueOf(s.pomodoroPhaseName) }.getOrDefault(PomodoroPhase.WORK)
                startedAtMs = s.startedAtWallMs
                revision = s.revision
                _timerState.value = TimerServiceState(
                    sessionId = s.sessionId,
                    isRunning = true,
                    isPaused = true,
                    taskId = s.taskId,
                    itemId = s.itemId,
                    occurrenceKey = s.occurrenceKey,
                    taskTitle = s.taskTitle,
                    subject = s.subject,
                    remainingSeconds = outcome.remainingSeconds,
                    totalSeconds = s.totalSeconds,
                    isPomodoroMode = s.isPomodoroMode,
                    pomodoroPhase = phase,
                    pomodoroRound = s.pomodoroRound,
                    pomodoroTotalRounds = s.pomodoroTotalRounds,
                    workMinutes = s.workMinutes,
                    shortBreakMinutes = s.shortBreakMinutes,
                    longBreakMinutes = s.longBreakMinutes,
                )
                promoteForeground()
            }
            is FocusRecoveryOutcome.CompleteElapsed -> {
                val s = outcome.snapshot
                FocusTimerStore.clear(this)
                if (loggedSessionKeys.add(outcome.sessionLogId) && outcome.isWorkPhase) {
                    scope.launch {
                        val settings = prefs.settings.first()
                        if (settings.soundEffectsEnabled) audio.playFocusFinish(settings.finishBellStyle)
                        repository.logStudySession(
                            StudySession(
                                id = outcome.sessionLogId,
                                taskId = s.taskId,
                                subject = s.subject,
                                localDate = LocalDate.now().toString(),
                                durationMinutes = outcome.completedDurationMinutes,
                                startedAt = s.startedAtWallMs.takeIf { it > 0L }
                                    ?: (outcome.endedAtWallMs - outcome.completedDurationMinutes * 60_000L),
                                endedAt = outcome.endedAtWallMs,
                                updatedAt = outcome.endedAtWallMs,
                                itemId = s.itemId,
                            )
                        )
                    }
                }
                stopSelfCleanly()
            }
            is FocusRecoveryOutcome.RequiresUserRecovery -> {
                // Keep snapshot durable until user explicitly continues/discards;
                // never silently fabricate elapsed time after reboot or clock anomaly.
                _pendingRecovery.value = outcome.snapshot
                stopSelf()
            }
        }
    }

    private fun persistCurrentState() {
        val cur = _timerState.value
        val sid = cur.sessionId ?: return
        if (!cur.isRunning) return
        revision += 1L
        val nowWall = System.currentTimeMillis()
        FocusTimerStore.save(
            this,
            FocusSessionSnapshot(
                sessionId = sid,
                taskId = cur.taskId,
                itemId = cur.itemId,
                occurrenceKey = cur.occurrenceKey,
                taskTitle = cur.taskTitle,
                subject = cur.subject,
                isPaused = cur.isPaused,
                isPomodoroMode = cur.isPomodoroMode,
                pomodoroPhaseName = cur.pomodoroPhase.name,
                pomodoroRound = cur.pomodoroRound,
                pomodoroTotalRounds = cur.pomodoroTotalRounds,
                workMinutes = cur.workMinutes,
                shortBreakMinutes = cur.shortBreakMinutes,
                longBreakMinutes = cur.longBreakMinutes,
                totalSeconds = cur.totalSeconds,
                remainingSecondsAtSave = cur.remainingSeconds,
                startedAtWallMs = startedAtMs.takeIf { it > 0L } ?: nowWall,
                segmentStartElapsedMs = SystemClock.elapsedRealtime(),
                segmentStartWallMs = nowWall,
                bootCount = FocusTimerStore.currentBootCount(this),
                revision = revision,
            ),
        )
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        if (_timerState.value.isRunning) {
            updateNotification()
        }
    }

    private fun startTimer(
        taskId: Int?,
        itemId: String?,
        occurrenceKey: String?,
        title: String,
        subject: String,
        totalSec: Int,
    ) {
        startedAtMs = System.currentTimeMillis()
        _timerState.value = TimerServiceState(
            sessionId = UUID.randomUUID().toString(),
            isRunning = true,
            isPaused = false,
            taskId = taskId,
            itemId = itemId,
            occurrenceKey = occurrenceKey,
            taskTitle = title,
            subject = subject,
            remainingSeconds = totalSec,
            totalSeconds = totalSec,
        )
        persistCurrentState()
        resetTargetEndAndAlarm(totalSec)
        promoteForeground()
        startTicker()
        scope.launch {
            val s = prefs.settings.first()
            if (s.soundEffectsEnabled) audio.playFocusStart()
            audio.startAmbient(s.ambientNoiseMode)
        }
    }

    private fun startPomodoro(
        taskId: Int?,
        itemId: String?,
        occurrenceKey: String?,
        title: String,
        subject: String,
        workMin: Int,
        shortMin: Int,
        longMin: Int,
        totalRounds: Int,
    ) {
        startedAtMs = System.currentTimeMillis()
        val workSec = workMin * 60
        _timerState.value = TimerServiceState(
            sessionId = UUID.randomUUID().toString(),
            isRunning = true,
            isPaused = false,
            taskId = taskId,
            itemId = itemId,
            occurrenceKey = occurrenceKey,
            taskTitle = title,
            subject = subject,
            remainingSeconds = workSec,
            totalSeconds = workSec,
            isPomodoroMode = true,
            pomodoroPhase = PomodoroPhase.WORK,
            pomodoroRound = 1,
            pomodoroTotalRounds = totalRounds,
            workMinutes = workMin,
            shortBreakMinutes = shortMin,
            longBreakMinutes = longMin,
        )
        persistCurrentState()
        resetTargetEndAndAlarm(workSec)
        promoteForeground()
        startTicker()
        scope.launch {
            val s = prefs.settings.first()
            if (s.soundEffectsEnabled) audio.playFocusStart()
            audio.startAmbient(s.ambientNoiseMode)
        }
    }

    private fun skipBreakToNextWork() {
        val cur = _timerState.value
        if (!cur.isRunning || !cur.isPomodoroMode || cur.pomodoroPhase == PomodoroPhase.WORK) return
        val nextRound = if (cur.pomodoroPhase == PomodoroPhase.LONG_BREAK) 1 else cur.pomodoroRound + 1
        startedAtMs = System.currentTimeMillis()
        val workSec = cur.workMinutes * 60
        _timerState.value = cur.copy(
            isPaused = false,
            pomodoroPhase = PomodoroPhase.WORK,
            pomodoroRound = nextRound,
            remainingSeconds = workSec,
            totalSeconds = workSec,
        )
        resetTargetEndAndAlarm(workSec)
        persistCurrentState()
        startTicker()
        updateNotification()
        scope.launch {
            val s = prefs.settings.first()
            if (s.soundEffectsEnabled) audio.playFocusStart()
            audio.startAmbient(s.ambientNoiseMode)
        }
    }

    private fun advancePomodoroPhase() {
        val cur = _timerState.value
        if (!cur.isRunning || !cur.isPomodoroMode) return
        val now = System.currentTimeMillis()

        if (cur.pomodoroPhase == PomodoroPhase.WORK) {
            val nextPhase = if (cur.pomodoroRound >= cur.pomodoroTotalRounds) {
                PomodoroPhase.LONG_BREAK
            } else {
                PomodoroPhase.SHORT_BREAK
            }
            val breakSec = (if (nextPhase == PomodoroPhase.LONG_BREAK) cur.longBreakMinutes else cur.shortBreakMinutes) * 60
            audio.pauseAmbient()
            _timerState.value = cur.copy(
                isPaused = false,
                pomodoroPhase = nextPhase,
                remainingSeconds = breakSec,
                totalSeconds = breakSec,
            )
            resetTargetEndAndAlarm(breakSec)
            persistCurrentState()
            updateNotification()
            startTicker()
            val logId = FocusSessionRecovery.deterministicLogId(
                sessionId = cur.sessionId ?: UUID.randomUUID().toString(),
                isPomodoroMode = true,
                pomodoroRound = cur.pomodoroRound,
                pomodoroPhaseName = cur.pomodoroPhase.name,
            )
            if (loggedSessionKeys.add(logId)) {
                scope.launch {
                    val s = prefs.settings.first()
                    if (s.soundEffectsEnabled) audio.playFocusFinish(s.finishBellStyle)
                    repository.logStudySession(
                        StudySession(
                            id = logId,
                            taskId = cur.taskId,
                            subject = cur.subject,
                            localDate = LocalDate.now().toString(),
                            durationMinutes = cur.workMinutes.coerceAtLeast(1),
                            startedAt = startedAtMs.takeIf { it > 0L } ?: (now - cur.workMinutes * 60_000L),
                            endedAt = now,
                            updatedAt = now,
                            itemId = cur.itemId,
                        )
                    )
                }
            }
        } else {
            val nextRound = if (cur.pomodoroPhase == PomodoroPhase.LONG_BREAK) 1 else cur.pomodoroRound + 1
            startedAtMs = now
            val workSec = cur.workMinutes * 60
            _timerState.value = cur.copy(
                isPaused = false,
                pomodoroPhase = PomodoroPhase.WORK,
                pomodoroRound = nextRound,
                remainingSeconds = workSec,
                totalSeconds = workSec,
            )
            resetTargetEndAndAlarm(workSec)
            persistCurrentState()
            updateNotification()
            startTicker()
            scope.launch {
                val s = prefs.settings.first()
                if (s.soundEffectsEnabled) audio.playFocusStart()
                audio.startAmbient(s.ambientNoiseMode)
            }
        }
    }

    private fun togglePause() {
        val cur = _timerState.value
        if (!cur.isRunning) return
        val nextPaused = !cur.isPaused
        _timerState.value = cur.copy(isPaused = nextPaused)
        if (nextPaused) {
            tickJob?.cancel()
            cancelBoundaryAlarm()
            audio.pauseAmbient()
        } else {
            resetTargetEndAndAlarm(cur.remainingSeconds)
            startTicker()
            syncAmbientWithSettings()
        }
        persistCurrentState()
        updateNotification()
    }

    private fun syncAmbientWithSettings() {
        val cur = _timerState.value
        val inBreak = cur.isPomodoroMode && cur.pomodoroPhase != PomodoroPhase.WORK
        if (!cur.isRunning || cur.isPaused || inBreak) {
            audio.pauseAmbient()
            return
        }
        scope.launch {
            val mode = prefs.settings.first().ambientNoiseMode
            audio.startAmbient(mode)
        }
    }

    private fun addMinutes(mins: Int) {
        val cur = _timerState.value
        if (!cur.isRunning) return
        val addSec = mins * 60
        val nextRemaining = cur.remainingSeconds + addSec
        _timerState.value = cur.copy(
            remainingSeconds = nextRemaining,
            totalSeconds = cur.totalSeconds + addSec,
        )
        if (!cur.isPaused) resetTargetEndAndAlarm(nextRemaining)
        persistCurrentState()
        updateNotification()
    }

    private fun handleBoundaryReached() {
        val cur = _timerState.value
        if (!cur.isRunning || cur.isPaused) return
        if (SystemClock.elapsedRealtime() + 1200L < targetEndElapsedMs) return
        if (cur.isPomodoroMode) {
            advancePomodoroPhase()
        } else {
            _timerState.value = cur.copy(remainingSeconds = 0)
            finishAndLog(playFinishBell = true)
        }
    }

    private fun resetTargetEndAndAlarm(seconds: Int) {
        val safeSec = seconds.coerceAtLeast(1)
        targetEndElapsedMs = SystemClock.elapsedRealtime() + safeSec * 1000L
        val am = getSystemService(AlarmManager::class.java) ?: return
        val pi = boundaryAlarmPendingIntent()
        val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()
        runCatching {
            if (canExact) {
                am.setExactAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, targetEndElapsedMs, pi)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, targetEndElapsedMs, pi)
            }
        }
    }

    private fun cancelBoundaryAlarm() {
        val am = getSystemService(AlarmManager::class.java) ?: return
        runCatching { am.cancel(boundaryAlarmPendingIntent()) }
    }

    private fun boundaryAlarmPendingIntent(): PendingIntent {
        val intent = Intent(this, FocusAlarmReceiver::class.java)
            .setAction(FocusAlarmReceiver.ACTION_TIMER_BOUNDARY)
            .apply {
                _timerState.value.sessionId?.let { putExtra(EXTRA_SESSION_ID, it) }
            }
        return PendingIntent.getBroadcast(
            this,
            ALARM_REQ_CODE,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    private fun finishAndLog(playFinishBell: Boolean = false) {
        val cur = _timerState.value
        if (!cur.isRunning) {
            stopSelfCleanly()
            return
        }
        val sid = cur.sessionId ?: UUID.randomUUID().toString()
        val logId = FocusSessionRecovery.deterministicLogId(
            sessionId = sid,
            isPomodoroMode = cur.isPomodoroMode,
            pomodoroRound = cur.pomodoroRound,
            pomodoroPhaseName = cur.pomodoroPhase.name,
        )
        tickJob?.cancel()
        cancelBoundaryAlarm()
        FocusTimerStore.clear(this)
        _timerState.value = TimerServiceState()
        val elapsedMin = ((cur.totalSeconds - cur.remainingSeconds).coerceAtLeast(60)) / 60
        val now = System.currentTimeMillis()
        audio.stopAmbient()
        scope.launch {
            val inWork = !cur.isPomodoroMode || cur.pomodoroPhase == PomodoroPhase.WORK
            if (inWork && loggedSessionKeys.add(logId)) {
                val s = prefs.settings.first()
                if (playFinishBell && s.soundEffectsEnabled) {
                    audio.playFocusFinish(s.finishBellStyle)
                }
                repository.logStudySession(
                    StudySession(
                        id = logId,
                        taskId = cur.taskId,
                        subject = cur.subject,
                        localDate = LocalDate.now().toString(),
                        durationMinutes = elapsedMin,
                        startedAt = startedAtMs.takeIf { it > 0L } ?: (now - elapsedMin * 60_000L),
                        endedAt = now,
                        updatedAt = now,
                        itemId = cur.itemId,
                    )
                )
            }
            stopSelfCleanly()
        }
    }

    private fun startTicker() {
        tickJob?.cancel()
        tickJob = scope.launch {
            while (true) {
                delay(1_000L)
                val cur = _timerState.value
                if (!cur.isRunning || cur.isPaused) break
                val next = ((targetEndElapsedMs - SystemClock.elapsedRealtime() + 999L) / 1000L)
                    .toInt()
                    .coerceAtLeast(0)
                if (next <= 0) {
                    if (cur.isPomodoroMode) {
                        advancePomodoroPhase()
                    } else {
                        _timerState.value = cur.copy(remainingSeconds = 0)
                        finishAndLog(playFinishBell = true)
                    }
                    break
                } else if (next != cur.remainingSeconds) {
                    _timerState.value = cur.copy(remainingSeconds = next)
                }
            }
        }
    }

    private fun promoteForeground() {
        val notif = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, notif)
        }
    }

    private fun updateNotification() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.notify(NOTIF_ID, buildNotification())
    }

    private fun buildNotification(): android.app.Notification {
        val cur = _timerState.value
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val pauseIntent = servicePendingIntent(1, ACTION_PAUSE_RESUME)
        val plus5Intent = servicePendingIntent(2, ACTION_ADD_5_MIN)
        val doneIntent = servicePendingIntent(3, ACTION_DONE)

        val phaseLine = when {
            cur.isPaused -> getString(R.string.focus_paused)
            cur.isPomodoroMode && cur.pomodoroPhase == PomodoroPhase.SHORT_BREAK -> "استراحت کوتاه · دور ${cur.pomodoroRound}/${cur.pomodoroTotalRounds}"
            cur.isPomodoroMode && cur.pomodoroPhase == PomodoroPhase.LONG_BREAK -> "استراحت بلند"
            cur.isPomodoroMode -> "پومودورو دور ${cur.pomodoroRound}/${cur.pomodoroTotalRounds}"
            else -> cur.subject
        }

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_pulse_notif)
            .setContentTitle(cur.taskTitle.ifBlank { getString(R.string.focus_default_title) })
            .setContentText(phaseLine)
            .setContentIntent(openIntent)
            .setOngoing(true)
            .setAutoCancel(false)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .addAction(0, getString(if (cur.isPaused) R.string.action_resume else R.string.action_pause), pauseIntent)
            .addAction(0, getString(R.string.action_add_5_min), plus5Intent)
            .addAction(0, getString(R.string.action_done), doneIntent)

        if (!cur.isPaused) {
            builder
                .setWhen(System.currentTimeMillis() + cur.remainingSeconds * 1000L)
                .setUsesChronometer(true)
                .setChronometerCountDown(true)
        }
        return builder.build()
    }

    private fun servicePendingIntent(reqCode: Int, action: String): PendingIntent {
        val intent = Intent(this, FocusTimerService::class.java)
            .setAction(action)
            .apply {
                _timerState.value.sessionId?.let { putExtra(EXTRA_SESSION_ID, it) }
            }
        return PendingIntent.getService(
            this,
            reqCode,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    private fun ensureChannel() {
        val nm = getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            val ch = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.channel_focus_timer),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
            }
            nm.createNotificationChannel(ch)
        }
    }

    private fun stopSelfCleanly() {
        tickJob?.cancel()
        cancelBoundaryAlarm()
        audio.stopAmbient()
        FocusTimerStore.clear(this)
        _timerState.value = TimerServiceState()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        tickJob?.cancel()
        cancelBoundaryAlarm()
        if (noisyRegistered) {
            runCatching { unregisterReceiver(noisyReceiver) }
            noisyRegistered = false
        }
        audio.stopAmbient()
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "pulse_focus_timer_v2"
        private const val NOTIF_ID = 1001
        private const val ALARM_REQ_CODE = 1002

        const val ACTION_START = "com.pulse.action.START_TIMER"
        const val ACTION_START_POMODORO = "com.pulse.action.START_POMODORO"
        const val ACTION_SKIP_BREAK = "com.pulse.action.SKIP_BREAK"
        const val ACTION_PAUSE_RESUME = "com.pulse.action.PAUSE_RESUME"
        const val ACTION_ADD_1_MIN = "com.pulse.action.ADD_1_MIN"
        const val ACTION_ADD_5_MIN = "com.pulse.action.ADD_5_MIN"
        const val ACTION_SYNC_AMBIENT = "com.pulse.action.SYNC_AMBIENT"
        const val ACTION_BOUNDARY_REACHED = "com.pulse.action.BOUNDARY_REACHED"
        const val ACTION_DONE = "com.pulse.action.DONE"
        const val ACTION_STOP = "com.pulse.action.STOP"

        const val EXTRA_TASK_ID = "task_id"
        const val EXTRA_SESSION_ID = "session_id"
        const val EXTRA_ITEM_ID = "item_id"
        const val EXTRA_OCCURRENCE_KEY = "occurrence_key"
        const val EXTRA_TASK_TITLE = "task_title"
        const val EXTRA_SUBJECT = "subject"
        const val EXTRA_MINUTES = "minutes"
        const val EXTRA_WORK_MIN = "work_min"
        const val EXTRA_SHORT_BREAK_MIN = "short_break_min"
        const val EXTRA_LONG_BREAK_MIN = "long_break_min"
        const val EXTRA_TOTAL_ROUNDS = "total_rounds"

        private val _timerState = MutableStateFlow(TimerServiceState())
        val timerState: StateFlow<TimerServiceState> = _timerState.asStateFlow()

        private val _pendingRecovery = MutableStateFlow<FocusSessionSnapshot?>(null)
        val pendingRecovery: StateFlow<FocusSessionSnapshot?> = _pendingRecovery.asStateFlow()

        fun resumeRecovery(context: Context) {
            val s = _pendingRecovery.value ?: FocusTimerStore.load(context) ?: return
            _pendingRecovery.value = null
            val remainingMin = (s.remainingSecondsAtSave / 60).coerceAtLeast(1)
            FocusTimerStore.clear(context)
            start(
                context = context,
                taskId = s.taskId,
                title = s.taskTitle,
                subject = s.subject,
                minutes = remainingMin,
                itemId = s.itemId,
                occurrenceKey = s.occurrenceKey,
            )
        }

        fun dismissRecovery(context: Context) {
            _pendingRecovery.value = null
            FocusTimerStore.clear(context)
        }

        fun start(
            context: Context,
            taskId: Int?,
            title: String,
            subject: String,
            minutes: Int,
            itemId: String? = null,
            occurrenceKey: String? = null,
        ) {
            val intent = Intent(context, FocusTimerService::class.java).apply {
                action = ACTION_START
                if (taskId != null) putExtra(EXTRA_TASK_ID, taskId)
                if (itemId != null) putExtra(EXTRA_ITEM_ID, itemId)
                if (occurrenceKey != null) putExtra(EXTRA_OCCURRENCE_KEY, occurrenceKey)
                putExtra(EXTRA_TASK_TITLE, title)
                putExtra(EXTRA_SUBJECT, subject)
                putExtra(EXTRA_MINUTES, minutes)
            }
            context.startForegroundService(intent)
        }

        fun startPomodoro(
            context: Context,
            taskId: Int?,
            title: String,
            subject: String,
            workMinutes: Int = 25,
            shortBreakMinutes: Int = 5,
            longBreakMinutes: Int = 15,
            totalRounds: Int = 4,
            itemId: String? = null,
            occurrenceKey: String? = null,
        ) {
            val intent = Intent(context, FocusTimerService::class.java).apply {
                action = ACTION_START_POMODORO
                if (taskId != null) putExtra(EXTRA_TASK_ID, taskId)
                if (itemId != null) putExtra(EXTRA_ITEM_ID, itemId)
                if (occurrenceKey != null) putExtra(EXTRA_OCCURRENCE_KEY, occurrenceKey)
                putExtra(EXTRA_TASK_TITLE, title)
                putExtra(EXTRA_SUBJECT, subject)
                putExtra(EXTRA_WORK_MIN, workMinutes)
                putExtra(EXTRA_SHORT_BREAK_MIN, shortBreakMinutes)
                putExtra(EXTRA_LONG_BREAK_MIN, longBreakMinutes)
                putExtra(EXTRA_TOTAL_ROUNDS, totalRounds)
            }
            context.startForegroundService(intent)
        }

        fun skipBreak(context: Context) {
            if (_timerState.value.isRunning) {
                context.startService(Intent(context, FocusTimerService::class.java).setAction(ACTION_SKIP_BREAK))
            }
        }

        fun togglePause(context: Context) {
            context.startService(Intent(context, FocusTimerService::class.java).setAction(ACTION_PAUSE_RESUME))
        }

        fun add1Min(context: Context) {
            context.startService(Intent(context, FocusTimerService::class.java).setAction(ACTION_ADD_1_MIN))
        }

        fun add5Min(context: Context) {
            context.startService(Intent(context, FocusTimerService::class.java).setAction(ACTION_ADD_5_MIN))
        }

        fun syncAmbient(context: Context) {
            if (_timerState.value.isRunning) {
                context.startService(Intent(context, FocusTimerService::class.java).setAction(ACTION_SYNC_AMBIENT))
            }
        }

        fun finish(context: Context) {
            context.startService(Intent(context, FocusTimerService::class.java).setAction(ACTION_DONE))
        }

        fun stop(context: Context) {
            val wasRunning = _timerState.value.isRunning || FocusTimerStore.load(context) != null
            FocusTimerStore.clear(context)
            _timerState.value = TimerServiceState()
            if (wasRunning) {
                runCatching {
                    context.startService(Intent(context, FocusTimerService::class.java).setAction(ACTION_STOP))
                }
            }
        }
    }
}
