package com.pulse.feature.errors

import android.net.Uri
import androidx.lifecycle.viewModelScope
import com.pulse.core.mvi.BaseViewModel
import com.pulse.data.sync.PulseRepository
import com.pulse.domain.engine.DailyPlanEngine
import com.pulse.domain.model.AppError
import com.pulse.domain.model.ErrorCard
import com.pulse.domain.model.ReviewRating
import com.pulse.system.ErrorAttachmentStore
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import java.time.LocalDate
import java.util.UUID

data class ErrorsUiState(
    val dueCards: List<ErrorCard> = emptyList(),
    val allCards: List<ErrorCard> = emptyList(),
    val defaultSubject: String = "Neurology",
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
            repository.planManifest,
            repository.taskProgressMap,
            repository.dayOverridesMap,
        ) { cards, manifest, progress, overrides ->
            val today = LocalDate.now()
            val todayIso = today.toString()
            val due = cards.filter { it.dueDate <= todayIso }
            val activeSubject = manifest?.let {
                DailyPlanEngine.computeDayView(today, it, progress, overrides, false)
                    .allTasksForDay.firstOrNull()?.subject
            } ?: "Neurology"
            state.value.copy(
                dueCards = due,
                allCards = cards,
                defaultSubject = activeSubject,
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
                emitEffect(ErrorsEffect.ShowUndo("کارت خطا حذف شد", ErrorsIntent.Restore(intent.card)))
            }
            is ErrorsIntent.Restore -> launchGuarded {
                repository.restoreErrorCard(intent.card)
            }
        }
    }
}
