package com.pulse.domain.model

import kotlinx.serialization.Serializable

@Serializable
enum class StudyTier {
    FLOOR,
    TARGET,
    STRETCH,
}

@Serializable
data class PlanPhase(
    val id: String,
    val title: String,
    val startDay: Int,
    val endDay: Int,
)

@Serializable
data class PlanDay(
    val dayNumber: Int,
    val localDate: String, // ISO YYYY-MM-DD
    val capMinutes: Int,
    val phaseId: String,
    val isExamDay: Boolean = false,
    val examTitle: String? = null,
)

@Serializable
data class StudyTask(
    val id: Int,
    val dayNumber: Int,
    val subject: String,
    val title: String,
    val minutes: Int,
    val tier: StudyTier = StudyTier.TARGET,
    val difficulty: Int = 2,
    val deps: List<Int> = emptyList(),
    val tags: List<String> = emptyList(),
    val sourceNote: String? = null,
)

@Serializable
data class ExamEvent(
    val id: String,
    val title: String,
    val localDate: String,
    val dayNumber: Int,
    val subject: String? = null,
)

@Serializable
data class PlanManifest(
    val version: Int = 1,
    val checksum: String,
    val phases: List<PlanPhase>,
    val days: List<PlanDay>,
    val tasks: List<StudyTask>,
    val exams: List<ExamEvent> = emptyList(),
)

data class SubjectSummary(
    val subject: String,
    val totalMinutes: Int,
    val completedMinutes: Int,
    val totalTasks: Int,
    val completedTasks: Int,
) {
    val progressFraction: Float
        get() = if (totalMinutes <= 0) 0f else (completedMinutes.toFloat() / totalMinutes).coerceIn(0f, 1f)
}
