package com.pulse.data.sync

/** G6: what the sync pipeline is doing right now (manual or background). */
sealed interface SyncPhase {
    data object Idle : SyncPhase
    data object Syncing : SyncPhase
    data class Failed(val message: String) : SyncPhase
}

data class SyncStatus(
    val phase: SyncPhase = SyncPhase.Idle,
    /** Epoch millis of the last successful push, 0 if never. */
    val lastSyncAt: Long = 0L,
    val isLoggedIn: Boolean = false,
)

/** Server may report seconds or millis; normalise to millis. */
internal fun normalizeEpochMs(value: Long): Long =
    if (value in 1 until 100_000_000_000L) value * 1000L else value
