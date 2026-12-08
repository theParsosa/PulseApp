package com.pulse.system

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.pulse.MainActivity
import com.pulse.R
import com.pulse.data.sync.PulseRepository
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
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject
import java.time.LocalDate
import java.util.UUID

data class TimerServiceState(
    val isRunning: Boolean = false,
    val isPaused: Boolean = false,
    val taskId: Int? = null,
    val taskTitle: String = "",
    val subject: String = "",
    val remainingSeconds: Int = 25 * 60,
    val totalSeconds: Int = 25 * 60,
)

class FocusTimerService : Service() {
    private val repository: PulseRepository by inject()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var tickJob: Job? = null
    private var startedAtMs: Long = 0L

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ensureChannel()
        when (intent?.action) {
            ACTION_START -> {
                val taskId = intent.getIntExtra(EXTRA_TASK_ID, -1).takeIf { it >= 0 }
                val title = intent.getStringExtra(EXTRA_TASK_TITLE) ?: getString(R.string.focus_default_title)
                val subject = intent.getStringExtra(EXTRA_SUBJECT) ?: "General"
                val minutes = intent.getIntExtra(EXTRA_MINUTES, 25).coerceAtLeast(1)
                startTimer(taskId, title, subject, minutes * 60)
            }
            ACTION_PAUSE_RESUME -> togglePause()
            ACTION_ADD_5_MIN -> addMinutes(5)
            ACTION_DONE -> finishAndLog()
            ACTION_STOP -> stopSelfCleanly()
        }
        return START_NOT_STICKY
    }

    private fun startTimer(taskId: Int?, title: String, subject: String, totalSec: Int) {
        startedAtMs = System.currentTimeMillis()
        _timerState.value = TimerServiceState(
            isRunning = true,
            isPaused = false,
            taskId = taskId,
            taskTitle = title,
            subject = subject,
            remainingSeconds = totalSec,
            totalSeconds = totalSec,
        )
        promoteForeground()
        startTicker()
    }

    private fun togglePause() {
        val cur = _timerState.value
        if (!cur.isRunning) return
        val nextPaused = !cur.isPaused
        _timerState.value = cur.copy(isPaused = nextPaused)
        if (nextPaused) tickJob?.cancel() else startTicker()
        updateNotification()
    }

    private fun addMinutes(mins: Int) {
        val cur = _timerState.value
        if (!cur.isRunning) return
        val addSec = mins * 60
        _timerState.value = cur.copy(
            remainingSeconds = cur.remainingSeconds + addSec,
            totalSeconds = cur.totalSeconds + addSec,
        )
        updateNotification()
    }

    private fun finishAndLog() {
        val cur = _timerState.value
        val elapsedMin = ((cur.totalSeconds - cur.remainingSeconds).coerceAtLeast(60)) / 60
        val now = System.currentTimeMillis()
        scope.launch {
            if (cur.isRunning) {
                repository.logStudySession(
                    StudySession(
                        id = UUID.randomUUID().toString(),
                        taskId = cur.taskId,
                        subject = cur.subject,
                        localDate = LocalDate.now().toString(),
                        durationMinutes = elapsedMin,
                        startedAt = startedAtMs.takeIf { it > 0L } ?: (now - elapsedMin * 60_000L),
                        endedAt = now,
                        updatedAt = now,
                    )
                )
                if (cur.taskId != null) {
                    repository.toggleTaskDone(cur.taskId, completed = true)
                }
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
                val next = cur.remainingSeconds - 1
                if (next <= 0) {
                    _timerState.value = cur.copy(remainingSeconds = 0)
                    finishAndLog()
                    break
                } else {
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

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_pulse_notif)
            .setContentTitle(cur.taskTitle)
            .setContentText(if (cur.isPaused) getString(R.string.focus_paused) else cur.subject)
            .setContentIntent(openIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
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
        val intent = Intent(this, FocusTimerService::class.java).setAction(action)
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
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, getString(R.string.channel_focus_timer), NotificationManager.IMPORTANCE_LOW)
            )
        }
    }

    private fun stopSelfCleanly() {
        tickJob?.cancel()
        _timerState.value = TimerServiceState()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        tickJob?.cancel()
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "pulse_focus_timer"
        private const val NOTIF_ID = 1001

        const val ACTION_START = "com.pulse.action.START_TIMER"
        const val ACTION_PAUSE_RESUME = "com.pulse.action.PAUSE_RESUME"
        const val ACTION_ADD_5_MIN = "com.pulse.action.ADD_5_MIN"
        const val ACTION_DONE = "com.pulse.action.DONE"
        const val ACTION_STOP = "com.pulse.action.STOP"

        const val EXTRA_TASK_ID = "task_id"
        const val EXTRA_TASK_TITLE = "task_title"
        const val EXTRA_SUBJECT = "subject"
        const val EXTRA_MINUTES = "minutes"

        private val _timerState = MutableStateFlow(TimerServiceState())
        val timerState: StateFlow<TimerServiceState> = _timerState.asStateFlow()

        fun start(context: Context, taskId: Int?, title: String, subject: String, minutes: Int) {
            val intent = Intent(context, FocusTimerService::class.java).apply {
                action = ACTION_START
                if (taskId != null) putExtra(EXTRA_TASK_ID, taskId)
                putExtra(EXTRA_TASK_TITLE, title)
                putExtra(EXTRA_SUBJECT, subject)
                putExtra(EXTRA_MINUTES, minutes)
            }
            context.startForegroundService(intent)
        }

        fun togglePause(context: Context) {
            context.startService(Intent(context, FocusTimerService::class.java).setAction(ACTION_PAUSE_RESUME))
        }

        fun add5Min(context: Context) {
            context.startService(Intent(context, FocusTimerService::class.java).setAction(ACTION_ADD_5_MIN))
        }

        fun finish(context: Context) {
            context.startService(Intent(context, FocusTimerService::class.java).setAction(ACTION_DONE))
        }

        fun stop(context: Context) {
            context.startService(Intent(context, FocusTimerService::class.java).setAction(ACTION_STOP))
        }
    }
}
