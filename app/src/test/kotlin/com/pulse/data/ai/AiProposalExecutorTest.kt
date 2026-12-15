package com.pulse.data.ai

import android.content.Context
import com.pulse.data.database.PulseDatabaseHolder
import com.pulse.data.database.toEntity
import com.pulse.data.preferences.PulsePreferences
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
class AiProposalExecutorTest {
    private lateinit var holder: PulseDatabaseHolder
    private lateinit var executor: AiProposalExecutor

    @Before
    fun setup() {
        val context: Context = RuntimeEnvironment.getApplication()
        holder = PulseDatabaseHolder(context, PulsePreferences(context))
        executor = AiProposalExecutor(holder)
    }

    @After
    fun teardown() {
        holder.realDb.close()
        holder.demoDb.close()
    }

    @Test
    fun `executeApproved commits tasks flashcards reschedules and auto-creates missing subjects`() = runBlocking {
        val dao = holder.realDb.universalDao()
        dao.upsertSubject(Subject(id = "sub-1", name = "ریاضی", updatedAt = 1000L).toEntity())
        dao.upsertStudyItem(
            StudyItem(
                id = "old-1",
                subjectId = "sub-1",
                title = "تمرین قبلی",
                scheduledDate = "2026-12-10",
                updatedAt = 1000L,
            ).toEntity(),
        )

        val result = executor.executeApproved(
            approvedTasks = listOf(
                ProposedTask(title = "مشتق", subjectName = "ریاضی", estimatedMinutes = 35),
                ProposedTask(title = "لغت جدید", subjectName = "زبان", estimatedMinutes = 20),
            ),
            approvedFlashcards = listOf(
                ProposedFlashcard(subjectName = "زبان", question = "Abundant", answer = "فراوان"),
            ),
            approvedReschedules = listOf(
                ProposedReschedule(itemId = "old-1", newScheduledDate = "2026-12-16"),
            ),
        ).getOrThrow()

        assertEquals(2, result.createdTasksCount)
        assertEquals(1, result.createdFlashcardsCount)
        assertEquals(1, result.rescheduledCount)

        val subjects = dao.observeSubjects().first()
        assertEquals(2, subjects.size)
        assertTrue(subjects.any { it.name == "زبان" })

        val items = dao.observeStudyItems().first()
        assertEquals(3, items.size)
        assertEquals("2026-12-16", items.first { it.id == "old-1" }.scheduledDate)

        val cards = holder.realDb.userDao().observeActiveErrorCards().first()
        assertEquals(1, cards.size)
        assertEquals("Abundant", cards.first().question)
    }
}
