package com.pulse.feature.analytics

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
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pulse.domain.text.bidiIsolate
import com.pulse.domain.text.toPersianDigits
import com.pulse.ui.designsystem.reveal

@Composable
fun AnalyticsRoute(
    viewModel: AnalyticsViewModel,
    onShowMessage: (String) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is AnalyticsEffect.ShowMessage -> onShowMessage(effect.text)
                is AnalyticsEffect.ShowError -> onShowMessage(effect.error.userMessageFa)
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "distraction") {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("تعادل مطالعه و حواس‌پرتی امروز", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    if (!state.hasUsagePermission) {
                        Text(
                            "برای مقایسه زمان مطالعه با اپ‌های حواس‌پرت‌کن، دسترسی Usage Access را فعال کن.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Spacer(Modifier.height(8.dp))
                        Button(onClick = { viewModel.onIntent(AnalyticsIntent.RequestUsageAccess) }) {
                            Text("فعال‌سازی Usage Access")
                        }
                    } else {
                        Text(
                            "مطالعه ثبت‌شده: ${state.todayStudyMinutes.toPersianDigits()} دقیقه | حواس‌پرتی: ${state.distraction.totalDistractionMinutes.toPersianDigits()} دقیقه",
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        state.distraction.breakdown.forEach { app ->
                            Text(
                                "• ${app.appLabel.bidiIsolate()}: ${app.foregroundMinutes.toPersianDigits()} دقیقه",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }
            }
        }

        item(key = "medofast") {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("روند آزمون‌های Medofast", style = MaterialTheme.typography.titleMedium)
                    val mf = state.medofast
                    if (mf != null) {
                        Text(
                            "${mf.examTitle.orEmpty().bidiIsolate()} — نمره: ${mf.latestScore ?: "-"} | تراز/صدک: ${mf.latestPercentile ?: "-"}",
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    } else {
                        Text(
                            "آزمون‌های ثبت‌شده: ${state.mocks.size.toPersianDigits()}",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        }

        itemsIndexed(state.subjects, key = { _, s -> s.subject }) { idx, subj ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .reveal(idx),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(subj.subject.bidiIsolate(), style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${subj.completedTasks.toPersianDigits()}/${subj.totalTasks.toPersianDigits()} (${(subj.progressFraction * 100).toInt().toPersianDigits()}٪)",
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    LinearWavyProgressIndicator(
                        progress = { subj.progressFraction },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}
