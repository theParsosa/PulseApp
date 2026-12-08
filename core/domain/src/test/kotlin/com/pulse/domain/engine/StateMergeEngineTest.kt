package com.pulse.domain.engine

import com.pulse.domain.model.ErrorCard
import com.pulse.domain.model.TaskProgress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class StateMergeEngineTest {
    @Test
    fun `tombstone with newer updatedAt suppresses resurrection across devices`() {
        val local = SyncSnapshot(
            taskProgress = mapOf(
                22 to TaskProgress(22, completed = true, completedAt = 2000L, actualMinutes = 47, updatedAt = 2000L),
            ),
            errorCards = mapOf(
                "e1" to ErrorCard("e1", "Neuro", "Q", "N", dueDate = "2026-12-09", updatedAt = 5000L, deletedAt = 5000L),
            ),
        )
        val remote = SyncSnapshot(
            taskProgress = mapOf(
                22 to TaskProgress(22, completed = false, completedAt = null, actualMinutes = 0, updatedAt = 1000L),
            ),
            errorCards = mapOf(
                "e1" to ErrorCard("e1", "Neuro", "Q", "N", dueDate = "2026-12-09", updatedAt = 3000L, deletedAt = null),
            ),
        )

        val merged = StateMergeEngine.merge(local, remote)
        assertEquals(true, merged.taskProgress[22]?.completed)
        assertNotNull(merged.errorCards["e1"]?.deletedAt)
        assertEquals(5000L, merged.errorCards["e1"]?.deletedAt)
    }
}
