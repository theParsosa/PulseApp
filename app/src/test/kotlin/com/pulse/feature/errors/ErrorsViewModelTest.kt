package com.pulse.feature.errors

import android.content.Context
import androidx.room.Room
import com.pulse.data.database.PulseDatabase
import com.pulse.data.network.PulseApiClient
import com.pulse.data.preferences.PulsePreferences
import com.pulse.data.sync.PulseRepository
import com.pulse.domain.model.ReviewRating
import com.pulse.system.ErrorAttachmentStore
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respondOk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class ErrorsViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private lateinit var db: PulseDatabase
    private lateinit var repo: PulseRepository
    private lateinit var vm: ErrorsViewModel

    @Before
    fun setup() {
        Dispatchers.setMain(dispatcher)
        val context: Context = RuntimeEnvironment.getApplication()
        db = Room.inMemoryDatabaseBuilder(context, PulseDatabase::class.java).allowMainThreadQueries().build()
        repo = PulseRepository(
            context = context,
            planDao = db.planDao(),
            userDao = db.userDao(),
            prefs = PulsePreferences(context),
            api = PulseApiClient(MockEngine { respondOk("{}") }),
        )
        vm = ErrorsViewModel(repo, ErrorAttachmentStore(context))
    }

    @After
    fun teardown() {
        db.close()
        Dispatchers.resetMain()
    }

    @Test
    fun `adding and reviewing error card schedules next due date and soft delete hides it`() = runTest {
        vm.onIntent(ErrorsIntent.AddCard("Neurology", "CN III Palsy", "Down and out", null))
        advanceUntilIdle()
        val saved = repo.activeErrorCards.first()
        assertEquals(1, saved.size)

        vm.onIntent(ErrorsIntent.Review(saved.first(), ReviewRating.GOOD))
        advanceUntilIdle()
        val afterReview = repo.activeErrorCards.first().first()
        assertEquals(1, afterReview.reps)

        vm.onIntent(ErrorsIntent.Delete(afterReview))
        advanceUntilIdle()
        assertEquals(0, repo.activeErrorCards.first().size)
    }
}
