package com.pulse.feature.analytics

import android.app.AppOpsManager
import android.content.Context
import android.os.Process
import androidx.room.Room
import com.pulse.core.edition.CloudSyncProvider
import com.pulse.core.edition.ExternalScoreSummary
import com.pulse.core.edition.ExternalScoreTracker
import com.pulse.core.edition.PlanSeeder
import com.pulse.data.database.PulseDatabaseHolder
import com.pulse.data.database.UniversalDao
import com.pulse.data.preferences.PulsePreferences
import com.pulse.data.sync.PulseRepository
import com.pulse.system.DistractionTracker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows

@RunWith(RobolectricTestRunner::class)
class AnalyticsViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private lateinit var holder: PulseDatabaseHolder
    private lateinit var vm: AnalyticsViewModel

    @Before
    fun setup() {
        Dispatchers.setMain(dispatcher)
        val context: Context = RuntimeEnvironment.getApplication()
        val appOps = context.getSystemService(AppOpsManager::class.java)
        Shadows.shadowOf(appOps).setMode(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            Process.myUid(),
            context.packageName,
            AppOpsManager.MODE_ERRORED,
        )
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
        vm = AnalyticsViewModel(repo, DistractionTracker(context), prefs)
    }

    @After
    fun teardown() {
        holder.realDb.close()
        holder.demoDb.close()
        Dispatchers.resetMain()
    }

    @Test
    fun `missing usage access defaults cleanly and manual mock entry persists`() = runBlocking {
        assertFalse(vm.state.value.hasUsagePermission)

        vm.onIntent(AnalyticsIntent.AddManualMock("Medofast #1", 72.5))
        val updated = withTimeout(5_000) {
            vm.state.first { it.mocks.isNotEmpty() }
        }
        assertEquals(1, updated.mocks.size)
        assertEquals("Medofast #1", updated.mocks.first().title)
    }
}
