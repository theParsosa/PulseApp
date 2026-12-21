package com.pulse.system

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.pulse.R
import com.pulse.data.sync.PulseRepository
import com.pulse.domain.engine.NextActionSelector
import com.pulse.domain.engine.UniversalPlanEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject
import java.time.LocalDate
import java.time.LocalTime

class PulseQuickTileService : TileService() {
    private val repository: PulseRepository by inject()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onStartListening() {
        super.onStartListening()
        syncTile()
    }

    private fun syncTile(forceActive: Boolean? = null, forcePaused: Boolean? = null) {
        val timer = FocusTimerService.timerState.value
        val active = forceActive ?: (timer.isRunning && !timer.isPaused)
        val paused = forcePaused ?: (timer.isRunning && timer.isPaused)
        qsTile?.apply {
            state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            label = getString(
                when {
                    active -> R.string.tile_active
                    paused -> R.string.tile_paused
                    else -> R.string.tile_start
                },
            )
            updateTile()
        }
    }

    override fun onClick() {
        super.onClick()
        val timer = FocusTimerService.timerState.value
        if (timer.isRunning) {
            FocusTimerService.togglePause(this)
            syncTile(forceActive = timer.isPaused, forcePaused = !timer.isPaused)
            return
        }
        scope.launch {
            val today = LocalDate.now()
            val items = repository.studyItems.first()
            val completions = repository.completionsMap.first()
            val subjects = repository.subjects.first().associateBy { it.id }
            val overrides = repository.dayOverridesMap.first()
            val dayView = UniversalPlanEngine.computeDaySnapshot(
                date = today,
                items = items,
                completions = completions,
                subjects = subjects,
                dayOverride = overrides[today.toString()],
            )
            val next = NextActionSelector.select(
                candidates = dayView.scheduledItems,
                selectedDate = today,
                today = today,
                nowTime = LocalTime.now(),
            ) ?: dayView.scheduledItems.firstOrNull { !it.done }
            FocusTimerService.start(
                context = this@PulseQuickTileService,
                taskId = next?.item?.legacyTaskId,
                title = next?.item?.title ?: getString(R.string.tile_default_title),
                subject = next?.subject?.name ?: "تمرکز",
                minutes = next?.item?.estimatedMinutes?.coerceAtLeast(1) ?: 25,
                itemId = next?.item?.id,
                occurrenceKey = next?.occurrenceKey,
            )
            syncTile(forceActive = true, forcePaused = false)
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
