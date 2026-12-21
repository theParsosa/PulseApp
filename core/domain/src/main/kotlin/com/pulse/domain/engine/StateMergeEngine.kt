package com.pulse.domain.engine

import com.pulse.domain.model.DayOverride
import com.pulse.domain.model.ErrorCard
import com.pulse.domain.model.GoalEvent
import com.pulse.domain.model.ItemCompletion
import com.pulse.domain.model.MockResult
import com.pulse.domain.model.StudyItem
import com.pulse.domain.model.StudyPlan
import com.pulse.domain.model.StudySession
import com.pulse.domain.model.Subject
import com.pulse.domain.model.TaskProgress
import kotlinx.serialization.Serializable

@Serializable
data class BackupPreferences(
    val darkMode: String = "system",
    val oledBlack: Boolean = false,
    val dynamicColor: Boolean = false,
    val calmMotion: Boolean = false,
    val accentPreset: String = "lavender",
    val soundEffectsEnabled: Boolean = true,
    val ambientNoiseMode: String = "off",
    val finishBellStyle: String = "chime",
    val floorShieldDefault: Boolean = false,
    val reminderEnabled: Boolean = false,
    val reminderHour: Int = 21,
    val reminderMinute: Int = 0,
    val enabledOccasionCategories: Set<String> = emptySet(),
    val reviewBoxEnabled: Boolean = false,
    val fabOnRight: Boolean = true,
)

@Serializable
data class UniversalBackupSnapshot(
    val schemaVersion: Int = 3,
    val exportedAt: Long = 0L,
    val subjects: Map<String, Subject> = emptyMap(),
    val studyPlans: Map<String, StudyPlan> = emptyMap(),
    val studyItems: Map<String, StudyItem> = emptyMap(),
    val itemCompletions: Map<String, ItemCompletion> = emptyMap(), // key = "${itemId}|${occurrenceDate}"
    val goalEvents: Map<String, GoalEvent> = emptyMap(),
    val dayOverrides: Map<String, DayOverride> = emptyMap(),
    val studySessions: Map<String, StudySession> = emptyMap(),
    val errorCards: Map<String, ErrorCard> = emptyMap(),
    val mockResults: Map<String, MockResult> = emptyMap(),
    val preferences: BackupPreferences? = null,
)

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

    fun mergeUniversal(
        local: UniversalBackupSnapshot,
        remote: UniversalBackupSnapshot,
    ): UniversalBackupSnapshot = UniversalBackupSnapshot(
        schemaVersion = maxOf(local.schemaVersion, remote.schemaVersion),
        exportedAt = maxOf(local.exportedAt, remote.exportedAt),
        subjects = mergeMaps(local.subjects, remote.subjects) { it.updatedAt },
        studyPlans = mergeMaps(local.studyPlans, remote.studyPlans) { it.updatedAt },
        studyItems = mergeMaps(local.studyItems, remote.studyItems) { it.updatedAt },
        itemCompletions = mergeMaps(local.itemCompletions, remote.itemCompletions) { it.updatedAt },
        goalEvents = mergeMaps(local.goalEvents, remote.goalEvents) { it.updatedAt },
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
