package com.pulse.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class TaskProgress(
    val taskId: Int,
    val completed: Boolean,
    val completedAt: Long? = null,
    val actualMinutes: Int = 0,
    val updatedAt: Long,
)

@Serializable
data class DayOverride(
    val localDate: String, // Primary key: YYYY-MM-DD
    val customCapMinutes: Int? = null,
    val movedTasks: Map<Int, String> = emptyMap(), // taskId -> targetLocalDate (YYYY-MM-DD)
    val updatedAt: Long,
    val deletedAt: Long? = null,
)

@Serializable
data class StudySession(
    val id: String,
    val taskId: Int?,
    val subject: String,
    val localDate: String,
    val durationMinutes: Int,
    val startedAt: Long,
    val endedAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null,
    val itemId: String? = null,
)

@Serializable
data class ErrorCard(
    val id: String,
    val subject: String,
    val question: String,
    val note: String,
    val attachmentName: String? = null, // Relative filename inside filesDir/error_attachments/
    val easeFactor: Double = 2.5,
    val intervalDays: Int = 1,
    val reps: Int = 0,
    val dueDate: String, // YYYY-MM-DD
    val updatedAt: Long,
    val deletedAt: Long? = null,
    val subjectId: String? = null,
)

@Serializable
enum class ReviewRating {
    AGAIN,
    HARD,
    GOOD,
    EASY,
}

@Serializable
data class MockResult(
    val id: String,
    val title: String,
    val localDate: String,
    val scorePercent: Double,
    val rank: Int? = null,
    val source: String = "manual",
    val updatedAt: Long,
    val deletedAt: Long? = null,
)

data class DistractionAppStat(
    val packageName: String,
    val appLabel: String,
    val foregroundMinutes: Int,
)

data class DistractionSummary(
    val localDate: String,
    val totalDistractionMinutes: Int,
    val breakdown: List<DistractionAppStat>,
)
