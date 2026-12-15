package com.pulse.data.database

import androidx.room.Entity
import androidx.room.PrimaryKey

// Zero @ForeignKey constraints against plan_* tables so atomic plan replacement never cascades.

@Entity(tableName = "task_progress")
data class TaskProgressEntity(
    @PrimaryKey val taskId: Int,
    val completed: Boolean,
    val completedAt: Long?,
    val actualMinutes: Int,
    val updatedAt: Long,
)

@Entity(tableName = "day_overrides")
data class DayOverrideEntity(
    @PrimaryKey val localDate: String, // YYYY-MM-DD
    val customCapMinutes: Int?,
    val movedTasksJson: String, // Map<Int, String>
    val updatedAt: Long,
    val deletedAt: Long? = null,
)

@Entity(tableName = "study_sessions")
data class StudySessionEntity(
    @PrimaryKey val id: String,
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

@Entity(tableName = "error_cards")
data class ErrorCardEntity(
    @PrimaryKey val id: String,
    val subject: String,
    val question: String,
    val note: String,
    val attachmentName: String? = null, // Relative filename only
    val easeFactor: Double,
    val intervalDays: Int,
    val reps: Int,
    val dueDate: String,
    val updatedAt: Long,
    val deletedAt: Long? = null,
    val subjectId: String? = null,
)

@Entity(tableName = "mock_results")
data class MockResultEntity(
    @PrimaryKey val id: String,
    val title: String,
    val localDate: String,
    val scorePercent: Double,
    val rank: Int?,
    val source: String,
    val updatedAt: Long,
    val deletedAt: Long? = null,
)

@Entity(tableName = "sync_outbox")
data class SyncOutboxEntity(
    @PrimaryKey val key: String = "pending_state",
    val enqueuedAt: Long,
)
