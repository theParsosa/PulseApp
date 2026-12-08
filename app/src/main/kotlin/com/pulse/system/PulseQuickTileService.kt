package com.pulse.system

import com.pulse.R
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.pulse.data.sync.PulseRepository
import com.pulse.domain.engine.DailyPlanEngine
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
            val manifest = repository.planManifest.first() ?: return@launch
            val progress = repository.taskProgressMap.first()
            val overrides = repository.dayOverridesMap.first()
            val dayView = DailyPlanEngine.computeDayView(
                targetDate = LocalDate.now(),
                manifest = manifest,
                progress = progress,
                overrides = overrides,
                floorShieldOnly = true,
            )
            val nextFloor = dayView.visibleTasks.firstOrNull { progress[it.id]?.completed != true }
            FocusTimerService.start(
                context = this@PulseQuickTileService,
                taskId = nextFloor?.id,
                title = nextFloor?.title ?: getString(R.string.tile_default_title),
                subject = nextFloor?.subject ?: "Focus",
                minutes = 25,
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
