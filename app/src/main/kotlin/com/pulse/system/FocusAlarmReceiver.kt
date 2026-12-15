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
        if (!FocusTimerService.timerState.value.isRunning) return
        val svc = Intent(context, FocusTimerService::class.java).setAction(FocusTimerService.ACTION_BOUNDARY_REACHED)
        runCatching { context.startService(svc) }
    }

    companion object {
        const val ACTION_TIMER_BOUNDARY = "com.pulse.action.TIMER_BOUNDARY"
    }
}
