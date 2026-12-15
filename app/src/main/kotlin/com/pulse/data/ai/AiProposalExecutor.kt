package com.pulse.data.ai

import androidx.room.withTransaction
import com.pulse.data.database.PulseDatabaseHolder
import com.pulse.data.database.toDomain
import com.pulse.data.database.toEntity
import com.pulse.domain.model.ErrorCard
import com.pulse.domain.model.GoalEvent
import com.pulse.domain.model.RecurrenceRule
import com.pulse.domain.model.RecurrenceType
import com.pulse.domain.model.StudyItem
import com.pulse.domain.model.StudyItemStatus
import com.pulse.domain.model.Subject
import com.pulse.domain.model.TaskPriority
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.util.UUID

data class ExecutionResult(
    val createdGroupsCount: Int,
    val createdTasksCount: Int,
    val updatedTasksCount: Int,
    val deletedTasksCount: Int,
    val createdGoalsCount: Int,
    val createdFlashcardsCount: Int,
    val rescheduledCount: Int,
) {
    val totalActionsCount: Int
        get() = createdGroupsCount + createdTasksCount + updatedTasksCount +
            deletedTasksCount + createdGoalsCount + createdFlashcardsCount + rescheduledCount
}

class AiProposalExecutor(
    private val dbHolder: PulseDatabaseHolder,
) {
    suspend fun executeApproved(
        approvedGroups: List<ProposedGroup> = emptyList(),
        approvedTasks: List<ProposedTask> = emptyList(),
        approvedUpdates: List<ProposedTaskUpdate> = emptyList(),
        approvedDeletes: List<ProposedTaskDelete> = emptyList(),
        approvedGoals: List<ProposedGoal> = emptyList(),
        approvedFlashcards: List<ProposedFlashcard> = emptyList(),
        approvedReschedules: List<ProposedReschedule> = emptyList(),
    ): Result<ExecutionResult> = withContext(Dispatchers.IO) {
        runCatching {
            val db = dbHolder.currentDb
            val now = System.currentTimeMillis()
            val todayIso = LocalDate.now().toString()

            var groupsAdded = 0
            var tasksAdded = 0
            var tasksUpdated = 0
            var tasksDeleted = 0
            var goalsAdded = 0
            var cardsAdded = 0
            var rescheduled = 0

            db.withTransaction {
                val uDao = db.universalDao()
                val userDao = db.userDao()
                val existingSubjects = uDao.getAllSubjects()
                    .filter { it.deletedAt == null }
                    .map { it.toDomain() }
                    .toMutableList()

                suspend fun resolveOrCreateGroupId(rawName: String?, preferredColor: Int? = null): String? {
                    val clean = rawName?.trim()?.takeIf { it.isNotEmpty() } ?: return null
                    val match = existingSubjects.firstOrNull { it.name.equals(clean, ignoreCase = true) }
                    if (match != null) return match.id
                    val created = Subject(
                        id = "grp-${UUID.randomUUID()}",
                        name = clean,
                        colorTokenIndex = (preferredColor ?: existingSubjects.size) % 5,
                        sortOrder = existingSubjects.size,
                        createdAt = now,
                        updatedAt = now,
                    )
                    uDao.upsertSubject(created.toEntity())
                    existingSubjects += created
                    return created.id
                }

                for (grp in approvedGroups) {
                    val clean = grp.name.trim()
                    if (clean.isEmpty()) continue
                    val alreadyExists = existingSubjects.any { it.name.equals(clean, ignoreCase = true) }
                    if (!alreadyExists) {
                        resolveOrCreateGroupId(clean, grp.colorIndex)
                        groupsAdded++
                    }
                }

                for (task in approvedTasks) {
                    val subjectId = resolveOrCreateGroupId(task.subjectName)
                    val priority = TaskPriority.fromRaw(task.priority)
                    val recurrence = when (task.recurrenceType.uppercase()) {
                        "DAILY" -> RecurrenceRule(type = RecurrenceType.DAILY)
                        "WEEKDAYS" -> RecurrenceRule(type = RecurrenceType.WEEKDAYS)
                        "WEEKLY" -> RecurrenceRule(type = RecurrenceType.WEEKLY)
                        "SPECIFIC_DAYS" -> RecurrenceRule(
                            type = RecurrenceType.SPECIFIC_DAYS,
                            daysOfWeek = task.daysOfWeek.toSet(),
                        )
                        "MONTHLY" -> RecurrenceRule(
                            type = RecurrenceType.MONTHLY,
                            dayOfMonth = task.dayOfMonth,
                        )
                        else -> null
                    }
                    val item = StudyItem(
                        id = "ai-${UUID.randomUUID()}",
                        subjectId = subjectId,
                        title = task.title.trim(),
                        notes = task.notes.trim(),
                        estimatedMinutes = task.estimatedMinutes.coerceIn(5, 360),
                        priority = priority,
                        scheduledDate = task.scheduledDate?.takeIf { it.isNotBlank() },
                        scheduledTime = task.scheduledTime?.takeIf { it.isNotBlank() },
                        recurrence = recurrence,
                        createdAt = now,
                        updatedAt = now,
                    )
                    uDao.upsertStudyItem(item.toEntity())
                    tasksAdded++
                }

                for (upd in approvedUpdates) {
                    val existing = uDao.getStudyItemById(upd.itemId) ?: continue
                    val nextStatus = when (upd.markDone) {
                        true -> StudyItemStatus.DONE.name
                        false -> StudyItemStatus.TODO.name
                        null -> existing.status
                    }
                    uDao.upsertStudyItem(
                        existing.copy(
                            title = upd.title?.trim()?.takeIf { it.isNotEmpty() } ?: existing.title,
                            scheduledDate = upd.scheduledDate ?: existing.scheduledDate,
                            scheduledTime = upd.scheduledTime ?: existing.scheduledTime,
                            estimatedMinutes = upd.estimatedMinutes?.coerceIn(5, 360) ?: existing.estimatedMinutes,
                            priority = upd.priority?.let { TaskPriority.fromRaw(it).name } ?: existing.priority,
                            status = nextStatus,
                            updatedAt = now,
                        ),
                    )
                    tasksUpdated++
                }

                for (del in approvedDeletes) {
                    val existing = uDao.getStudyItemById(del.itemId) ?: continue
                    uDao.upsertStudyItem(existing.copy(deletedAt = now, updatedAt = now))
                    tasksDeleted++
                }

                for (goal in approvedGoals) {
                    val subjectId = resolveOrCreateGroupId(goal.groupName)
                    val g = GoalEvent(
                        id = "goal-${UUID.randomUUID()}",
                        title = goal.title.trim(),
                        targetDate = goal.targetDate,
                        subjectId = subjectId,
                        createdAt = now,
                        updatedAt = now,
                    )
                    uDao.upsertGoalEvent(g.toEntity())
                    goalsAdded++
                }

                for (card in approvedFlashcards) {
                    val subjectId = resolveOrCreateGroupId(card.subjectName)
                    val noteCombined = buildString {
                        if (card.answer.isNotBlank()) append(card.answer.trim())
                        if (card.note.isNotBlank()) {
                            if (isNotEmpty()) append("\n")
                            append(card.note.trim())
                        }
                    }
                    val entity = ErrorCard(
                        id = "ai-card-${UUID.randomUUID()}",
                        subject = card.subjectName.trim().ifBlank { "عمومی" },
                        question = card.question.trim(),
                        note = noteCombined,
                        dueDate = todayIso,
                        updatedAt = now,
                        subjectId = subjectId,
                    ).toEntity()
                    userDao.upsertErrorCard(entity)
                    cardsAdded++
                }

                for (res in approvedReschedules) {
                    val existing = uDao.getStudyItemById(res.itemId) ?: continue
                    uDao.upsertStudyItem(
                        existing.copy(
                            scheduledDate = res.newScheduledDate,
                            updatedAt = now,
                        ),
                    )
                    rescheduled++
                }
            }

            ExecutionResult(
                createdGroupsCount = groupsAdded,
                createdTasksCount = tasksAdded,
                updatedTasksCount = tasksUpdated,
                deletedTasksCount = tasksDeleted,
                createdGoalsCount = goalsAdded,
                createdFlashcardsCount = cardsAdded,
                rescheduledCount = rescheduled,
            )
        }
    }
}
