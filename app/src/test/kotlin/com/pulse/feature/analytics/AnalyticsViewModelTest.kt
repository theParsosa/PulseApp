package com.pulse.feature.analytics

import android.content.Context
import androidx.room.Room
import com.pulse.data.database.PulseDatabase
import com.pulse.data.network.PulseApiClient
import com.pulse.data.preferences.PulsePreferences
import com.pulse.data.sync.PulseRepository
import com.pulse.system.DistractionTracker
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respondOk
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

@RunWith(RobolectricTestRunner::class)
class AnalyticsViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private lateinit var db: PulseDatabase
    private lateinit var vm: AnalyticsViewModel

    @Before
    fun setup() {
        Dispatchers.setMain(dispatcher)
        val context: Context = RuntimeEnvironment.getApplication()
        db = Room.inMemoryDatabaseBuilder(context, PulseDatabase::class.java).allowMainThreadQueries().build()
        val repo = PulseRepository(
            context = context,
            planDao = db.planDao(),
            userDao = db.userDao(),
            prefs = PulsePreferences(context),
            api = PulseApiClient(MockEngine { respondOk("{}") }),
        )
        vm = AnalyticsViewModel(repo, DistractionTracker(context))
    }

    @After
    fun teardown() {
        db.close()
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
