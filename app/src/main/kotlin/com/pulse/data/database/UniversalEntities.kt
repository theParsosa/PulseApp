package com.pulse.data.database

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "subjects")
data class SubjectEntity(
    @PrimaryKey val id: String,
    val name: String,
    val colorTokenIndex: Int = 0,
    val iconKey: String = "book",
    val dailyTargetMinutes: Int? = null,
    val weeklyTargetMinutes: Int? = null,
    val sortOrder: Int = 0,
    val isArchived: Boolean = false,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val deletedAt: Long? = null,
)

@Entity(tableName = "study_plans")
data class StudyPlanEntity(
    @PrimaryKey val id: String,
    val title: String,
    val version: Int = 1,
    val checksum: String = "",
    val startDate: String,
    val endDate: String,
    val dailyCapMinutes: Int = 360,
    val phasesJson: String = "[]",
    val isActive: Boolean = true,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val deletedAt: Long? = null,
)

@Entity(
    tableName = "study_items",
    indices = [
        Index(value = ["subjectId"]),
        Index(value = ["scheduledDate"]),
        Index(value = ["planId"]),
        Index(value = ["legacyTaskId"]),
    ],
)
data class StudyItemEntity(
    @PrimaryKey val id: String,
    val legacyTaskId: Int? = null,
    val planId: String? = null,
    val phaseId: String? = null,
    val subjectId: String? = null,
    val title: String,
    val notes: String = "",
    val estimatedMinutes: Int = 25,
    val priority: String = "NORMAL",
    val difficulty: Int = 2,
    val scheduledDate: String? = null,
    val originalDate: String? = null,
    val recurrenceJson: String? = null,
    val depsJson: String = "[]",
    val tagsJson: String = "[]",
    val sourceNote: String = "",
    val status: String = "TODO",
    val sortOrder: Int = 0,
    val isArchived: Boolean = false,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val deletedAt: Long? = null,
    val scheduledTime: String? = null,
    val isReviewItem: Boolean = false,
)

@Entity(
    tableName = "item_completions",
    primaryKeys = ["itemId", "occurrenceDate"],
    indices = [Index(value = ["itemId"])],
)
data class ItemCompletionEntity(
    val itemId: String,
    val occurrenceDate: String,
    val done: Boolean = false,
    val actualMinutes: Int? = null,
    val completedAt: Long? = null,
    val updatedAt: Long = 0L,
    val deletedAt: Long? = null,
)

@Entity(
    tableName = "goal_events",
    indices = [Index(value = ["targetDate"])],
)
data class GoalEventEntity(
    @PrimaryKey val id: String,
    val planId: String? = null,
    val subjectId: String? = null,
    val title: String,
    val targetDate: String,
    val kind: String = "EXAM",
    val isPrimaryCountdown: Boolean = false,
    val notes: String = "",
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val deletedAt: Long? = null,
)
