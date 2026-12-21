package com.pulse.system

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.pulse.MainActivity
import com.pulse.R
import com.pulse.data.preferences.PulsePreferences
import com.pulse.data.sync.PulseRepository
import com.pulse.domain.text.toPersianDigits
import kotlinx.coroutines.flow.first
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import java.time.LocalDate
import java.util.concurrent.TimeUnit

class ReminderWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params), KoinComponent {

    private val repository: PulseRepository by inject()
    private val prefs: PulsePreferences by inject()

    override suspend fun doWork(): Result {
        val granted = ContextCompat.checkSelfPermission(
            applicationContext,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) return Result.success()

        // Respect optional Review Box toggle so disabled features never send reminders.
        if (!prefs.settings.first().reviewBoxEnabled) return Result.success()

        val todayIso = LocalDate.now().toString()
        val dueCount = repository.activeErrorCards.first().count { it.dueDate <= todayIso }
        if (dueCount > 0) {
            postNotification(
                title = applicationContext.getString(R.string.notif_review_title),
                body = applicationContext.getString(R.string.notif_review_body, dueCount.toPersianDigits()),
            )
        }
        return Result.success()
    }

    private fun postNotification(title: String, body: String) {
        val nm = applicationContext.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, applicationContext.getString(R.string.channel_reminders), NotificationManager.IMPORTANCE_DEFAULT)
            )
        }
        val pi = PendingIntent.getActivity(
            applicationContext,
            0,
            Intent(applicationContext, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notif = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_pulse_notif)
            .setContentTitle(title)
            .setContentText(body)
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()
        nm.notify(2001, notif)
    }

    companion object {
        private const val CHANNEL_ID = "pulse_reminders"
        private const val WORK_NAME = "pulse_daily_reminder"

        fun schedule(context: Context) {
            val req = PeriodicWorkRequestBuilder<ReminderWorker>(6, TimeUnit.HOURS).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                req,
            )
        }
    }
}
