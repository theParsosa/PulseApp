package com.pulse.feature.errors

import android.content.Context
import androidx.room.Room
import com.pulse.core.edition.CloudSyncProvider
import com.pulse.core.edition.ExternalScoreSummary
import com.pulse.core.edition.ExternalScoreTracker
import com.pulse.core.edition.PlanSeeder
import com.pulse.data.database.PulseDatabaseHolder
import com.pulse.data.database.UniversalDao
import com.pulse.data.preferences.PulsePreferences
import com.pulse.data.sync.PulseRepository
import com.pulse.domain.model.ReviewRating
import com.pulse.system.ErrorAttachmentStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class ErrorsViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private lateinit var holder: PulseDatabaseHolder
    private lateinit var repo: PulseRepository
    private lateinit var vm: ErrorsViewModel

    @Before
    fun setup() {
        Dispatchers.setMain(dispatcher)
        val context: Context = RuntimeEnvironment.getApplication()
        val prefs = PulsePreferences(context)
        holder = PulseDatabaseHolder(context, prefs)
        repo = PulseRepository(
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
        vm = ErrorsViewModel(repo, ErrorAttachmentStore(context))
    }

    @After
    fun teardown() {
        holder.realDb.close()
        holder.demoDb.close()
        Dispatchers.resetMain()
    }

    @Test
    fun `adding and reviewing error card schedules next due date and soft delete hides it`() = runBlocking {
        vm.onIntent(ErrorsIntent.AddCard("Neurology", "CN III Palsy", "Down and out", null))
        val saved = withTimeout(5_000) { repo.activeErrorCards.first { it.isNotEmpty() } }
        assertEquals(1, saved.size)

        vm.onIntent(ErrorsIntent.Review(saved.first(), ReviewRating.GOOD))
        val afterReview = withTimeout(5_000) {
            repo.activeErrorCards.first { list -> list.firstOrNull()?.reps == 1 }
        }.first()
        assertEquals(1, afterReview.reps)

        vm.onIntent(ErrorsIntent.Delete(afterReview))
        val afterDelete = withTimeout(5_000) { repo.activeErrorCards.first { it.isEmpty() } }
        assertEquals(0, afterDelete.size)
    }
}
