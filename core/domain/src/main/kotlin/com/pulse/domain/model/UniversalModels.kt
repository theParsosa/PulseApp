package com.pulse.domain.model

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

object TaskPrioritySerializer : KSerializer<TaskPriority> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("TaskPriority", PrimitiveKind.STRING)

    override fun serialize(encoder: Encoder, value: TaskPriority) {
        encoder.encodeString(value.name)
    }

    override fun deserialize(decoder: Decoder): TaskPriority =
        TaskPriority.fromRaw(decoder.decodeString())
}

@Serializable(with = TaskPrioritySerializer::class)
enum class TaskPriority(val level: Int, val labelFa: String, val shortCode: String) {
    P1(1, "اولویت ۱ (فوری)", "P1"),
    P2(2, "اولویت ۲ (بالا)", "P2"),
    P3(3, "اولویت ۳ (متوسط)", "P3"),
    P4(4, "اولویت ۴ (عادی)", "P4");

    companion object {
        val ESSENTIAL: TaskPriority get() = P1
        val NORMAL: TaskPriority get() = P4
        val BONUS: TaskPriority get() = P4

        fun fromRaw(raw: String?): TaskPriority = when (raw?.trim()?.uppercase()) {
            "P1", "ESSENTIAL", "FLOOR", "URGENT", "1" -> P1
            "P2", "HIGH", "2" -> P2
            "P3", "MEDIUM", "3" -> P3
            "P4", "NORMAL", "TARGET", "BONUS", "STRETCH", "LOW", "4" -> P4
            else -> P4
        }
    }
}

@Serializable
enum class StudyItemStatus {
    TODO,
    IN_PROGRESS,
    DONE,
}

@Serializable
enum class RecurrenceType {
    NONE,
    DAILY,
    WEEKDAYS,      // Saturday..Wednesday (Iranian study/work week)
    SPECIFIC_DAYS, // Explicit java.time.DayOfWeek ISO values (1=Mon .. 7=Sun; Sat=6, Sun=7)
    WEEKLY,
    MONTHLY,
    INTERVAL_DAYS,
}

@Serializable
data class RecurrenceRule(
    val type: RecurrenceType = RecurrenceType.NONE,
    val daysOfWeek: Set<Int> = emptySet(),
    val intervalDays: Int = 1,
    val intervalHours: Int? = null,
    val dayOfMonth: Int? = null,
    val endDate: String? = null,
    val skippedDates: Set<String> = emptySet(),
)

@Serializable
data class Subject(
    val id: String,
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

@Serializable
data class StudyItem(
    val id: String,
    val legacyTaskId: Int? = null,
    val planId: String? = null,
    val phaseId: String? = null,
    val subjectId: String? = null,
    val title: String,
    val notes: String = "",
    val estimatedMinutes: Int = 25,
    val priority: TaskPriority = TaskPriority.NORMAL,
    val difficulty: Int = 2,
    val scheduledDate: String? = null,
    val originalDate: String? = null,
    val recurrence: RecurrenceRule? = null,
    val deps: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
    val sourceNote: String = "",
    val status: StudyItemStatus = StudyItemStatus.TODO,
    val sortOrder: Int = 0,
    val isArchived: Boolean = false,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val deletedAt: Long? = null,
    val scheduledTime: String? = null,
    val isReviewItem: Boolean = false,
) {
    val isRecurring: Boolean
        get() = recurrence != null && recurrence.type != RecurrenceType.NONE
}

@Serializable
data class ItemCompletion(
    val itemId: String,
    val occurrenceDate: String, // "ONCE" for one-off items; "YYYY-MM-DD" for recurring
    val done: Boolean = false,
    val actualMinutes: Int? = null,
    val completedAt: Long? = null,
    val updatedAt: Long = 0L,
    val deletedAt: Long? = null,
) {
    companion object {
        const val ONCE = "ONCE"
    }
}

@Serializable
enum class GoalKind {
    EXAM,
    MILESTONE,
    DEADLINE,
}

@Serializable
data class GoalEvent(
    val id: String,
    val planId: String? = null,
    val subjectId: String? = null,
    val title: String,
    val targetDate: String,
    val kind: GoalKind = GoalKind.EXAM,
    val isPrimaryCountdown: Boolean = false,
    val notes: String = "",
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val deletedAt: Long? = null,
)

@Serializable
data class StudyPlan(
    val id: String,
    val title: String,
    val version: Int = 1,
    val startDate: String,
    val endDate: String,
    val dailyCapMinutes: Int = 360,
    val phases: List<PlanPhase> = emptyList(),
    val isActive: Boolean = true,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val deletedAt: Long? = null,
)
