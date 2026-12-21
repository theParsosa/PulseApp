package com.pulse.system

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Fires when AlarmManager reaches the exact end of a focus block or Pomodoro phase,
 * ensuring transitions happen reliably even under screen-off Doze.
 */
class FocusAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != ACTION_TIMER_BOUNDARY) return
        val hasActive = FocusTimerService.timerState.value.isRunning || FocusTimerStore.load(context) != null
        if (!hasActive) return
        val actionSessionId = intent.getStringExtra(FocusTimerService.EXTRA_SESSION_ID)
        val svc = Intent(context, FocusTimerService::class.java)
            .setAction(FocusTimerService.ACTION_BOUNDARY_REACHED)
            .apply {
                if (actionSessionId != null) putExtra(FocusTimerService.EXTRA_SESSION_ID, actionSessionId)
            }
        runCatching {
            if (FocusTimerService.timerState.value.isRunning) {
                context.startService(svc)
            } else {
                context.startForegroundService(svc)
            }
        }
    }

    companion object {
        const val ACTION_TIMER_BOUNDARY = "com.pulse.action.TIMER_BOUNDARY"
    }
}
