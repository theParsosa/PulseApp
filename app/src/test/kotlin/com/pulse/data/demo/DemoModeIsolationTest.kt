package com.pulse.data.demo

import android.content.Context
import com.pulse.core.edition.CloudSyncProvider
import com.pulse.core.edition.ExternalScoreSummary
import com.pulse.core.edition.ExternalScoreTracker
import com.pulse.core.edition.PlanSeeder
import com.pulse.data.database.PulseDatabaseHolder
import com.pulse.data.database.UniversalDao
import com.pulse.data.preferences.PulsePreferences
import com.pulse.data.sync.PulseRepository
import com.pulse.domain.model.StudyItem
import com.pulse.domain.model.Subject
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class DemoModeIsolationTest {
    private lateinit var holder: PulseDatabaseHolder
    private lateinit var repo: PulseRepository

    @Before
    fun setup() {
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
    }

    @After
    fun teardown() {
        holder.realDb.close()
        holder.demoDb.close()
    }

    @Test
    fun `activating and editing in demo mode does not touch real database`() = runBlocking {
        repo.upsertSubject(Subject(id = "real-sub", name = "درس واقعی", updatedAt = 1000L))
        repo.upsertStudyItem(
            StudyItem(
                id = "real-item",
                subjectId = "real-sub",
                title = "تسک واقعی",
                scheduledDate = "2026-12-15",
                updatedAt = 1000L,
            ),
        )
        assertEquals(1, repo.studyItems.first().size)

        repo.setDemoMode(true)
        val demoItems = repo.studyItems.first()
        assertTrue(demoItems.size > 1)
        assertTrue(demoItems.none { it.id == "real-item" })

        // Add an item inside Demo Mode
        repo.upsertStudyItem(
            StudyItem(
                id = "demo-extra",
                subjectId = demoItems.first().subjectId,
                title = "تسک آزمایشی دمو",
                scheduledDate = "2026-12-15",
                updatedAt = 2000L,
            ),
        )

        // Exit Demo Mode -> real data intact and demo-extra is gone
        repo.setDemoMode(false)
        val backToReal = repo.studyItems.first()
        assertEquals(1, backToReal.size)
        assertEquals("real-item", backToReal.first().id)
    }
}
