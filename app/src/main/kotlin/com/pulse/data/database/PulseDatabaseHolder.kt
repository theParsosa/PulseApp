package com.pulse.data.database

import android.content.Context
import androidx.room.Room
import com.pulse.data.demo.DemoDataSeeder
import com.pulse.data.preferences.PulsePreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class PulseDatabaseHolder(
    private val context: Context,
    private val prefs: PulsePreferences,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val realDb: PulseDatabase by lazy {
        Room.databaseBuilder(context, PulseDatabase::class.java, "pulse.db")
            .addMigrations(PulseMigrations.MIGRATION_1_2, PulseMigrations.MIGRATION_2_3)
            .build()
    }

    val demoDb: PulseDatabase by lazy {
        Room.databaseBuilder(context, PulseDatabase::class.java, "pulse_demo.db")
            .addMigrations(PulseMigrations.MIGRATION_1_2, PulseMigrations.MIGRATION_2_3)
            .build()
    }

    private val _activeDb = MutableStateFlow(realDb)
    val activeDbFlow: StateFlow<PulseDatabase> = _activeDb.asStateFlow()

    val currentDb: PulseDatabase
        get() = _activeDb.value

    init {
        scope.launch {
            prefs.settings
                .map { it.isDemoMode }
                .distinctUntilChanged()
                .collect { isDemo ->
                    if (isDemo) {
                        DemoDataSeeder.seedIfEmpty(demoDb)
                        _activeDb.value = demoDb
                    } else {
                        _activeDb.value = realDb
                    }
                }
        }
    }

    suspend fun setDemoMode(enabled: Boolean) {
        if (enabled) {
            kotlinx.coroutines.withContext(Dispatchers.IO) {
                DemoDataSeeder.seedIfEmpty(demoDb)
            }
            _activeDb.value = demoDb
        } else {
            _activeDb.value = realDb
        }
        prefs.setDemoMode(enabled)
    }
}
