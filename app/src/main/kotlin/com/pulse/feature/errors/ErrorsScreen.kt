package com.pulse.feature.errors

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.pulse.domain.model.ErrorCard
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
    onShowUndo: (String, () -> Unit) -> Unit = { text, _ -> onShowMessage(text) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var showAll by remember { mutableStateOf(false) }
    var selectedSubject by remember { mutableStateOf<String?>(null) }

    val baseList = if (showAll) state.allCards else state.dueCards
    val subjects = remember(state.allCards) { state.allCards.map { it.subject }.distinct() }
    val visibleCards = remember(baseList, selectedSubject) {
        if (selectedSubject == null) baseList else baseList.filter { it.subject == selectedSubject }
    }

    LaunchedEffect(Unit) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is ErrorsEffect.ShowMessage -> onShowMessage(effect.text)
                is ErrorsEffect.ShowUndo -> onShowUndo(effect.text) { viewModel.onIntent(effect.undo) }
                is ErrorsEffect.ShowError -> onShowMessage(effect.error.userMessageFa)
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text("جعبه خطا و مرور SM-2", style = MaterialTheme.typography.headlineSmall)
                    RollingCounter(
                        text = "${state.dueCards.size.toPersianDigits()} سررسید امروز · کل: ${state.allCards.size.toPersianDigits()}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Button(
                    onClick = { viewModel.onIntent(ErrorsIntent.OpenCapture(true)) },
                ) {
                    Icon(Icons.Rounded.AddAPhoto, contentDescription = null)
                    Text(" ثبت خطا")
                }
            }
        }

        item(key = "filters") {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = !showAll,
                        onClick = { showAll = false },
                        label = { Text("مرور امروز (${state.dueCards.size.toPersianDigits()})") },
                    )
                }
                item {
                    FilterChip(
                        selected = showAll,
                        onClick = { showAll = true },
                        label = { Text("همه کارت‌ها (${state.allCards.size.toPersianDigits()})") },
                    )
                }
                items(subjects) { subj ->
                    FilterChip(
                        selected = selectedSubject == subj,
                        onClick = { selectedSubject = if (selectedSubject == subj) null else subj },
                        label = { Text(subj.bidiIsolate()) },
                    )
                }
            }
        }

        if (visibleCards.isEmpty()) {
            item(key = "empty") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text("کارت خطایی برای این فیلتر نیست", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "با دکمه «ثبت خطا» یا میانبر Snap & Tag عکس یا نکته تست‌های غلطت را اضافه کن.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        itemsIndexed(visibleCards, key = { _, card -> card.id }) { idx, card ->
            FlipErrorCard(
                card = card,
                attachmentStore = attachmentStore,
                onReview = { rating -> viewModel.onIntent(ErrorsIntent.Review(card, rating)) },
                onDelete = { viewModel.onIntent(ErrorsIntent.Delete(card)) },
                modifier = Modifier
                    .animateItem()
                    .reveal(idx),
            )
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
private fun FlipErrorCard(
    card: ErrorCard,
    attachmentStore: ErrorAttachmentStore,
    onReview: (ReviewRating) -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var flipped by remember(card.id) { mutableStateOf(false) }
    val rotation by animateFloatAsState(
        targetValue = if (flipped) 180f else 0f,
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "flipRotation",
    )

    Card(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                rotationY = rotation
                cameraDistance = 12f * density
            }
            .springClick { flipped = !flipped },
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (flipped) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainer,
        ),
    ) {
        val isBack = rotation > 90f
        Column(
            modifier = Modifier
                .padding(16.dp)
                .graphicsLayer { rotationY = if (isBack) 180f else 0f },
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(card.subject.bidiIsolate(), style = MaterialTheme.typography.labelLarge)
                Row {
                    IconButton(onClick = { flipped = !flipped }) {
                        Icon(Icons.Rounded.Flip, contentDescription = "برگرداندن کارت")
                    }
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Rounded.Delete, contentDescription = "حذف")
                    }
                }
            }

            if (!isBack) {
                Text(card.question.bidiIsolate(), style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                Text(
                    "برای دیدن پاسخ و عکس ضربه بزن",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                if (card.note.isNotBlank()) {
                    Text(card.note.bidiIsolate(), style = MaterialTheme.typography.bodyLarge)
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
                                .height(150.dp)
                                .clip(RoundedCornerShape(16.dp)),
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { onReview(ReviewRating.AGAIN) }) { Text("دوباره") }
                    FilledTonalButton(onClick = { onReview(ReviewRating.HARD) }) { Text("سخت") }
                    Button(onClick = { onReview(ReviewRating.GOOD) }) { Text("بلدم") }
                }
            }
        }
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
                OutlinedTextField(value = question, onValueChange = { question = it }, label = { Text("سوال یا کلیدواژه") })
                OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("پاسخ و نکته") })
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
