package com.pulse.system

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.pulse.MainActivity
import com.pulse.R
import com.pulse.data.preferences.PulsePreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

class StudyReminderReceiver : BroadcastReceiver(), KoinComponent {
    private val prefs: PulsePreferences by inject()

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val s = prefs.settings.first()
                if (action == ACTION_DAILY_REMINDER && s.reminderEnabled) {
                    postStudyReminder(context)
                }
                StudyReminderScheduler.sync(
                    context = context,
                    enabled = s.reminderEnabled,
                    hour = s.reminderHour,
                    minute = s.reminderMinute,
                )
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun postStudyReminder(context: Context) {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) return

        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            nm.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    context.getString(R.string.channel_reminders),
                    NotificationManager.IMPORTANCE_DEFAULT,
                )
            )
        }
        val pi = PendingIntent.getActivity(
            context,
            1,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notif = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_pulse_notif)
            .setContentTitle("وقت شروع مطالعه امروزه")
            .setContentText("یک بلوک تمرکز یا پومودورو باز کن تا ریتم امروزت روشن بشه.")
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()
        nm.notify(NOTIF_ID, notif)
    }

    companion object {
        private const val CHANNEL_ID = "pulse_reminders"
        private const val NOTIF_ID = 2002
        const val ACTION_DAILY_REMINDER = "com.pulse.action.DAILY_STUDY_REMINDER"
    }
}
