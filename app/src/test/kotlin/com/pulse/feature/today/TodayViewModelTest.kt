package com.pulse.feature.today

import android.content.Context
import androidx.room.Room
import app.cash.turbine.test
import com.pulse.core.edition.CloudSyncProvider
import com.pulse.core.edition.ExternalScoreSummary
import com.pulse.core.edition.ExternalScoreTracker
import com.pulse.core.edition.PlanSeeder
import com.pulse.data.database.PulseDatabaseHolder
import com.pulse.data.database.UniversalDao
import com.pulse.data.preferences.PulsePreferences
import com.pulse.data.sync.PulseRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class TodayViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private lateinit var holder: PulseDatabaseHolder
    private lateinit var vm: TodayViewModel

    @Before
    fun setup() {
        Dispatchers.setMain(dispatcher)
        val context: Context = RuntimeEnvironment.getApplication()
        val prefs = PulsePreferences(context)
        holder = PulseDatabaseHolder(context, prefs)
        val repo = PulseRepository(
            context = context,
            dbHolder = holder,
            prefs = prefs,
            planSeeder = object : PlanSeeder {
                override suspend fun ensureSeededIfNeeded(dao: UniversalDao) = Unit
            },
            cloudSync = object : CloudSyncProvider {
                override val isSupported = false
                override suspend fun syncNow() = Result.success(Unit)
                override suspend fun login(baseUrl: String, password: String) = Result.success(Unit)
            },
            externalScoreTracker = object : ExternalScoreTracker {
                override val isEnabled = false
                override suspend fun fetchLatestSummary() = Result.success<ExternalScoreSummary?>(null)
            },
        )
        vm = TodayViewModel(context, repo)
    }

    @After
    fun teardown() {
        holder.realDb.close()
        holder.demoDb.close()
        Dispatchers.resetMain()
    }

    @Test
    fun `toggleFloorShield updates state flag`() = runBlocking {
        vm.onIntent(TodayIntent.ToggleFloorShield)
        val updated = withTimeout(5_000) {
            vm.state.first { it.floorShieldOnly }
        }
        assertTrue(updated.floorShieldOnly)
    }
}
