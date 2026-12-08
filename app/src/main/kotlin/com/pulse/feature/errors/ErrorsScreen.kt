package com.pulse.feature.errors

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.pulse.domain.model.ReviewRating
import com.pulse.domain.text.bidiIsolate
import com.pulse.domain.text.toPersianDigits
import com.pulse.system.ErrorAttachmentStore
import com.pulse.ui.designsystem.RollingCounter
import com.pulse.ui.designsystem.reveal
import com.pulse.ui.designsystem.springClick

@Composable
fun ErrorsRoute(
    viewModel: ErrorsViewModel,
    attachmentStore: ErrorAttachmentStore,
    onShowMessage: (String) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is ErrorsEffect.ShowMessage -> onShowMessage(effect.text)
                is ErrorsEffect.ShowError -> onShowMessage(effect.error.userMessageFa)
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text("جعبه خطا و مرور SM-2", style = MaterialTheme.typography.titleLarge)
                    RollingCounter(
                        text = "${state.dueCards.size.toPersianDigits()} کارت آماده مرور امروز",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Button(
                    onClick = { viewModel.onIntent(ErrorsIntent.OpenCapture(true)) },
                    modifier = Modifier.springClick { viewModel.onIntent(ErrorsIntent.OpenCapture(true)) },
                ) {
                    Icon(Icons.Rounded.AddAPhoto, contentDescription = null)
                    Text(" ثبت خطا")
                }
            }
        }

        itemsIndexed(state.dueCards, key = { _, card -> card.id }) { idx, card ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateItem()
                    .reveal(idx),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(card.subject.bidiIsolate(), style = MaterialTheme.typography.labelLarge)
                        IconButton(onClick = { viewModel.onIntent(ErrorsIntent.Delete(card)) }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "حذف")
                        }
                    }
                    Text(card.question.bidiIsolate(), style = MaterialTheme.typography.titleMedium)
                    if (card.note.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(card.note.bidiIsolate(), style = MaterialTheme.typography.bodyMedium)
                    }
                    if (card.attachmentName != null) {
                        Spacer(Modifier.height(8.dp))
                        val file = attachmentStore.resolveLocalFile(card.attachmentName)
                        if (file != null) {
                            AsyncImage(
                                model = file,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(140.dp)
                                    .clip(RoundedCornerShape(16.dp)),
                            )
                        } else {
                            Text(
                                "تصویر روی دستگاه مبدا ذخیره شده است",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { viewModel.onIntent(ErrorsIntent.Review(card, ReviewRating.AGAIN)) }) {
                            Text("دوباره")
                        }
                        FilledTonalButton(onClick = { viewModel.onIntent(ErrorsIntent.Review(card, ReviewRating.HARD)) }) {
                            Text("سخت")
                        }
                        Button(onClick = { viewModel.onIntent(ErrorsIntent.Review(card, ReviewRating.GOOD)) }) {
                            Text("بلدم")
                        }
                    }
                }
            }
        }
    }

    if (state.isCaptureOpen) {
        SnapErrorDialog(
            defaultSubject = state.defaultSubject,
            onDismiss = { viewModel.onIntent(ErrorsIntent.OpenCapture(false)) },
            onSave = { subj, q, note, uri ->
                viewModel.onIntent(ErrorsIntent.AddCard(subj, q, note, uri))
            },
        )
    }
}

@Composable
private fun SnapErrorDialog(
    defaultSubject: String,
    onDismiss: () -> Unit,
    onSave: (String, String, String, Uri?) -> Unit,
) {
    var subject by remember(defaultSubject) { mutableStateOf(defaultSubject) }
    var question by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var pickedUri by remember { mutableStateOf<Uri?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) pickedUri = uri
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("ثبت سریع اشتباه (Snap & Tag)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = subject, onValueChange = { subject = it }, label = { Text("درس") })
                OutlinedTextField(value = question, onValueChange = { question = it }, label = { Text("نکته یا سوال") })
                OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("توضیح کوتاه") })
                OutlinedButton(onClick = {
                    picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }) {
                    Text(if (pickedUri == null) "افزودن عکس از گالری" else "عکس انتخاب شد ✓")
                }
            }
        },
        confirmButton = {
            Button(
                enabled = question.isNotBlank() || pickedUri != null,
                onClick = { onSave(subject, question.ifBlank { "نکته تصویری" }, note, pickedUri) },
            ) {
                Text("ذخیره")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("لغو") }
        },
    )
}
