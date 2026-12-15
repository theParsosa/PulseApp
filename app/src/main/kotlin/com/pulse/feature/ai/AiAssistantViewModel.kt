package com.pulse.feature.ai

import androidx.lifecycle.viewModelScope
import com.pulse.core.mvi.BaseViewModel
import com.pulse.data.ai.AiActionProposal
import com.pulse.data.ai.AiKeyStore
import com.pulse.data.ai.AiProposalExecutor
import com.pulse.data.ai.AiProviderConfig
import com.pulse.data.ai.ByokAiClient
import com.pulse.data.ai.PulseAiContextBuilder
import com.pulse.data.ai.ZeroKeyPromptBridge
import com.pulse.domain.text.toPersianDigits
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach

enum class AiAssistantMode {
    BYOK_DIRECT,
    ZERO_KEY_BRIDGE,
}

data class AiAssistantUiState(
    val mode: AiAssistantMode = AiAssistantMode.ZERO_KEY_BRIDGE,
    val hasApiKey: Boolean = false,
    val providerConfig: AiProviderConfig = AiProviderConfig(),
    val userInput: String = "",
    val generatedPrompt: String = "",
    val pastedResponse: String = "",
    val proposal: AiActionProposal? = null,
    val selectedGroupIndices: Set<Int> = emptySet(),
    val selectedTaskIndices: Set<Int> = emptySet(),
    val selectedUpdateIndices: Set<Int> = emptySet(),
    val selectedDeleteIndices: Set<Int> = emptySet(),
    val selectedGoalIndices: Set<Int> = emptySet(),
    val selectedCardIndices: Set<Int> = emptySet(),
    val selectedRescheduleIndices: Set<Int> = emptySet(),
    val isBusy: Boolean = false,
    val errorText: String? = null,
) {
    val totalSelectedCount: Int
        get() = selectedGroupIndices.size +
            selectedTaskIndices.size +
            selectedUpdateIndices.size +
            selectedDeleteIndices.size +
            selectedGoalIndices.size +
            selectedCardIndices.size +
            selectedRescheduleIndices.size
}

sealed interface AiAssistantIntent {
    data class SetMode(val mode: AiAssistantMode) : AiAssistantIntent
    data class UpdateUserInput(val text: String) : AiAssistantIntent
    data class UpdatePastedResponse(val text: String) : AiAssistantIntent
    data object GenerateDirect : AiAssistantIntent
    data object BuildZeroKeyPrompt : AiAssistantIntent
    data object ParsePastedProposal : AiAssistantIntent
    data class ToggleGroupSelection(val index: Int) : AiAssistantIntent
    data class ToggleTaskSelection(val index: Int) : AiAssistantIntent
    data class ToggleUpdateSelection(val index: Int) : AiAssistantIntent
    data class ToggleDeleteSelection(val index: Int) : AiAssistantIntent
    data class ToggleGoalSelection(val index: Int) : AiAssistantIntent
    data class ToggleCardSelection(val index: Int) : AiAssistantIntent
    data class ToggleRescheduleSelection(val index: Int) : AiAssistantIntent
    data object ConfirmAndExecute : AiAssistantIntent
    data object ClearProposal : AiAssistantIntent
}

sealed interface AiAssistantEffect {
    data class ShowMessage(val text: String) : AiAssistantEffect
    data object CloseSheet : AiAssistantEffect
}

