package com.pulse.data.ai

import kotlinx.serialization.Serializable

@Serializable
enum class AiProviderType(val labelFa: String, val defaultModel: String) {
    GEMINI("Google Gemini", "gemini-2.5-flash"),
    OPENAI("OpenAI", "gpt-4o-mini"),
    OPENROUTER("OpenRouter", "google/gemini-2.5-flash"),
    CUSTOM_OPENAI("سرویس سفارشی (OpenAI-Compatible)", "gpt-4o-mini"),
}

@Serializable
data class AiProviderConfig(
    val provider: AiProviderType = AiProviderType.GEMINI,
    val modelId: String = "gemini-2.5-flash",
    val customBaseUrl: String = "",
)

@Serializable
data class ProposedGroup(
    val name: String,
    val colorIndex: Int = 0,
)

@Serializable
data class ProposedTask(
    val title: String,
    val subjectName: String? = null,
    val scheduledDate: String? = null,
    val scheduledTime: String? = null,
    val estimatedMinutes: Int = 30,
    val priority: String = "P4",
    val recurrenceType: String = "NONE",
    val daysOfWeek: List<Int> = emptyList(),
    val dayOfMonth: Int? = null,
    val notes: String = "",
)

@Serializable
data class ProposedTaskUpdate(
    val itemId: String,
    val title: String? = null,
    val scheduledDate: String? = null,
    val scheduledTime: String? = null,
    val estimatedMinutes: Int? = null,
    val priority: String? = null,
    val markDone: Boolean? = null,
    val reason: String = "",
)

@Serializable
data class ProposedTaskDelete(
    val itemId: String,
    val title: String = "",
    val reason: String = "",
)

@Serializable
data class ProposedGoal(
    val title: String,
    val targetDate: String,
    val groupName: String? = null,
)

@Serializable
data class ProposedFlashcard(
    val subjectName: String,
    val question: String,
    val answer: String,
    val note: String = "",
)

@Serializable
data class ProposedReschedule(
    val itemId: String,
    val newScheduledDate: String,
    val reason: String = "",
)

@Serializable
data class AiActionProposal(
    val summaryFa: String,
    val groupsToCreate: List<ProposedGroup> = emptyList(),
    val tasksToCreate: List<ProposedTask> = emptyList(),
    val tasksToUpdate: List<ProposedTaskUpdate> = emptyList(),
    val tasksToDelete: List<ProposedTaskDelete> = emptyList(),
    val goalsToCreate: List<ProposedGoal> = emptyList(),
    val flashcardsToCreate: List<ProposedFlashcard> = emptyList(),
    val reschedules: List<ProposedReschedule> = emptyList(),
)
