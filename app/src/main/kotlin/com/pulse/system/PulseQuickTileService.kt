package com.pulse.system

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.pulse.R
import com.pulse.data.sync.PulseRepository
import com.pulse.domain.engine.UniversalPlanEngine
import com.pulse.domain.model.TaskPriority
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject
import java.time.LocalDate

class PulseQuickTileService : TileService() {
    private val repository: PulseRepository by inject()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onStartListening() {
        super.onStartListening()
        val active = FocusTimerService.timerState.value.isRunning
        qsTile?.apply {
            state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            label = getString(if (active) R.string.tile_active else R.string.tile_start)
            updateTile()
        }
    }

    override fun onClick() {
        super.onClick()
        if (FocusTimerService.timerState.value.isRunning) {
            FocusTimerService.togglePause(this)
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
            val next = dayView.scheduledItems
                .firstOrNull { !it.done && it.item.priority == TaskPriority.ESSENTIAL }
                ?: dayView.scheduledItems.firstOrNull { !it.done }
            FocusTimerService.start(
                context = this@PulseQuickTileService,
                taskId = next?.item?.legacyTaskId,
                title = next?.item?.title ?: getString(R.string.tile_default_title),
                subject = next?.subject?.name ?: "تمرکز",
                minutes = next?.item?.estimatedMinutes?.coerceAtLeast(1) ?: 25,
                itemId = next?.item?.id,
                occurrenceKey = next?.occurrenceKey,
            )
            qsTile?.apply {
                state = Tile.STATE_ACTIVE
                label = getString(R.string.tile_active)
                updateTile()
            }
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
