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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.pulse.domain.model.Subject
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SubjectManagerSheet(
    initialSubject: Subject?,
    existingCount: Int,
    onDismiss: () -> Unit,
    onSave: (Subject) -> Unit,
    onArchive: ((Subject) -> Unit)? = null,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by remember(initialSubject) { mutableStateOf(initialSubject?.name.orEmpty()) }
    var colorTokenIndex by remember(initialSubject) { mutableStateOf(initialSubject?.colorTokenIndex ?: 0) }
    var iconToken by remember(initialSubject) { mutableStateOf(initialSubject?.iconKey ?: "book") }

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
                text = if (initialSubject == null) "موضوع جدید" else "ویرایش موضوع",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("نام گروه یا دسته‌بندی") },
                placeholder = { Text("مثلاً: ریاضی، زبان، فیزیولوژی") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = PulseShapes.Control,
            )

            Text("رنگ برچسب", style = MaterialTheme.typography.labelLarge)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SUBJECT_COLOR_TOKENS.forEach { (tokenIdx, label) ->
                    val palette = subjectPaletteFor(tokenIdx)
                    val selected = colorTokenIndex == tokenIdx
                    Surface(
                        onClick = { colorTokenIndex = tokenIdx },
                        shape = CircleShape,
                        color = palette.container,
                        border = if (selected) {
                            androidx.compose.foundation.BorderStroke(2.dp, palette.accent)
                        } else {
                            null
                        },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (selected) {
                                Icon(
                                    Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = palette.onContainer,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.onContainer,
                            )
                        }
                    }
                }
            }

            Text("آیکون", style = MaterialTheme.typography.labelLarge)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SUBJECT_ICON_TOKENS.forEach { (token, icon) ->
                    FilterChip(
                        selected = iconToken == token,
                        onClick = { iconToken = token },
                        label = {
                            Icon(
                                imageVector = icon,
                                contentDescription = token,
                                modifier = Modifier.size(18.dp),
                            )
                        },
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (initialSubject != null && onArchive != null) {
                    OutlinedButton(
                        onClick = {
                            onArchive(initialSubject.copy(isArchived = !initialSubject.isArchived, updatedAt = System.currentTimeMillis()))
                            onDismiss()
                        },
                    ) {
                        Icon(Icons.Rounded.Archive, contentDescription = null)
                    }
                }
                Button(
                    onClick = {
                        val clean = title.trim()
                        if (clean.isEmpty()) return@Button
                        val now = System.currentTimeMillis()
                        onSave(
                            Subject(
                                id = initialSubject?.id ?: "sub-${UUID.randomUUID()}",
                                name = clean,
                                colorTokenIndex = colorTokenIndex,
                                iconKey = iconToken,
                                sortOrder = initialSubject?.sortOrder ?: existingCount,
                                isArchived = initialSubject?.isArchived ?: false,
                                createdAt = initialSubject?.createdAt ?: now,
                                updatedAt = now,
                            ),
                        )
                        onDismiss()
                    },
                    enabled = title.trim().isNotEmpty(),
                    modifier = Modifier.weight(1f),
                    shape = CircleShape,
                ) {
                    Text(if (initialSubject == null) "افزودن موضوع" else "ذخیره")
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}
