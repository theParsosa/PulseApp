package com.pulse.feature.errors

import android.net.Uri
import androidx.lifecycle.viewModelScope
import com.pulse.core.mvi.BaseViewModel
import com.pulse.data.sync.PulseRepository
import com.pulse.domain.date.JalaliCalendar
import com.pulse.domain.engine.RecurrenceEngine
import com.pulse.domain.model.AppError
import com.pulse.domain.model.ErrorCard
import com.pulse.domain.model.ReviewRating
import com.pulse.domain.model.StudyItem
import com.pulse.domain.model.TaskPriority
import com.pulse.domain.text.toPersianDigits
import com.pulse.system.ErrorAttachmentStore
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import java.time.LocalDate
import java.util.UUID

data class ErrorsUiState(
    val dueCards: List<ErrorCard> = emptyList(),
    val allCards: List<ErrorCard> = emptyList(),
    val availableSubjects: List<String> = emptyList(),
    val reviewItems: List<StudyItem> = emptyList(),
    val allStudyItems: List<StudyItem> = emptyList(),
    val defaultSubject: String = "عمومی",
    val isCaptureOpen: Boolean = false,
)

sealed interface ErrorsIntent {
    data class OpenCapture(val open: Boolean) : ErrorsIntent
    data class AddCard(
        val subject: String,
        val question: String,
        val note: String,
        val attachmentUri: Uri?,
    ) : ErrorsIntent
    data class Review(val card: ErrorCard, val rating: ReviewRating) : ErrorsIntent
    data class Delete(val card: ErrorCard) : ErrorsIntent
    data class Restore(val card: ErrorCard) : ErrorsIntent
    data class ToggleItemReviewMode(val item: StudyItem, val enabled: Boolean) : ErrorsIntent
    data class ScheduleNextSpacedReview(val item: StudyItem, val intervalDays: Int) : ErrorsIntent
}

sealed interface ErrorsEffect {
    data class ShowMessage(val text: String) : ErrorsEffect
    data class ShowUndo(val text: String, val undo: ErrorsIntent) : ErrorsEffect
    data class ShowError(val error: AppError) : ErrorsEffect
}

class ErrorsViewModel(
    private val repository: PulseRepository,
    private val attachmentStore: ErrorAttachmentStore,
) : BaseViewModel<ErrorsUiState, ErrorsIntent, ErrorsEffect>(ErrorsUiState()) {

    init {
        combine(
            repository.activeErrorCards,
            repository.subjects,
            repository.studyItems,
        ) { cards, subjects, items ->
            val today = LocalDate.now()
            val todayIso = today.toString()
            val due = cards.filter { it.dueDate <= todayIso }
            val subjectById = subjects.associateBy { it.id }
            val activeSubject = items
                .firstOrNull { RecurrenceEngine.occursOn(it, today) }
                ?.subjectId
                ?.let { subjectById[it]?.name }
            val available = subjects.filter { !it.isArchived }.map { it.name }.distinct()
            val activeItems = items.filter { it.deletedAt == null && !it.isArchived }
            val reviewTasks = activeItems.filter { it.isReviewItem }
            state.value.copy(
                dueCards = due,
                allCards = cards,
                availableSubjects = available,
                reviewItems = reviewTasks,
                allStudyItems = activeItems,
                defaultSubject = activeSubject ?: available.firstOrNull() ?: "عمومی",
            )
        }.onEach { updateState { it } }.launchIn(viewModelScope)
    }

    override fun onIntent(intent: ErrorsIntent) {
        when (intent) {
            is ErrorsIntent.OpenCapture -> {
                if (!intent.open) attachmentStore.clearCaptures()
                updateState { copy(isCaptureOpen = intent.open) }
            }
            is ErrorsIntent.AddCard -> launchGuarded {
                val relName = intent.attachmentUri?.let { attachmentStore.importFromUri(it) }
                attachmentStore.clearCaptures()
                val card = ErrorCard(
                    id = UUID.randomUUID().toString(),
                    subject = intent.subject.ifBlank { state.value.defaultSubject },
                    question = intent.question.trim(),
                    note = intent.note.trim(),
                    attachmentName = relName,
                    dueDate = LocalDate.now().toString(),
                    updatedAt = System.currentTimeMillis(),
                )
                repository.saveErrorCard(card)
                updateState { copy(isCaptureOpen = false) }
                emitEffect(ErrorsEffect.ShowMessage("کارت خطا ذخیره شد"))
            }
            is ErrorsIntent.Review -> launchGuarded {
                repository.reviewErrorCard(intent.card, intent.rating)
            }
            is ErrorsIntent.Delete -> launchGuarded {
                repository.deleteErrorCard(intent.card)
                emitEffect(ErrorsEffect.ShowUndo("کارت مرور حذف شد", ErrorsIntent.Restore(intent.card)))
            }
            is ErrorsIntent.Restore -> launchGuarded {
                repository.restoreErrorCard(intent.card)
            }
            is ErrorsIntent.ToggleItemReviewMode -> launchGuarded {
                repository.upsertStudyItem(
                    intent.item.copy(
                        isReviewItem = intent.enabled,
                        updatedAt = System.currentTimeMillis(),
                    ),
                )
                emitEffect(
                    ErrorsEffect.ShowMessage(
                        if (intent.enabled) "وظیفه به جعبه مرور اضافه شد" else "از جعبه مرور خارج شد",
                    ),
                )
            }
            is ErrorsIntent.ScheduleNextSpacedReview -> launchGuarded {
                val targetDate = LocalDate.now().plusDays(intent.intervalDays.toLong())
                val now = System.currentTimeMillis()
                val cleanTitle = intent.item.title.removePrefix("مرور: ").trim()
                val scheduled = StudyItem(
                    id = "rev-${UUID.randomUUID()}",
                    subjectId = intent.item.subjectId,
                    title = "مرور: $cleanTitle",
                    notes = intent.item.notes,
                    estimatedMinutes = intent.item.estimatedMinutes.coerceAtMost(30).coerceAtLeast(10),
                    priority = TaskPriority.NORMAL,
                    scheduledDate = targetDate.toString(),
                    scheduledTime = intent.item.scheduledTime,
                    isReviewItem = true,
                    createdAt = now,
                    updatedAt = now,
                )
                repository.upsertStudyItem(scheduled)
                if (!intent.item.isReviewItem) {
                    repository.upsertStudyItem(intent.item.copy(isReviewItem = true, updatedAt = now))
                }
                val jalali = JalaliCalendar.formatShort(targetDate)
                emitEffect(
                    ErrorsEffect.ShowMessage("مرور برای ${intent.intervalDays.toPersianDigits()} روز بعد ($jalali) در برنامه ثبت شد"),
                )
            }
        }
    }
}
