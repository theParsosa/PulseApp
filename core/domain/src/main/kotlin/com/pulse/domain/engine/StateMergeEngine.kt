package com.pulse.domain.engine

import com.pulse.domain.model.DayOverride
import com.pulse.domain.model.ErrorCard
import com.pulse.domain.model.MockResult
import com.pulse.domain.model.StudySession
import com.pulse.domain.model.TaskProgress
import kotlinx.serialization.Serializable

@Serializable
data class SyncSnapshot(
    val taskProgress: Map<Int, TaskProgress> = emptyMap(),
    val dayOverrides: Map<String, DayOverride> = emptyMap(),
    val studySessions: Map<String, StudySession> = emptyMap(),
    val errorCards: Map<String, ErrorCard> = emptyMap(),
    val mockResults: Map<String, MockResult> = emptyMap(),
)

object StateMergeEngine {
    fun merge(local: SyncSnapshot, remote: SyncSnapshot): SyncSnapshot = SyncSnapshot(
        taskProgress = mergeMaps(local.taskProgress, remote.taskProgress) { it.updatedAt },
        dayOverrides = mergeMaps(local.dayOverrides, remote.dayOverrides) { it.updatedAt },
        studySessions = mergeMaps(local.studySessions, remote.studySessions) { it.updatedAt },
        errorCards = mergeMaps(local.errorCards, remote.errorCards) { it.updatedAt },
        mockResults = mergeMaps(local.mockResults, remote.mockResults) { it.updatedAt },
    )

    private inline fun <K, V> mergeMaps(
        local: Map<K, V>,
        remote: Map<K, V>,
        updatedAt: (V) -> Long,
    ): Map<K, V> {
        val result = LinkedHashMap<K, V>(local.size + remote.size)
        val keys = local.keys + remote.keys
        for (key in keys) {
            val l = local[key]
            val r = remote[key]
            val winner = when {
                l == null -> r!!
                r == null -> l
                updatedAt(l) >= updatedAt(r) -> l
                else -> r
            }
            result[key] = winner
        }
        return result
    }
}
