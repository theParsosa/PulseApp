package com.pulse.data.database

import com.pulse.domain.model.DayOverride
import com.pulse.domain.model.ErrorCard
import com.pulse.domain.model.ExamEvent
import com.pulse.domain.model.GoalEvent
import com.pulse.domain.model.GoalKind
import com.pulse.domain.model.ItemCompletion
import com.pulse.domain.model.MockResult
import com.pulse.domain.model.PlanDay
import com.pulse.domain.model.PlanManifest
import com.pulse.domain.model.PlanPhase
import com.pulse.domain.model.RecurrenceRule
import com.pulse.domain.model.StudyItem
import com.pulse.domain.model.StudyItemStatus
import com.pulse.domain.model.StudyPlan
import com.pulse.domain.model.StudySession
import com.pulse.domain.model.StudyTask
import com.pulse.domain.model.StudyTier
import com.pulse.domain.model.Subject
import com.pulse.domain.model.TaskPriority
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

fun StudySessionEntity.toDomain() = StudySession(id, taskId, subject, localDate, durationMinutes, startedAt, endedAt, updatedAt, deletedAt, itemId)
fun StudySession.toEntity() = StudySessionEntity(id, taskId, subject, localDate, durationMinutes, startedAt, endedAt, updatedAt, deletedAt, itemId)

fun ErrorCardEntity.toDomain() = ErrorCard(id, subject, question, note, attachmentName, easeFactor, intervalDays, reps, dueDate, updatedAt, deletedAt, subjectId)
fun ErrorCard.toEntity() = ErrorCardEntity(id, subject, question, note, attachmentName, easeFactor, intervalDays, reps, dueDate, updatedAt, deletedAt, subjectId)

fun MockResultEntity.toDomain() = MockResult(id, title, localDate, scorePercent, rank, source, updatedAt, deletedAt)
fun MockResult.toEntity() = MockResultEntity(id, title, localDate, scorePercent, rank, source, updatedAt, deletedAt)

fun SubjectEntity.toDomain() = Subject(
    id = id,
    name = name,
    colorTokenIndex = colorTokenIndex,
    iconKey = iconKey,
    dailyTargetMinutes = dailyTargetMinutes,
    weeklyTargetMinutes = weeklyTargetMinutes,
    sortOrder = sortOrder,
    isArchived = isArchived,
    createdAt = createdAt,
    updatedAt = updatedAt,
    deletedAt = deletedAt,
)

fun Subject.toEntity() = SubjectEntity(
    id = id,
    name = name,
    colorTokenIndex = colorTokenIndex,
    iconKey = iconKey,
    dailyTargetMinutes = dailyTargetMinutes,
    weeklyTargetMinutes = weeklyTargetMinutes,
    sortOrder = sortOrder,
    isArchived = isArchived,
    createdAt = createdAt,
    updatedAt = updatedAt,
    deletedAt = deletedAt,
)

fun StudyPlanEntity.toDomain() = StudyPlan(
    id = id,
    title = title,
    version = version,
    startDate = startDate,
    endDate = endDate,
    dailyCapMinutes = dailyCapMinutes,
    phases = runCatching { dbJson.decodeFromString<List<PlanPhase>>(phasesJson) }.getOrDefault(emptyList()),
    isActive = isActive,
    createdAt = createdAt,
    updatedAt = updatedAt,
    deletedAt = deletedAt,
)

fun StudyPlan.toEntity(checksum: String = "") = StudyPlanEntity(
    id = id,
    title = title,
    version = version,
    checksum = checksum,
    startDate = startDate,
    endDate = endDate,
    dailyCapMinutes = dailyCapMinutes,
    phasesJson = dbJson.encodeToString(phases),
    isActive = isActive,
    createdAt = createdAt,
    updatedAt = updatedAt,
    deletedAt = deletedAt,
)

fun StudyItemEntity.toDomain() = StudyItem(
    id = id,
    legacyTaskId = legacyTaskId,
    planId = planId,
    phaseId = phaseId,
    subjectId = subjectId,
    title = title,
    notes = notes,
    estimatedMinutes = estimatedMinutes,
    priority = TaskPriority.fromRaw(priority),
    difficulty = difficulty,
    scheduledDate = scheduledDate,
    originalDate = originalDate,
    recurrence = recurrenceJson?.let { runCatching { dbJson.decodeFromString<RecurrenceRule>(it) }.getOrNull() },
    deps = runCatching { dbJson.decodeFromString<List<String>>(depsJson) }.getOrDefault(emptyList()),
    tags = runCatching { dbJson.decodeFromString<List<String>>(tagsJson) }.getOrDefault(emptyList()),
    sourceNote = sourceNote,
    status = runCatching { StudyItemStatus.valueOf(status) }.getOrDefault(StudyItemStatus.TODO),
    sortOrder = sortOrder,
    isArchived = isArchived,
    createdAt = createdAt,
    updatedAt = updatedAt,
    deletedAt = deletedAt,
    scheduledTime = scheduledTime,
    isReviewItem = isReviewItem,
)

