package com.pulse.feature.errors

import com.pulse.ui.designsystem.PulseShapes
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.pulse.domain.model.ErrorCard
import com.pulse.domain.model.ReviewRating
import com.pulse.domain.text.bidiIsolate
import com.pulse.domain.text.toPersianDigits
import com.pulse.domain.text.toPersianSubject
import com.pulse.system.ErrorAttachmentStore

/**
 * G15: one-card-at-a-time review session. The queue is a snapshot of card ids taken at start
 * (reviewed cards leave the due list immediately, so the live list cannot drive the index).
 */
@Composable
internal fun ErrorReviewSession(
    queueIds: List<String>,
    cardsById: Map<String, ErrorCard>,
    attachmentStore: ErrorAttachmentStore,
    onRate: (ErrorCard, ReviewRating) -> Unit,
    onClose: () -> Unit,
) {
    var index by rememberSaveable { mutableIntStateOf(0) }
    var revealed by rememberSaveable { mutableStateOf(false) }
    var againCount by rememberSaveable { mutableIntStateOf(0) }
    var reviewedCount by rememberSaveable { mutableIntStateOf(0) }
    var showExitConfirm by remember { mutableStateOf(false) }
    val total = queueIds.size
    val current = queueIds.getOrNull(index)?.let(cardsById::get)
    val requestExit = {
        if (reviewedCount > 0 && index < total) showExitConfirm = true else onClose()
    }

    // Skip cards deleted elsewhere mid-session.
    LaunchedEffect(index, current == null) {
        if (index < total && current == null) index++
    }
    BackHandler(onBack = requestExit)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 112.dp)),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = requestExit) { Icon(Icons.Rounded.Close, contentDescription = "پایان مرور") }
            Text("جلسه مرور", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            Text(
                "${(index.coerceAtMost(total)).toPersianDigits()} از ${total.toPersianDigits()}",
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        LinearProgressIndicator(
            progress = { if (total == 0) 1f else index.coerceAtMost(total).toFloat() / total },
            modifier = Modifier.fillMaxWidth(),
        )

        if (index >= total) {
            SessionDone(reviewed = reviewedCount, again = againCount, onClose = onClose)
            return@Column
        }
        if (current == null) return@Column

        AnimatedContent(
            targetState = current,
            transitionSpec = {
                (slideInHorizontally { -it / 3 } + fadeIn()) togetherWith (slideOutHorizontally { it / 3 } + fadeOut())
            },
            contentKey = { it.id },
            modifier = Modifier.weight(1f),
            label = "reviewCard",
        ) { card ->
            Surface(
                shape = PulseShapes.Hero,
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxSize(),
            ) {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()).padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(card.subject.toPersianSubject().bidiIsolate(), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    Text(card.question.bidiIsolate(), style = MaterialTheme.typography.headlineSmall)
                    AnimatedVisibility(visible = revealed) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (card.note.isNotBlank()) {
                                Text(card.note.bidiIsolate(), style = MaterialTheme.typography.bodyLarge)
                            }
                            val file = remember(card.attachmentName) { attachmentStore.resolveLocalFile(card.attachmentName) }
                            if (file != null) {
                                AsyncImage(
                                    model = file,
                                    contentDescription = "عکس پیوست کارت",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.fillMaxWidth().height(240.dp).clip(RoundedCornerShape(16.dp)),
                                )
                            }
                        }
                    }
                }
            }
        }

        if (!revealed) {
            Button(onClick = { revealed = true }, modifier = Modifier.fillMaxWidth()) { Text("نمایش پاسخ") }
        } else {
            val rate: (ReviewRating) -> Unit = { rating ->
                onRate(current, rating)
                reviewedCount++
                if (rating == ReviewRating.AGAIN) againCount++
                revealed = false
                index++
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { rate(ReviewRating.AGAIN) }, modifier = Modifier.weight(1f)) { Text("دوباره") }
                FilledTonalButton(onClick = { rate(ReviewRating.HARD) }, modifier = Modifier.weight(1f)) { Text("سخت") }
                Button(onClick = { rate(ReviewRating.GOOD) }, modifier = Modifier.weight(1f)) { Text("بلدم") }
                FilledTonalButton(onClick = { rate(ReviewRating.EASY) }, modifier = Modifier.weight(1f)) { Text("آسان") }
            }
        }
    }

    if (showExitConfirm) {
        AlertDialog(
            onDismissRequest = { showExitConfirm = false },
            title = { Text("خروج از جلسه مرور؟") },
            text = { Text("هنوز ${(total - index).coerceAtLeast(0).toPersianDigits()} کارت باقی مانده است.") },
            confirmButton = {
                Button(
                    onClick = {
                        showExitConfirm = false
                        onClose()
                    },
                ) { Text("خروج") }
            },
            dismissButton = {
                TextButton(onClick = { showExitConfirm = false }) { Text("ادامه مرور") }
            },
        )
    }
}

@Composable
private fun SessionDone(reviewed: Int, again: Int, onClose: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(Icons.Rounded.CheckCircle, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(64.dp))
        Text("مرور امروز تمام شد", style = MaterialTheme.typography.headlineSmall)
        Text(
            "${reviewed.toPersianDigits()} کارت مرور شد" +
                if (again > 0) " · ${again.toPersianDigits()} کارت فردا دوباره می‌آید" else "",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        Button(onClick = onClose) { Text("بازگشت به جعبه خطا") }
    }
}
