package com.pulse.data.database

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "plan_meta")
data class PlanMetaEntity(
    @PrimaryKey val id: Int = 1,
    val version: Int,
    val checksum: String,
    val updatedAt: Long,
)

@Entity(tableName = "plan_phases")
data class PlanPhaseEntity(
    @PrimaryKey val id: String,
    val title: String,
    val startDay: Int,
    val endDay: Int,
)

@Entity(tableName = "plan_days")
data class PlanDayEntity(
    @PrimaryKey val dayNumber: Int,
    val localDate: String,
    val capMinutes: Int,
    val phaseId: String,
    val isExamDay: Boolean,
    val examTitle: String?,
)

@Entity(tableName = "plan_tasks")
data class PlanTaskEntity(
    @PrimaryKey val id: Int,
    val dayNumber: Int,
    val subject: String,
    val title: String,
    val minutes: Int,
    val tier: String,
    val difficulty: Int,
    val depsJson: String,
    val tagsJson: String,
    val sourceNote: String?,
)

@Entity(tableName = "plan_exams")
data class PlanExamEntity(
    @PrimaryKey val id: String,
    val title: String,
    val localDate: String,
    val dayNumber: Int,
    val subject: String?,
)
