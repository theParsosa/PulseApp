package com.pulse.system

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Process
import android.provider.Settings
import com.pulse.domain.engine.RawUsageEvent
import com.pulse.domain.engine.UsageEventReducer
import com.pulse.domain.engine.UsageEventType
import com.pulse.domain.model.DistractionSummary
import java.time.LocalDate
import java.time.ZoneId

class DistractionTracker(private val context: Context) {
    private val defaultDistractorNames = mapOf(
        "com.instagram.android" to "Instagram",
        "org.telegram.messenger" to "Telegram",
        "com.google.android.youtube" to "YouTube",
        "com.zhiliaoapp.musically" to "TikTok",
        "com.twitter.android" to "X (Twitter)",
    )
    private val defaultDistractors = defaultDistractorNames.keys

    fun hasUsageAccess(): Boolean {
        val appOps = context.getSystemService(AppOpsManager::class.java)
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName,
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName,
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun openUsageAccessSettings() {
        val intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun queryTodaySummary(
        today: LocalDate = LocalDate.now(),
        monitoredPackages: Set<String> = defaultDistractors,
    ): DistractionSummary {
        if (!hasUsageAccess() || monitoredPackages.isEmpty()) {
            return DistractionSummary(today.toString(), 0, emptyList())
        }
        val zone = ZoneId.systemDefault()
        val startMs = today.atStartOfDay(zone).toInstant().toEpochMilli()
        val endMs = System.currentTimeMillis()
        val usm = context.getSystemService(UsageStatsManager::class.java)
        val usageEvents = usm.queryEvents(startMs, endMs)
        val pm = context.packageManager

        val rawList = mutableListOf<RawUsageEvent>()
        val event = UsageEvents.Event()
        while (usageEvents.hasNextEvent()) {
            usageEvents.getNextEvent(event)
            val mappedType = when (event.eventType) {
                UsageEvents.Event.ACTIVITY_RESUMED -> UsageEventType.RESUMED
                UsageEvents.Event.ACTIVITY_PAUSED -> UsageEventType.PAUSED
                UsageEvents.Event.ACTIVITY_STOPPED -> UsageEventType.STOPPED
                else -> null
            } ?: continue
            val pkg = event.packageName ?: continue
            if (pkg !in monitoredPackages) continue
            val label = runCatching {
                pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
            }.getOrNull()?.takeIf { it.isNotBlank() && it != pkg }
                ?: defaultDistractorNames[pkg]
                ?: pkg.substringAfterLast('.').replaceFirstChar { it.uppercase() }
            rawList += RawUsageEvent(pkg, label, mappedType, event.timeStamp)
        }

        return UsageEventReducer.summarize(
            localDate = today.toString(),
            events = rawList,
            distractedPackages = monitoredPackages,
            windowStartMs = startMs,
            windowEndMs = endMs,
        )
    }
}