class AiAssistantViewModel(
    private val keyStore: AiKeyStore,
    private val aiClient: ByokAiClient,
    private val contextBuilder: PulseAiContextBuilder,
    private val executor: AiProposalExecutor,
) : BaseViewModel<AiAssistantUiState, AiAssistantIntent, AiAssistantEffect>(AiAssistantUiState()) {

    init {
        combine(keyStore.hasApiKey(), keyStore.providerConfig) { hasKey, cfg ->
            hasKey to cfg
        }.onEach { (hasKey, cfg) ->
            updateState {
                copy(
                    hasApiKey = hasKey,
                    providerConfig = cfg,
                    mode = if (hasKey && proposal == null && generatedPrompt.isEmpty()) {
                        AiAssistantMode.BYOK_DIRECT
                    } else {
                        mode
                    },
                )
            }
        }.launchIn(viewModelScope)
    }

    override fun onIntent(intent: AiAssistantIntent) {
        when (intent) {
            is AiAssistantIntent.SetMode -> updateState { copy(mode = intent.mode, errorText = null) }
            is AiAssistantIntent.UpdateUserInput -> updateState { copy(userInput = intent.text, errorText = null) }
            is AiAssistantIntent.UpdatePastedResponse -> updateState { copy(pastedResponse = intent.text, errorText = null) }
            AiAssistantIntent.BuildZeroKeyPrompt -> launchGuarded {
                val ctx = contextBuilder.buildCompactContextJson()
                val prompt = ZeroKeyPromptBridge.buildAutonomousPrompt(
                    userInput = state.value.userInput,
                    contextJson = ctx,
                )
                updateState { copy(generatedPrompt = prompt, errorText = null) }
            }
            AiAssistantIntent.ParsePastedProposal -> {
                val parsed = ZeroKeyPromptBridge.parseProposalJson(state.value.pastedResponse)
                parsed.onSuccess { p ->
                    applyProposal(p)
                }.onFailure { err ->
                    updateState { copy(errorText = err.message ?: "خطا در خواندن JSON") }
                }
            }
            AiAssistantIntent.GenerateDirect -> launchGuarded {
                val apiKey = keyStore.readApiKey()
                if (apiKey.isNullOrBlank()) {
                    updateState { copy(errorText = "کلید API تنظیم نشده است؛ از تنظیمات وارد کنید یا از حالت کپی/پیست استفاده کنید.") }
                    return@launchGuarded
                }
                updateState { copy(isBusy = true, errorText = null) }
                val ctx = contextBuilder.buildCompactContextJson()
                val prompt = ZeroKeyPromptBridge.buildAutonomousPrompt(
                    userInput = state.value.userInput,
                    contextJson = ctx,
                )
                val cfg = keyStore.providerConfig.first()
                aiClient.generateProposal(cfg, apiKey, prompt)
                    .onSuccess { p -> applyProposal(p) }
                    .onFailure { err -> updateState { copy(isBusy = false, errorText = err.message ?: "خطا در دریافت پاسخ") } }
            }
            is AiAssistantIntent.ToggleGroupSelection -> updateState {
                copy(selectedGroupIndices = toggleIdx(selectedGroupIndices, intent.index))
            }
            is AiAssistantIntent.ToggleTaskSelection -> updateState {
                copy(selectedTaskIndices = toggleIdx(selectedTaskIndices, intent.index))
            }
            is AiAssistantIntent.ToggleUpdateSelection -> updateState {
                copy(selectedUpdateIndices = toggleIdx(selectedUpdateIndices, intent.index))
            }
            is AiAssistantIntent.ToggleDeleteSelection -> updateState {
                copy(selectedDeleteIndices = toggleIdx(selectedDeleteIndices, intent.index))
            }
            is AiAssistantIntent.ToggleGoalSelection -> updateState {
                copy(selectedGoalIndices = toggleIdx(selectedGoalIndices, intent.index))
            }
            is AiAssistantIntent.ToggleCardSelection -> updateState {
                copy(selectedCardIndices = toggleIdx(selectedCardIndices, intent.index))
            }
            is AiAssistantIntent.ToggleRescheduleSelection -> updateState {
                copy(selectedRescheduleIndices = toggleIdx(selectedRescheduleIndices, intent.index))
            }
            AiAssistantIntent.ConfirmAndExecute -> launchGuarded {
                val cur = state.value
                val prop = cur.proposal ?: return@launchGuarded
                updateState { copy(isBusy = true) }

                executor.executeApproved(
                    approvedGroups = prop.groupsToCreate.filterIndexed { i, _ -> i in cur.selectedGroupIndices },
                    approvedTasks = prop.tasksToCreate.filterIndexed { i, _ -> i in cur.selectedTaskIndices },
                    approvedUpdates = prop.tasksToUpdate.filterIndexed { i, _ -> i in cur.selectedUpdateIndices },
                    approvedDeletes = prop.tasksToDelete.filterIndexed { i, _ -> i in cur.selectedDeleteIndices },
                    approvedGoals = prop.goalsToCreate.filterIndexed { i, _ -> i in cur.selectedGoalIndices },
                    approvedFlashcards = prop.flashcardsToCreate.filterIndexed { i, _ -> i in cur.selectedCardIndices },
                    approvedReschedules = prop.reschedules.filterIndexed { i, _ -> i in cur.selectedRescheduleIndices },
                )
                    .onSuccess { res ->
                        val total = res.totalActionsCount
                        updateState {
                            copy(
                                isBusy = false,
                                proposal = null,
                                generatedPrompt = "",
                                pastedResponse = "",
                                userInput = "",
                            )
                        }
                        emitEffect(AiAssistantEffect.ShowMessage("${total.toPersianDigits()} عملیات هوشمند در برنامه اعمال شد"))
                        emitEffect(AiAssistantEffect.CloseSheet)
                    }
                    .onFailure { err ->
                        updateState { copy(isBusy = false, errorText = err.message ?: "خطا در اعمال تغییرات") }
                    }
            }
            AiAssistantIntent.ClearProposal -> updateState {
                copy(proposal = null, errorText = null)
            }
        }
    }

    private fun toggleIdx(set: Set<Int>, idx: Int): Set<Int> =
        if (idx in set) set - idx else set + idx

    private fun applyProposal(p: AiActionProposal) {
        updateState {
            copy(
                isBusy = false,
                proposal = p,
                selectedGroupIndices = p.groupsToCreate.indices.toSet(),
                selectedTaskIndices = p.tasksToCreate.indices.toSet(),
                selectedUpdateIndices = p.tasksToUpdate.indices.toSet(),
                selectedDeleteIndices = p.tasksToDelete.indices.toSet(),
                selectedGoalIndices = p.goalsToCreate.indices.toSet(),
                selectedCardIndices = p.flashcardsToCreate.indices.toSet(),
                selectedRescheduleIndices = p.reschedules.indices.toSet(),
                errorText = null,
            )
        }
    }
}
