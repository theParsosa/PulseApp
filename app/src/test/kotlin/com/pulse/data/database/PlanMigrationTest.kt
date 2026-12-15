package com.pulse.data.database

import android.content.Context
import androidx.room.Room
import com.pulse.domain.model.ErrorCard
import com.pulse.domain.model.ItemCompletion
import com.pulse.domain.model.PlanDay
import com.pulse.domain.model.PlanManifest
import com.pulse.domain.model.PlanPhase
import com.pulse.domain.model.StudyTask
import com.pulse.domain.model.StudyTier
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class PlanMigrationTest {
    private lateinit var db: PulseDatabase

    @Before
    fun setup() {
        val context: Context = RuntimeEnvironment.getApplication()
        db = Room.inMemoryDatabaseBuilder(context, PulseDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun `atomic plan replacement preserves user item completions and error cards`() = runTest {
        val v1 = PlanManifest(
            version = 1,
            checksum = "v1",
            phases = listOf(PlanPhase("p1", "Neuro", 1, 18)),
            days = listOf(PlanDay(12, "2026-12-08", 100, "p1")),
            tasks = listOf(StudyTask(22, 12, "Neurology", "Imaging & Coma", 47, StudyTier.FLOOR)),
        )
        db.universalDao().replacePlanManifestAtomically(v1, now = 1000L)
        db.universalDao().upsertCompletion(
            ItemCompletionEntity(
                itemId = "plan_22",
                occurrenceDate = ItemCompletion.ONCE,
                done = true,
                actualMinutes = 47,
                completedAt = 2000L,
                updatedAt = 2000L,
            ),
        )
        db.userDao().upsertErrorCard(
            ErrorCard("err-1", "Neurology", "Stroke", "4.5h", dueDate = "2026-12-09", updatedAt = 2000L).toEntity(),
        )

        val v2 = PlanManifest(
            version = 2,
            checksum = "v2",
            phases = listOf(PlanPhase("p1", "Neuro", 1, 18)),
            days = listOf(PlanDay(13, "2026-12-09", 465, "p1")),
            tasks = listOf(
                StudyTask(22, 13, "Neurology", "Imaging & Coma (Updated)", 50, StudyTier.FLOOR),
                StudyTask(614, 13, "Neurology", "New Task", 25, StudyTier.TARGET),
            ),
        )
        db.universalDao().replacePlanManifestAtomically(v2, now = 3000L)

        val completions = db.universalDao().observeCompletions().first()
        val errors = db.userDao().observeActiveErrorCards().first()
        val items = db.universalDao().observeStudyItems().first()

        assertTrue(completions.any { it.itemId == "plan_22" && it.done })
        assertEquals(1, errors.size)
        assertEquals(listOf("plan_22", "plan_614"), items.map { it.id }.sorted())
    }
}
