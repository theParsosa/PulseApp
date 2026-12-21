package com.pulse.feature.ai

import com.pulse.domain.text.bidiIsolate
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.BorderStroke
import com.pulse.ui.designsystem.PulseShapes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pulse.domain.text.toPersianDigits
import com.pulse.domain.text.toPersianDuration

private val AUTONOMOUS_SUGGESTIONS = listOf(
    "وظایف عقب‌افتاده رو متعادل تو این هفته پخش کن",
    "امروز خیلی خسته‌ام، برنامه‌ام رو سبک‌تر کن",
    "یه گروه ورزش بساز و شنبه و سه‌شنبه باشگاه بذار",
    "از این سرفصل یه برنامه ۵ روزه بساز:",
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AiAssistantSheet(
    viewModel: AiAssistantViewModel,
    onOpenAiSettings: () -> Unit,
    onShowMessage: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    LaunchedEffect(Unit) {
        viewModel.effects.collect { eff ->
            when (eff) {
                is AiAssistantEffect.ShowMessage -> onShowMessage(eff.text)
                AiAssistantEffect.CloseSheet -> onDismiss()
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("دستیار هوشمند شخصی", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                TextButton(onClick = onOpenAiSettings) {
                    Text(if (state.hasApiKey) "تنظیمات کلید" else "اتصال کلید API")
                }
            }

            // Mode switcher pill dock (RTL-safe)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(
                    AiAssistantMode.BYOK_DIRECT to "دستیار مستقیم \u2066(BYOK)\u2069",
                    AiAssistantMode.ZERO_KEY_BRIDGE to "بدون کلید (کپی/پیست)",
                ).forEach { (m, label) ->
                    val selected = state.mode == m
                    Surface(
                        onClick = { viewModel.onIntent(AiAssistantIntent.SetMode(m)) },
                        shape = CircleShape,
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                        border = if (selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    ) {
                        Text(
                            text = label.bidiIsolate(),
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 14.dp),
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            val proposal = state.proposal
            if (proposal != null) {
                Surface(
                    shape = PulseShapes.Control,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = proposal.summaryFa.bidiIsolate(),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(12.dp),
                    )
                }

                if (proposal.groupsToCreate.isNotEmpty()) {
                    Text("گروه‌های جدید", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 4.dp))
                    proposal.groupsToCreate.forEachIndexed { idx, g ->
                        ProposalCheckRow(
                            checked = idx in state.selectedGroupIndices,
                            onToggle = { viewModel.onIntent(AiAssistantIntent.ToggleGroupSelection(idx)) },
                            title = g.name,
                            subtitle = "ایجاد گروه جدید",
                        )
                    }
                }

                if (proposal.tasksToCreate.isNotEmpty()) {
                    Text("وظایف جدید", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 4.dp))
                    proposal.tasksToCreate.forEachIndexed { idx, t ->
                        ProposalCheckRow(
                            checked = idx in state.selectedTaskIndices,
                            onToggle = { viewModel.onIntent(AiAssistantIntent.ToggleTaskSelection(idx)) },
                            title = t.title,
                            subtitle = "${t.subjectName ?: "عمومی"} · ${t.estimatedMinutes.toPersianDuration()} · ${t.priority}",
                        )
                    }
                }

                if (proposal.tasksToUpdate.isNotEmpty()) {
                    Text("ویرایش وظایف", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 4.dp))
                    proposal.tasksToUpdate.forEachIndexed { idx, u ->
                        ProposalCheckRow(
                            checked = idx in state.selectedUpdateIndices,
                            onToggle = { viewModel.onIntent(AiAssistantIntent.ToggleUpdateSelection(idx)) },
                            title = u.title ?: "به‌روزرسانی وظیفه",
                            subtitle = u.reason.ifBlank { listOfNotNull(u.scheduledDate, u.scheduledTime, u.priority).joinToString(" · ") },
                        )
                    }
                }

                if (proposal.tasksToDelete.isNotEmpty()) {
                    Text("حذف وظایف", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 4.dp))
                    proposal.tasksToDelete.forEachIndexed { idx, d ->
                        ProposalCheckRow(
                            checked = idx in state.selectedDeleteIndices,
                            onToggle = { viewModel.onIntent(AiAssistantIntent.ToggleDeleteSelection(idx)) },
                            title = d.title.ifBlank { d.itemId },
                            subtitle = d.reason.ifBlank { "حذف از برنامه" },
                        )
                    }
                }

                if (proposal.goalsToCreate.isNotEmpty()) {
                    Text("اهداف جدید", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 4.dp))
                    proposal.goalsToCreate.forEachIndexed { idx, g ->
                        ProposalCheckRow(
                            checked = idx in state.selectedGoalIndices,
                            onToggle = { viewModel.onIntent(AiAssistantIntent.ToggleGoalSelection(idx)) },
                            title = g.title,
                            subtitle = "تاریخ هدف: ${g.targetDate.toPersianDigits()}",
                        )
                    }
                }

                if (proposal.flashcardsToCreate.isNotEmpty()) {
                    Text("کارت‌های مرور پیشنهادی", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 4.dp))
                    proposal.flashcardsToCreate.forEachIndexed { idx, c ->
                        ProposalCheckRow(
                            checked = idx in state.selectedCardIndices,
                            onToggle = { viewModel.onIntent(AiAssistantIntent.ToggleCardSelection(idx)) },
                            title = c.question,
                            subtitle = "${c.subjectName} · ${c.answer}",
                        )
                    }
                }

                if (proposal.reschedules.isNotEmpty()) {
                    Text("جابه‌جایی زمانی", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 4.dp))
                    proposal.reschedules.forEachIndexed { idx, r ->
                        ProposalCheckRow(
                            checked = idx in state.selectedRescheduleIndices,
                            onToggle = { viewModel.onIntent(AiAssistantIntent.ToggleRescheduleSelection(idx)) },
                            title = "تاریخ جدید: ${r.newScheduledDate.toPersianDigits()}",
                            subtitle = r.reason,
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = { viewModel.onIntent(AiAssistantIntent.ClearProposal) },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        shape = CircleShape,
                    ) {
                        Text("بازگشت", maxLines = 1)
                    }
                    if (state.totalSelectedCount > 0) {
                        Button(
                            onClick = { viewModel.onIntent(AiAssistantIntent.ConfirmAndExecute) },
                            enabled = !state.isBusy,
                            modifier = Modifier.weight(1.5f).heightIn(min = 48.dp),
                            shape = CircleShape,
                        ) {
                            Text("تایید و اعمال (${state.totalSelectedCount.toPersianDigits()} مورد)", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            } else {
                Text(
                    text = "هر کاری که می‌خواهی به زبان خودت بنویس؛ دستیار خودش تشخیص می‌دهد چه تغییراتی بدهد:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    AUTONOMOUS_SUGGESTIONS.forEach { sample ->
                        AssistChip(
                            onClick = { viewModel.onIntent(AiAssistantIntent.UpdateUserInput(sample)) },
                            label = { Text(sample, style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }

                OutlinedTextField(
                    value = state.userInput,
                    onValueChange = { viewModel.onIntent(AiAssistantIntent.UpdateUserInput(it)) },
                    label = { Text("چه کمکی از دستم برمی‌آد؟") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth(),
                    shape = PulseShapes.Control,
                )

                state.errorText?.let { err ->
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }

                Text(
                    text = if (state.mode == AiAssistantMode.BYOK_DIRECT) {
                        "فقط عنوان وظیفه‌ها، گروه‌ها و زمان‌بندی برای سرویس AI تو ارسال می‌شه؛ کلید API و پیوست‌ها هرگز ارسال نمی‌شن و هیچ تغییری بدون تأیید تو اعمال نمی‌شه."
                    } else {
                        "فقط خلاصه وظیفه‌ها و زمان‌بندی در پرامپت کپی می‌شه؛ هیچ تغییری بدون تأیید تو اعمال نمی‌شه."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                if (state.mode == AiAssistantMode.BYOK_DIRECT) {
                    Button(
                        onClick = { viewModel.onIntent(AiAssistantIntent.GenerateDirect) },
                        enabled = !state.isBusy && state.userInput.isNotBlank(),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        shape = CircleShape,
                    ) {
                        if (state.isBusy) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                        }
                        Text("اجرا و پیشنهاد هوشمند")
                    }
                } else {
                    OutlinedButton(
                        onClick = { viewModel.onIntent(AiAssistantIntent.BuildZeroKeyPrompt) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        shape = CircleShape,
                    ) {
                        Text("۱. ساخت پرامپت هوشمند")
                    }

                    if (state.generatedPrompt.isNotBlank()) {
                        Surface(
                            shape = PulseShapes.Control,
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "پرامپت آماده شد؛ کپی کن و در ChatGPT/Gemini پیست کن.",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(onClick = {
                                    clipboard.setText(AnnotatedString(state.generatedPrompt))
                                    onShowMessage("پرامپت کپی شد")
                                }) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("کپی")
                                }
                            }
                        }

                        OutlinedTextField(
                            value = state.pastedResponse,
                            onValueChange = { viewModel.onIntent(AiAssistantIntent.UpdatePastedResponse(it)) },
                            label = { Text("۲. پاسخ JSON دریافت‌شده را اینجا پیست کن") },
                            minLines = 3,
                            maxLines = 6,
                            modifier = Modifier.fillMaxWidth(),
                            shape = PulseShapes.Control,
                        )

                        Button(
                            onClick = { viewModel.onIntent(AiAssistantIntent.ParsePastedProposal) },
                            enabled = state.pastedResponse.isNotBlank(),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            shape = CircleShape,
                        ) {
                            Text("۳. بررسی و پیش‌نمایش تغییرات")
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun ProposalCheckRow(
    checked: Boolean,
    onToggle: () -> Unit,
    title: String,
    subtitle: String,
) {
    Surface(
        onClick = onToggle,
        shape = PulseShapes.Chip,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(start = 4.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(checked = checked, onCheckedChange = { onToggle() })
            Column(modifier = Modifier.weight(1f)) {
                Text(title.bidiIsolate(), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (subtitle.isNotBlank()) {
                    Text(
                        subtitle.bidiIsolate(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
