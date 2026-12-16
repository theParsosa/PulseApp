package com.pulse.feature.errors

import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material3.OutlinedCard
import androidx.compose.foundation.BorderStroke
import com.pulse.ui.designsystem.PulseShapes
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.pulse.domain.model.ErrorCard
import com.pulse.domain.model.ReviewRating
import com.pulse.domain.text.bidiIsolate
import com.pulse.domain.text.toPersianDigits
import com.pulse.domain.text.toPersianSubject
import com.pulse.system.ErrorAttachmentStore
import com.pulse.ui.designsystem.RollingCounter
import com.pulse.ui.designsystem.reveal
import com.pulse.ui.designsystem.segmentedItemShape
import com.pulse.ui.designsystem.springClick

@Composable
fun ErrorsRoute(
    viewModel: ErrorsViewModel,
    attachmentStore: ErrorAttachmentStore,
    onShowMessage: (String) -> Unit,
    onShowUndo: (String, () -> Unit) -> Unit = { text, _ -> onShowMessage(text) },
    embedded: Boolean = false,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var showAll by remember { mutableStateOf(false) }
    var selectedSubject by remember { mutableStateOf<String?>(null) }
    // G15: snapshot of due-card ids for the one-at-a-time review session; null = list mode.
    var reviewQueue by rememberSaveable { mutableStateOf<List<String>?>(null) }
    var showPickTaskSheet by remember { mutableStateOf(false) }

    val baseList = if (showAll) state.allCards else state.dueCards
    val subjects = remember(state.allCards, state.availableSubjects) {
        (state.availableSubjects + state.allCards.map { it.subject }).distinct()
    }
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

    val reviewTargets = remember(state.dueCards, selectedSubject) {
        if (selectedSubject == null) state.dueCards else state.dueCards.filter { it.subject == selectedSubject }
    }
    val cardsById = remember(state.allCards) { state.allCards.associateBy { it.id } }
    reviewQueue?.let { queue ->
        ErrorReviewSession(
            queueIds = queue,
            cardsById = cardsById,
            attachmentStore = attachmentStore,
            onRate = { card, rating -> viewModel.onIntent(ErrorsIntent.Review(card, rating)) },
            onClose = { reviewQueue = null },
        )
        return
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .then(if (embedded) Modifier else Modifier.statusBarsPadding()),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = if (embedded) 4.dp else 12.dp,
            bottom = 112.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        item(key = "header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text("جعبه مرور", style = MaterialTheme.typography.headlineSmall)
                    RollingCounter(
                        text = "${state.reviewItems.size.toPersianDigits()} وظیفه مروری · ${state.dueCards.size.toPersianDigits()} کارت سررسید",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Button(
                    onClick = { viewModel.onIntent(ErrorsIntent.OpenCapture(true)) },
                ) {
                    Icon(Icons.Rounded.AddAPhoto, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
                    Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                    Text("کارت جدید")
                }
            }
        }

        // Review Tasks Section (Spaced-repetition scheduling directly onto daily plan)
        item(key = "review-tasks-header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(Icons.Rounded.Style, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                    Text("وظایف مروری", style = MaterialTheme.typography.titleMedium)
                }
                TextButton(onClick = { showPickTaskSheet = true }) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("افزودن وظیفه")
                }
            }
        }

        if (state.reviewItems.isEmpty()) {
            item(key = "review-tasks-empty") {
                Surface(
                    shape = PulseShapes.Control,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp),
                ) {
                    Text(
                        text = "هر وظیفه‌ای را که می‌خواهی در فواصل منظم مرور کنی از بالا انتخاب کن تا بتوانی با یک ضربه در روزهای آینده زمان‌بندی‌اش کنی.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp),
                    )
                }
            }
        } else {
            itemsIndexed(
                items = state.reviewItems,
                key = { _, item -> "revitem-${item.id}" },
            ) { idx, item ->
                Surface(
                    shape = segmentedItemShape(idx, state.reviewItems.size),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = item.title.bidiIsolate(),
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(
                                onClick = { viewModel.onIntent(ErrorsIntent.ToggleItemReviewMode(item, false)) },
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "حذف از جعبه مرور", modifier = Modifier.size(20.dp))
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            listOf(1, 3, 7, 14, 30).forEach { days ->
                                FilterChip(
                                    selected = false,
                                    onClick = { viewModel.onIntent(ErrorsIntent.ScheduleNextSpacedReview(item, days)) },
                                    leadingIcon = { Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(14.dp)) },
                                    label = { Text("${days.toPersianDigits()} روز بعد") },
                                )
                            }
                        }
                    }
                }
            }
            item(key = "rev-spacer") { Spacer(Modifier.height(10.dp)) }
        }

        item(key = "filters") {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(bottom = 10.dp),
            ) {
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
                        label = { Text(subj.toPersianSubject().bidiIsolate()) },
                    )
                }
            }
        }

        if (reviewTargets.isNotEmpty()) {
            item(key = "review-cta") {
                Button(
                    onClick = { reviewQueue = ArrayList(reviewTargets.map { it.id }) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp),
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
                    Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                    Text("شروع جلسه مرور · ${reviewTargets.size.toPersianDigits()} کارت")
                }
            }
        }

        if (visibleCards.isEmpty()) {
            item(key = "empty") {
                OutlinedCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = PulseShapes.Card,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text("کارت مروری در این فیلتر نیست", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "با «کارت جدید» یا «افزودن وظیفه» موارد مروری خود را اضافه کن.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }

        itemsIndexed(
            items = visibleCards,
            key = { _, card -> card.id },
            contentType = { _, _ -> "error-card" },
        ) { idx, card ->
            var pendingDelete by remember { mutableStateOf(false) }
            FlipErrorCard(
                card = card,
                shape = segmentedItemShape(idx, visibleCards.size),
                attachmentStore = attachmentStore,
                onReview = { rating -> viewModel.onIntent(ErrorsIntent.Review(card, rating)) },
                onDelete = { pendingDelete = true },
                modifier = Modifier
                    .animateItem()
                    .reveal(idx),
            )
            if (pendingDelete) {
                AlertDialog(
                    onDismissRequest = { pendingDelete = false },
                    title = { Text("حذف کارت خطا؟") },
                    text = { Text("«${card.question.bidiIsolate()}» حذف می‌شود.") },
                    confirmButton = {
                        Button(
                            onClick = {
                                pendingDelete = false
                                viewModel.onIntent(ErrorsIntent.Delete(card))
                            },
                        ) { Text("حذف") }
                    },
                    dismissButton = {
                        TextButton(onClick = { pendingDelete = false }) { Text("انصراف") }
                    },
                )
            }
        }
    }

    if (state.isCaptureOpen) {
        ErrorCaptureSheet(
            subjects = subjects,
            defaultSubject = state.defaultSubject,
            attachmentStore = attachmentStore,
            onDismiss = { viewModel.onIntent(ErrorsIntent.OpenCapture(false)) },
            onSave = { subj, q, note, uri ->
                viewModel.onIntent(ErrorsIntent.AddCard(subj, q, note, uri))
            },
        )
    }

    if (showPickTaskSheet) {
        val candidates = remember(state.allStudyItems) {
            state.allStudyItems.filter { !it.isReviewItem }
        }
        PickTaskForReviewSheet(
            candidates = candidates,
            onPick = { item ->
                viewModel.onIntent(ErrorsIntent.ToggleItemReviewMode(item, true))
                showPickTaskSheet = false
            },
            onDismiss = { showPickTaskSheet = false },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PickTaskForReviewSheet(
    candidates: List<com.pulse.domain.model.StudyItem>,
    onPick: (com.pulse.domain.model.StudyItem) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("انتخاب وظیفه برای جعبه مرور", style = MaterialTheme.typography.titleLarge)
            if (candidates.isEmpty()) {
                Text(
                    text = "همه وظایف فعلی در جعبه مرور هستند یا هنوز وظیفه‌ای نساخته‌اید.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                candidates.take(20).forEachIndexed { idx, item ->
                    Surface(
                        onClick = { onPick(item) },
                        shape = segmentedItemShape(idx, candidates.take(20).size, outer = 16.dp, inner = 6.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(item.title.bidiIsolate(), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            Text("افزودن", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun FlipErrorCard(
    card: ErrorCard,
    shape: Shape,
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
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = if (flipped) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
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
                Text(
                    card.subject.toPersianSubject().bidiIsolate(),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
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
                    val file = remember(card.attachmentName) { attachmentStore.resolveLocalFile(card.attachmentName) }
                    if (file != null) {
                        AsyncImage(
                            model = file,
                            contentDescription = "عکس پیوست کارت",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(150.dp)
                                .clip(PulseShapes.Control),
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { onReview(ReviewRating.AGAIN) }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text("دوباره", maxLines = 1) }
                    FilledTonalButton(onClick = { onReview(ReviewRating.HARD) }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text("سخت", maxLines = 1) }
                    Button(onClick = { onReview(ReviewRating.GOOD) }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text("بلدم", maxLines = 1) }
                }
            }
        }
    }
}
