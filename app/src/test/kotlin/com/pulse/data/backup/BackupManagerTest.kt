package com.pulse.data.backup

import android.content.Context
import com.pulse.data.database.PulseDatabaseHolder
import com.pulse.data.database.toEntity
import com.pulse.data.preferences.PulsePreferences
import com.pulse.domain.model.ItemCompletion
import com.pulse.domain.model.StudyItem
import com.pulse.domain.model.Subject
import com.pulse.domain.model.TaskPriority
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

@RunWith(RobolectricTestRunner::class)
class BackupManagerTest {
    private lateinit var holder: PulseDatabaseHolder
    private lateinit var backupManager: BackupManager

    @Before
    fun setup() {
        val context: Context = RuntimeEnvironment.getApplication()
        holder = PulseDatabaseHolder(context, PulsePreferences(context))
        backupManager = BackupManager(holder)
    }

    @After
    fun teardown() {
        holder.realDb.close()
        holder.demoDb.close()
    }

    @Test
    fun `exportJson and importJson round-trip subjects items and completions`() = runBlocking {
        val dao = holder.realDb.universalDao()
        val subject = Subject(id = "sub-math", name = "ریاضی", updatedAt = 1000L)
        val item = StudyItem(
            id = "item-1",
            subjectId = "sub-math",
            title = "حل تمرین انتگرال",
            estimatedMinutes = 40,
            priority = TaskPriority.ESSENTIAL,
            scheduledDate = "2026-12-15",
            updatedAt = 1000L,
        )
        val completion = ItemCompletion(
            itemId = "item-1",
            occurrenceDate = ItemCompletion.ONCE,
            done = true,
            actualMinutes = 40,
            completedAt = 2000L,
            updatedAt = 2000L,
        )
        dao.upsertSubject(subject.toEntity())
        dao.upsertStudyItem(item.toEntity())
        dao.upsertCompletion(completion.toEntity())

        val out = ByteArrayOutputStream()
        val exported = backupManager.exportJson(out).getOrThrow()
        assertEquals(1, exported.subjectsCount)
        assertEquals(1, exported.itemsCount)

        // Wipe and restore via REPLACE_ALL
        withContext(Dispatchers.IO) { holder.realDb.clearAllTables() }
        assertEquals(0, dao.observeStudyItems().first().size)

        val restored = backupManager.importJson(
            ByteArrayInputStream(out.toByteArray()),
            RestoreMode.REPLACE_ALL,
        ).getOrThrow()
        assertEquals(1, restored.itemsCount)

        val restoredItems = dao.observeStudyItems().first()
        val restoredCompletions = dao.observeCompletions().first()
        assertEquals("حل تمرین انتگرال", restoredItems.first().title)
        assertTrue(restoredCompletions.any { it.itemId == "item-1" && it.done })
    }
}
