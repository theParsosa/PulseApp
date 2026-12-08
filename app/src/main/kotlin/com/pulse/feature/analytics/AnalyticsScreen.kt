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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pulse.domain.text.bidiIsolate
import com.pulse.domain.text.toPersianDigits
import com.pulse.ui.designsystem.RollingCounter
import com.pulse.ui.designsystem.reveal

@Composable
fun AnalyticsRoute(
    viewModel: AnalyticsViewModel,
    onOpenSettings: () -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var showAddMock by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is AnalyticsEffect.ShowMessage -> onShowMessage(effect.text)
                is AnalyticsEffect.ShowError -> onShowMessage(effect.error.userMessageFa)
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
                Text("تحلیل و آمار پیشرفت", style = MaterialTheme.typography.headlineSmall)
                IconButton(onClick = onOpenSettings) {
                    Icon(Icons.Rounded.Settings, contentDescription = "تنظیمات")
                }
            }
        }

        item(key = "overall") {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
            ) {
                Row(
                    modifier = Modifier.padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    CircularWavyProgressIndicator(
                        progress = { state.overallFraction },
                        modifier = Modifier.size(64.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text("پیشرفت کل برنامه", style = MaterialTheme.typography.titleMedium)
                        RollingCounter(
                            text = "${state.overallDoneTasks.toPersianDigits()} از ${state.overallTotalTasks.toPersianDigits()} تسک (${(state.overallFraction * 100).toInt().toPersianDigits()}٪)",
                            style = MaterialTheme.typography.titleLarge,
                        )
                        val doneHours = state.overallDoneMinutes / 60
                        val totalHours = state.overallTotalMinutes / 60
                        Text(
                            text = "${doneHours.toPersianDigits()} از ${totalHours.toPersianDigits()} ساعت مطالعه",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        }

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
                            "مطالعه: ${state.todayStudyMinutes.toPersianDigits()} دقیقه | حواس‌پرتی: ${state.distraction.totalDistractionMinutes.toPersianDigits()} دقیقه",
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("آزمون‌های Medofast و آزمایشی", style = MaterialTheme.typography.titleMedium)
                        TextButton(onClick = { showAddMock = true }) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text(" ثبت آزمون")
                        }
                    }
                    val mf = state.medofast
                    if (mf != null) {
                        Text(
                            "${mf.examTitle.orEmpty().bidiIsolate()} — نمره: ${mf.latestScore ?: "-"} | صدک: ${mf.latestPercentile ?: "-"}",
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                    state.mocks.takeLast(3).forEach { mock ->
                        Text(
                            "• ${mock.title.bidiIsolate()}: ${mock.scorePercent}٪",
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

    if (showAddMock) {
        var title by remember { mutableStateOf("") }
        var score by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddMock = false },
            title = { Text("ثبت نتیجه آزمون آزمایشی") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("عنوان آزمون") })
                    OutlinedTextField(value = score, onValueChange = { score = it }, label = { Text("درصد (مثلاً 72.5)") })
                }
            },
            confirmButton = {
                Button(
                    enabled = title.isNotBlank() && score.toDoubleOrNull() != null,
                    onClick = {
                        viewModel.onIntent(AnalyticsIntent.AddManualMock(title.trim(), score.toDouble()))
                        showAddMock = false
                    },
                ) { Text("ثبت") }
            },
            dismissButton = {
                TextButton(onClick = { showAddMock = false }) { Text("لغو") }
            },
        )
    }
}
