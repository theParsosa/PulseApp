package com.pulse.data.ai

import com.pulse.data.sync.PulseRepository
import com.pulse.domain.date.JalaliCalendar
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.LocalDate

@Serializable
private data class AiContextSnapshot(
    val todayIso: String,
    val todayJalali: String,
    val subjects: List<String>,
    val upcomingOrOverdueTasks: List<AiContextTask>,
)

@Serializable
private data class AiContextTask(
    val id: String,
    val title: String,
    val subject: String?,
    val scheduledDate: String?,
    val minutes: Int,
)

class PulseAiContextBuilder(
    private val repository: PulseRepository,
) {
    private val json = Json { encodeDefaults = true }

    suspend fun buildCompactContextJson(today: LocalDate = LocalDate.now()): String {
        val subjects = repository.subjects.first().filter { !it.isArchived }
        val subjectById = subjects.associateBy { it.id }
        val completions = repository.completionsMap.first()
        val items = repository.studyItems.first()
            .filter { it.deletedAt == null && !it.isArchived }
            .filter { item ->
                if (item.isRecurring) true
                else {
                    val key = item.scheduledDate ?: "ONCE"
                    completions[item.id to key]?.done != true
                }
            }
            .take(30)
            .map { item ->
                AiContextTask(
                    id = item.id,
                    title = item.title,
                    subject = item.subjectId?.let { subjectById[it]?.name },
                    scheduledDate = item.scheduledDate,
                    minutes = item.estimatedMinutes,
                )
            }

        val snapshot = AiContextSnapshot(
            todayIso = today.toString(),
            todayJalali = JalaliCalendar.fromLocalDate(today).formatLongPersian(),
            subjects = subjects.map { it.name },
            upcomingOrOverdueTasks = items,
        )
        return json.encodeToString(snapshot)
    }
}
