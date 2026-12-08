package com.pulse.data.database

import com.pulse.domain.model.DayOverride
import com.pulse.domain.model.ErrorCard
import com.pulse.domain.model.ExamEvent
import com.pulse.domain.model.MockResult
import com.pulse.domain.model.PlanDay
import com.pulse.domain.model.PlanManifest
import com.pulse.domain.model.PlanPhase
import com.pulse.domain.model.StudySession
import com.pulse.domain.model.StudyTask
import com.pulse.domain.model.StudyTier
import com.pulse.domain.model.TaskProgress
import kotlinx.serialization.json.Json

private val dbJson = Json { ignoreUnknownKeys = true }

fun PlanTaskEntity.toDomain(): StudyTask = StudyTask(
    id = id,
    dayNumber = dayNumber,
    subject = subject,
    title = title,
    minutes = minutes,
    tier = runCatching { StudyTier.valueOf(tier) }.getOrDefault(StudyTier.TARGET),
    difficulty = difficulty,
    deps = runCatching { dbJson.decodeFromString<List<Int>>(depsJson) }.getOrDefault(emptyList()),
    tags = runCatching { dbJson.decodeFromString<List<String>>(tagsJson) }.getOrDefault(emptyList()),
    sourceNote = sourceNote,
)

fun StudyTask.toEntity(): PlanTaskEntity = PlanTaskEntity(
    id = id,
    dayNumber = dayNumber,
    subject = subject,
    title = title,
    minutes = minutes,
    tier = tier.name,
    difficulty = difficulty,
    depsJson = dbJson.encodeToString(deps),
    tagsJson = dbJson.encodeToString(tags),
    sourceNote = sourceNote,
)

fun PlanPhaseEntity.toDomain() = PlanPhase(id, title, startDay, endDay)
fun PlanPhase.toEntity() = PlanPhaseEntity(id, title, startDay, endDay)

fun PlanDayEntity.toDomain() = PlanDay(dayNumber, localDate, capMinutes, phaseId, isExamDay, examTitle)
fun PlanDay.toEntity() = PlanDayEntity(dayNumber, localDate, capMinutes, phaseId, isExamDay, examTitle)

fun PlanExamEntity.toDomain() = ExamEvent(id, title, localDate, dayNumber, subject)
fun ExamEvent.toEntity() = PlanExamEntity(id, title, localDate, dayNumber, subject)

fun TaskProgressEntity.toDomain() = TaskProgress(taskId, completed, completedAt, actualMinutes, updatedAt)
fun TaskProgress.toEntity() = TaskProgressEntity(taskId, completed, completedAt, actualMinutes, updatedAt)

fun DayOverrideEntity.toDomain() = DayOverride(
    localDate = localDate,
    customCapMinutes = customCapMinutes,
    movedTasks = runCatching { dbJson.decodeFromString<Map<Int, String>>(movedTasksJson) }.getOrDefault(emptyMap()),
    updatedAt = updatedAt,
    deletedAt = deletedAt,
)

fun DayOverride.toEntity() = DayOverrideEntity(
    localDate = localDate,
    customCapMinutes = customCapMinutes,
    movedTasksJson = dbJson.encodeToString(movedTasks),
    updatedAt = updatedAt,
    deletedAt = deletedAt,
)

fun StudySessionEntity.toDomain() = StudySession(id, taskId, subject, localDate, durationMinutes, startedAt, endedAt, updatedAt, deletedAt)
fun StudySession.toEntity() = StudySessionEntity(id, taskId, subject, localDate, durationMinutes, startedAt, endedAt, updatedAt, deletedAt)

fun ErrorCardEntity.toDomain() = ErrorCard(id, subject, question, note, attachmentName, easeFactor, intervalDays, reps, dueDate, updatedAt, deletedAt)
fun ErrorCard.toEntity() = ErrorCardEntity(id, subject, question, note, attachmentName, easeFactor, intervalDays, reps, dueDate, updatedAt, deletedAt)

fun MockResultEntity.toDomain() = MockResult(id, title, localDate, scorePercent, rank, source, updatedAt, deletedAt)
fun MockResult.toEntity() = MockResultEntity(id, title, localDate, scorePercent, rank, source, updatedAt, deletedAt)

suspend fun PlanDao.replacePlanAtomically(manifest: PlanManifest, updatedAtMs: Long = System.currentTimeMillis()) {
    replacePlanAtomically(
        meta = PlanMetaEntity(version = manifest.version, checksum = manifest.checksum, updatedAt = updatedAtMs),
        phases = manifest.phases.map { it.toEntity() },
        days = manifest.days.map { it.toEntity() },
        tasks = manifest.tasks.map { it.toEntity() },
        exams = manifest.exams.map { it.toEntity() },
    )
}
