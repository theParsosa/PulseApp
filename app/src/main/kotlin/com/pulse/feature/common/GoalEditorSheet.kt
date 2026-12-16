package com.pulse.feature.common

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pulse.domain.date.JalaliCalendar
import com.pulse.domain.model.GoalEvent
import com.pulse.domain.model.GoalKind
import com.pulse.ui.designsystem.PulseDatePickerDialog
import java.time.LocalDate
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun GoalEditorSheet(
    initialGoal: GoalEvent?,
    onDismiss: () -> Unit,
    onSave: (GoalEvent) -> Unit,
    onDelete: ((String) -> Unit)? = null,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by remember(initialGoal) { mutableStateOf(initialGoal?.title.orEmpty()) }
    var targetDate by remember(initialGoal) {
        mutableStateOf(initialGoal?.targetDate ?: LocalDate.now().plusDays(14).toString())
    }
    var kind by remember(initialGoal) { mutableStateOf(initialGoal?.kind ?: GoalKind.EXAM) }
    var showCountdown by remember(initialGoal) { mutableStateOf(initialGoal?.isPrimaryCountdown ?: true) }
    var notes by remember(initialGoal) { mutableStateOf(initialGoal?.notes.orEmpty()) }
    var showDatePicker by remember { mutableStateOf(false) }

    val parsedDate = remember(targetDate) {
        runCatching { LocalDate.parse(targetDate) }.getOrNull() ?: LocalDate.now().plusDays(14)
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
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = if (initialGoal == null) "افزودن رویداد یا آزمون" else "ویرایش هدف",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("عنوان رویداد") },
                placeholder = { Text("مثلاً: امتحان میان‌ترم، تحویل پروژه، آزمون") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = PulseShapes.Control,
            )

            Text("نوع هدف", style = MaterialTheme.typography.labelLarge)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(
                    GoalKind.EXAM to "آزمون",
                    GoalKind.DEADLINE to "ددلاین",
                    GoalKind.MILESTONE to "نقطه عطف",
                ).forEach { (gKind, label) ->
                    FilterChip(
                        selected = kind == gKind,
                        onClick = { kind = gKind },
                        label = { Text(label) },
                    )
                }
            }

            Text("تاریخ هدف", style = MaterialTheme.typography.labelLarge)
            Surface(
                onClick = { showDatePicker = true },
                shape = PulseShapes.Control,
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = JalaliCalendar.fromLocalDate(parsedDate).formatLongPersian(),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            Icons.Rounded.CalendarMonth,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = "انتخاب سریع",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("نمایش شمارش معکوس در داشبورد", style = MaterialTheme.typography.bodyMedium)
                Switch(checked = showCountdown, onCheckedChange = { showCountdown = it })
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("یادداشت (اختیاری)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = PulseShapes.Control,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (initialGoal != null && onDelete != null) {
                    OutlinedButton(
                        onClick = {
                            onDelete(initialGoal.id)
                            onDismiss()
                        },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "حذف")
                    }
                }
                Button(
                    onClick = {
                        val clean = title.trim()
                        if (clean.isEmpty()) return@Button
                        val now = System.currentTimeMillis()
                        onSave(
                            GoalEvent(
                                id = initialGoal?.id ?: "goal-${UUID.randomUUID()}",
                                title = clean,
                                targetDate = targetDate,
                                kind = kind,
                                isPrimaryCountdown = showCountdown,
                                notes = notes.trim(),
                                createdAt = initialGoal?.createdAt ?: now,
                                updatedAt = now,
                            ),
                        )
                        onDismiss()
                    },
                    enabled = title.trim().isNotEmpty(),
                    modifier = Modifier.weight(1f),
                    shape = CircleShape,
                ) {
                    Text(if (initialGoal == null) "ثبت رویداد" else "ذخیره")
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }

    if (showDatePicker) {
        PulseDatePickerDialog(
            initialDate = parsedDate,
            allowClear = false,
            title = "تاریخ هدف",
            onDismiss = { showDatePicker = false },
            onSelectDate = { picked ->
                if (picked != null) targetDate = picked.toString()
            },
        )
    }
}