fun StudyItem.toEntity() = StudyItemEntity(
    id = id,
    legacyTaskId = legacyTaskId,
    planId = planId,
    phaseId = phaseId,
    subjectId = subjectId,
    title = title,
    notes = notes,
    estimatedMinutes = estimatedMinutes,
    priority = priority.name,
    difficulty = difficulty,
    scheduledDate = scheduledDate,
    originalDate = originalDate,
    recurrenceJson = recurrence?.let { dbJson.encodeToString(it) },
    depsJson = dbJson.encodeToString(deps),
    tagsJson = dbJson.encodeToString(tags),
    sourceNote = sourceNote,
    status = status.name,
    sortOrder = sortOrder,
    isArchived = isArchived,
    createdAt = createdAt,
    updatedAt = updatedAt,
    deletedAt = deletedAt,
    scheduledTime = scheduledTime,
    isReviewItem = isReviewItem,
)

fun ItemCompletionEntity.toDomain() = ItemCompletion(
    itemId = itemId,
    occurrenceDate = occurrenceDate,
    done = done,
    actualMinutes = actualMinutes,
    completedAt = completedAt,
    updatedAt = updatedAt,
    deletedAt = deletedAt,
)

fun ItemCompletion.toEntity() = ItemCompletionEntity(
    itemId = itemId,
    occurrenceDate = occurrenceDate,
    done = done,
    actualMinutes = actualMinutes,
    completedAt = completedAt,
    updatedAt = updatedAt,
    deletedAt = deletedAt,
)

fun GoalEventEntity.toDomain() = GoalEvent(
    id = id,
    planId = planId,
    subjectId = subjectId,
    title = title,
    targetDate = targetDate,
    kind = runCatching { GoalKind.valueOf(kind) }.getOrDefault(GoalKind.EXAM),
    isPrimaryCountdown = isPrimaryCountdown,
    notes = notes,
    createdAt = createdAt,
    updatedAt = updatedAt,
    deletedAt = deletedAt,
)

fun GoalEvent.toEntity() = GoalEventEntity(
    id = id,
    planId = planId,
    subjectId = subjectId,
    title = title,
    targetDate = targetDate,
    kind = kind.name,
    isPrimaryCountdown = isPrimaryCountdown,
    notes = notes,
    createdAt = createdAt,
    updatedAt = updatedAt,
    deletedAt = deletedAt,
)

suspend fun UniversalDao.replacePlanManifestAtomically(
    manifest: PlanManifest,
    planId: String = "personal_plan_main",
    planTitle: String = "برنامه مطالعه",
    now: Long = System.currentTimeMillis(),
) {
    val dayByNum = manifest.days.associateBy { it.dayNumber }
    val distinctSubjects = manifest.tasks.map { it.subject }.filter { it.isNotBlank() }.distinct()
    val subjEntities = distinctSubjects.mapIndexed { idx, name ->
        SubjectEntity(
            id = PulseMigrations.deterministicSubjectId(name),
            name = name,
            colorTokenIndex = idx % 8,
            iconKey = "book",
            sortOrder = idx,
            createdAt = now,
            updatedAt = now,
        )
    }
    val subjIdByName = subjEntities.associate { it.name to it.id }

    val startDate = manifest.days.minOfOrNull { it.localDate }.orEmpty()
    val endDate = manifest.days.maxOfOrNull { it.localDate }.orEmpty()
    val planEntity = StudyPlanEntity(
        id = planId,
        title = planTitle,
        version = manifest.version,
        checksum = manifest.checksum,
        startDate = startDate,
        endDate = endDate,
        dailyCapMinutes = manifest.days.maxOfOrNull { it.capMinutes } ?: 360,
        phasesJson = dbJson.encodeToString(manifest.phases),
        isActive = true,
        createdAt = now,
        updatedAt = now,
    )

    val itemEntities = manifest.tasks.mapIndexed { idx, t ->
        val day = dayByNum[t.dayNumber]
        val priority = when (t.tier) {
            StudyTier.FLOOR -> TaskPriority.ESSENTIAL.name
            StudyTier.STRETCH -> TaskPriority.BONUS.name
            StudyTier.TARGET -> TaskPriority.NORMAL.name
        }
        StudyItemEntity(
            id = "plan_${t.id}",
            legacyTaskId = t.id,
            planId = planId,
            phaseId = day?.phaseId,
            subjectId = subjIdByName[t.subject],
            title = t.title,
            estimatedMinutes = t.minutes,
            priority = priority,
            difficulty = t.difficulty,
            scheduledDate = day?.localDate,
            originalDate = day?.localDate,
            depsJson = dbJson.encodeToString(t.deps.map { "plan_$it" }),
            tagsJson = dbJson.encodeToString(t.tags),
            sourceNote = t.sourceNote.orEmpty(),
            sortOrder = idx,
            createdAt = now,
            updatedAt = now,
        )
    }

    val sortedExams = manifest.exams.sortedBy { it.localDate }
    val goalEntities = sortedExams.mapIndexed { idx, ex ->
        GoalEventEntity(
            id = "exam_${ex.id}",
            planId = planId,
            subjectId = ex.subject?.let { subjIdByName[it] },
            title = ex.title,
            targetDate = ex.localDate,
            kind = GoalKind.EXAM.name,
            isPrimaryCountdown = idx == sortedExams.lastIndex,
            createdAt = now,
            updatedAt = now,
        )
    }

    replacePlanAtomically(
        plan = planEntity,
        subjects = subjEntities,
        items = itemEntities,
        goals = goalEntities,
    )
}
