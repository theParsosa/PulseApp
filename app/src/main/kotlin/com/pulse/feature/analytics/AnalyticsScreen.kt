package com.pulse.feature.analytics

import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material3.VerticalDivider
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.border
import com.pulse.ui.designsystem.PulseShapes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.CalendarViewMonth
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pulse.domain.engine.StudyRhythmReport
import com.pulse.domain.engine.WeeklyInsight
import com.pulse.domain.text.bidiIsolate
import com.pulse.domain.text.toPersianDuration
import com.pulse.domain.text.toPersianDigits
import com.pulse.domain.text.toPersianDurationCompact
import com.pulse.ui.designsystem.RollingCounter
import com.pulse.ui.designsystem.StudyStoryData
import com.pulse.ui.designsystem.StudyStorySheet
import com.pulse.ui.designsystem.expressiveMotif
import com.pulse.ui.designsystem.reveal
import com.pulse.ui.designsystem.segmentedItemShape
import com.pulse.ui.designsystem.tabular

@Composable
fun AnalyticsRoute(
    viewModel: AnalyticsViewModel,
    onOpenSettings: () -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var showAddMock by remember { mutableStateOf(false) }
    var showStorySheet by remember { mutableStateOf(false) }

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
                Text("تحلیل و آمار پیشرفت", style = MaterialTheme.typography.headlineSmall)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    FilledTonalButton(
                        onClick = { showStorySheet = true },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoStories,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("کارت خلاصه", style = MaterialTheme.typography.labelLarge)
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Rounded.Settings, contentDescription = "تنظیمات")
                    }
                }
            }
        }

        item(key = "overall") {
            val cs = MaterialTheme.colorScheme
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp),
                shape = PulseShapes.Hero,
                colors = CardDefaults.cardColors(containerColor = cs.primaryContainer),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .expressiveMotif(
                            shape = MaterialShapes.Clover8Leaf,
                            color = cs.onPrimaryContainer,
                            size = 152.dp,
                            rotation = 14f,
                            alpha = 0.09f,
                        )
                        .padding(18.dp),
                ) {
                    Row(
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
                                text = "${state.overallDoneTasks.toPersianDigits()} از ${state.overallTotalTasks.toPersianDigits()} وظیفه (${(state.overallFraction * 100).toInt().toPersianDigits()}٪)",
                                style = MaterialTheme.typography.titleLarge,
                            )
                            val doneHours = state.overallDoneMinutes / 60
                            val totalHours = state.overallTotalMinutes / 60
                            Text(
                                text = "${doneHours.toPersianDigits()} از ${totalHours.toPersianDigits()} ساعت تمرکز",
                                style = MaterialTheme.typography.bodyMedium.tabular,
                            )
                        }
                    }
                }
            }
        }

        if (state.weeklyReflection.insights.isNotEmpty()) {
            item(key = "weekly-reflection") {
                val cs = MaterialTheme.colorScheme
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "مرور این هفته",
                        style = MaterialTheme.typography.labelLarge,
                        color = cs.primary,
                    )
                    Text(
                        text = "این هفته ${state.weeklyReflection.totalFocusMinutes.toPersianDuration()} تمرکز داشتی.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = cs.onSurface,
                    )
                    state.weeklyReflection.insights.forEach { insight ->
                        val line = when (insight) {
                            is WeeklyInsight.PeakFocusWindow ->
                                "بیشتر تمرکزت بین ساعت ${insight.startHour.toPersianDigits()} تا ${insight.endHour.toPersianDigits()} بوده."
                            is WeeklyInsight.TypicalSessionLength ->
                                "مدت معمول جلسه‌هات حدود ${insight.medianMinutes.toPersianDuration()} بوده."
                            is WeeklyInsight.MostActiveDay -> {
                                val dayFa = when (insight.dayOfWeek) {
                                    java.time.DayOfWeek.SATURDAY -> "شنبه"
                                    java.time.DayOfWeek.SUNDAY -> "یکشنبه"
                                    java.time.DayOfWeek.MONDAY -> "دوشنبه"
                                    java.time.DayOfWeek.TUESDAY -> "سه‌شنبه"
                                    java.time.DayOfWeek.WEDNESDAY -> "چهارشنبه"
                                    java.time.DayOfWeek.THURSDAY -> "پنجشنبه"
                                    java.time.DayOfWeek.FRIDAY -> "جمعه"
                                }
                                "پرکارترین روز هفته‌ات $dayFa بوده (${insight.totalMinutes.toPersianDuration()})."
                            }
                        }
                        Text(
                            text = "• $line",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                        )
                    }
                    HorizontalDivider(
                        color = cs.outlineVariant,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
        }

        item(key = "bento-summary") {
            val cs = MaterialTheme.colorScheme
            val doneHours = state.overallDoneMinutes / 60
            val totalHours = state.overallTotalMinutes / 60
            val latestMock = state.mocks.lastOrNull()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp)
                    .height(IntrinsicSize.Min)
                    .border(1.dp, cs.outlineVariant, PulseShapes.Card)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                MetricStat(
                    label = "مطالعه کل",
                    value = "${doneHours.toPersianDigits()} ساعت",
                    subValue = "از ${totalHours.toPersianDigits()} ساعت برنامه",
                    modifier = Modifier.weight(1f),
                )
                VerticalDivider(color = cs.outlineVariant)
                MetricStat(
                    label = if (latestMock != null) "آخرین آزمون" else "نرخ تکمیل",
                    value = if (latestMock != null) {
                        "${latestMock.scorePercent.toPersianScore()}٪"
                    } else {
                        "${(state.overallFraction * 100).toInt().toPersianDigits()}٪"
                    },
                    subValue = if (latestMock != null) {
                        "${state.mocks.size.toPersianDigits()} آزمون ثبت‌شده"
                    } else {
                        "${state.overallDoneTasks.toPersianDigits()} از ${state.overallTotalTasks.toPersianDigits()} وظیفه"
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        item(key = "focus-rhythm") {
            FocusRhythmCard(
                rhythm = state.rhythm,
                modifier = Modifier.padding(bottom = 10.dp),
            )
        }

        item(key = "heatmap") {
            ActivityHeatmapCard(
                rhythm = state.rhythm,
                modifier = Modifier.padding(bottom = 10.dp),
            )
        }

        item(key = "distraction") {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp),
                shape = PulseShapes.Card,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("تعادل مطالعه و حواس‌پرتی امروز", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    if (!state.hasUsagePermission) {
                        Text(
                            "برای مقایسه زمان مطالعه با اپ‌های حواس‌پرت‌کن، دسترسی ${"Usage Access".bidiIsolate()} را فعال کن.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Spacer(Modifier.height(8.dp))
                        Button(onClick = { viewModel.onIntent(AnalyticsIntent.RequestUsageAccess) }) {
                            Text("فعال‌سازی ${"Usage Access".bidiIsolate()}")
                        }
                    } else {
                        StudyVsDistractionBar(
                            studyMinutes = state.todayStudyMinutes,
                            distractionMinutes = state.distraction.totalDistractionMinutes,
                        )
                        if (state.distraction.breakdown.isNotEmpty()) {
                            Spacer(Modifier.height(12.dp))
                            AppUsageBars(state.distraction.breakdown)
                        }
                    }
                }
            }
        }

        item(key = "external-scores") {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp),
                shape = PulseShapes.Card,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (state.enableExternalScore) "آزمون‌های Medofast و آزمایشی" else "آزمون‌ها و ارزیابی‌ها",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        TextButton(onClick = { showAddMock = true }) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                            Text("ثبت آزمون")
                        }
                    }
                    val mf = state.externalScore
                    if (mf != null) {
                        mf.examTitle?.takeIf { it.isNotBlank() }?.let { title ->
                            Text(title.bidiIsolate(), style = MaterialTheme.typography.bodyMedium)
                            Spacer(Modifier.height(6.dp))
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            ScoreStat(label = "نمره", value = mf.latestScore?.toPersianScore() ?: "–", modifier = Modifier.weight(1f))
                            ScoreStat(label = "صدک", value = mf.latestPercentile?.toPersianScore() ?: "–", modifier = Modifier.weight(1f))
                        }
                    }
                    val recent = state.mocks.takeLast(10)
                    if (recent.size >= 2) {
                        Spacer(Modifier.height(12.dp))
                        Text("روند ${recent.size.toPersianDigits()} آزمون اخیر", style = MaterialTheme.typography.labelLarge)
                        Spacer(Modifier.height(4.dp))
                        ScoreSparkline(scores = recent.map { it.scorePercent })
                    }
                    if (recent.isNotEmpty()) Spacer(Modifier.height(8.dp))
                    recent.takeLast(3).asReversed().forEach { mock ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                mock.title.bidiIsolate(),
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Text("${mock.scorePercent.toPersianScore()}٪", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                    if (mf == null && recent.isEmpty()) {
                        Text("هنوز آزمونی ثبت نشده است.", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }

        itemsIndexed(
            items = state.subjects,
            key = { _, s -> s.subject },
            contentType = { _, _ -> "subject" },
        ) { idx, subj ->
            val shape = segmentedItemShape(idx, state.subjects.size, outer = 24.dp, inner = 6.dp)
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .reveal(idx),
                shape = shape,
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
                            style = MaterialTheme.typography.labelLarge.tabular,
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

        if (showStorySheet) {
            val storyData = remember(state) {
                StudyStoryData(
                    jalaliDateText = state.todayJalaliHeader,
                    dayNumber = state.todayDayNumber,
                    totalPlanDays = state.totalPlanDays,
                    phaseTitle = state.todayPhaseTitle,
                    completedMinutes = state.todayDoneMinutes,
                    plannedMinutes = state.todayPlannedMinutes,
                    focusMinutesToday = state.todayStudyMinutes,
                    completedTasks = state.todayDoneTasks,
                    totalTasks = state.todayTotalTasks,
                    isFloorComplete = state.isTodayFloorComplete,
                    activeDaysCount = state.rhythm.activeDayCount,
                    overallProgressPercent = (state.overallFraction * 100f).toInt().coerceIn(0, 100),
                    topSubjects = state.todayTopSubjects,
                )
            }
            StudyStorySheet(
                data = storyData,
                onShowMessage = onShowMessage,
                onDismiss = { showStorySheet = false },
            )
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FocusRhythmCard(
    rhythm: StudyRhythmReport,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val maxMins = (rhythm.last7DaysFocus.maxOfOrNull { it.minutes } ?: 0).coerceAtLeast(1)

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = PulseShapes.Hero,
        color = cs.surfaceContainerHigh,
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("ریتم تمرکز ۷ روز اخیر", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = if (rhythm.weekFocusTotalMinutes > 0) {
                        rhythm.weekFocusTotalMinutes.toPersianDurationCompact()
                    } else {
                        "هنوز ثبت نشده"
                    },
                    style = MaterialTheme.typography.labelLarge.tabular,
                    color = cs.primary,
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(108.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                rhythm.last7DaysFocus.forEach { day ->
                    val frac = if (day.minutes <= 0) 0f else (day.minutes.toFloat() / maxMins).coerceIn(0.08f, 1f)
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Bottom,
                    ) {
                        if (day.minutes > 0) {
                            Text(
                                text = day.minutes.toPersianDigits(),
                                style = MaterialTheme.typography.labelSmall.tabular,
                                color = cs.onSurfaceVariant,
                                maxLines = 1,
                            )
                            Spacer(Modifier.height(4.dp))
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.BottomCenter,
                        ) {
                            if (day.minutes > 0) {
                                Box(
                                    modifier = Modifier
                                        .width(20.dp)
                                        .fillMaxHeight(frac)
                                        .clip(CircleShape)
                                        .background(if (day.isToday) cs.primary else cs.primary.copy(alpha = 0.45f)),
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .width(16.dp)
                                        .height(3.dp)
                                        .clip(CircleShape)
                                        .background(cs.outlineVariant.copy(alpha = 0.55f)),
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = day.weekdayShort,
                            style = if (day.isToday) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelSmall,
                            color = if (day.isToday) cs.primary else cs.onSurfaceVariant,
                        )
                    }
                }
            }

            if (rhythm.peakWindowLabel != null || rhythm.bestWeekdayLabel != null) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    rhythm.peakWindowLabel?.let { window ->
                        Surface(
                            shape = CircleShape,
                            color = cs.primaryContainer,
                            contentColor = cs.onPrimaryContainer,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(Icons.Rounded.LocalFireDepartment, contentDescription = null, modifier = Modifier.size(14.dp))
                                Text(
                                    text = "ساعت اوج تمرکز: ${window.toPersianDigits()}",
                                    style = MaterialTheme.typography.labelMedium.tabular,
                                )
                            }
                        }
                    }
                    rhythm.bestWeekdayLabel?.let { wd ->
                        Surface(
                            shape = CircleShape,
                            color = cs.secondaryContainer,
                            contentColor = cs.onSecondaryContainer,
                        ) {
                            Text(
                                text = "پربازده‌ترین روز: $wd",
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActivityHeatmapCard(
    rhythm: StudyRhythmReport,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val weekdays = listOf("ش", "ی", "د", "س", "چ", "پ", "ج")

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = PulseShapes.Card,
        color = cs.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CalendarViewMonth,
                        contentDescription = null,
                        tint = cs.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Text("نقشه فعالیت ۸ هفته اخیر", style = MaterialTheme.typography.titleMedium)
                }
                Text(
                    text = "${rhythm.activeDayCount.toPersianDigits()} روز فعال",
                    style = MaterialTheme.typography.labelMedium.tabular,
                    color = cs.onSurfaceVariant,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    weekdays.forEach { wd ->
                        Box(
                            modifier = Modifier
                                .height(18.dp)
                                .padding(end = 2.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(wd, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                        }
                    }
                }
                rhythm.heatmapWeeks.forEach { week ->
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        week.forEach { cell ->
                            val cellColor = when {
                                cell.isFuture -> cs.surfaceContainerHighest.copy(alpha = 0.28f)
                                cell.level == 0 -> cs.surfaceContainerHighest.copy(alpha = 0.72f)
                                cell.level == 1 -> cs.primary.copy(alpha = 0.25f)
                                cell.level == 2 -> cs.primary.copy(alpha = 0.48f)
                                cell.level == 3 -> cs.primary.copy(alpha = 0.74f)
                                else -> cs.primary
                            }
                            val cellDesc = "${cell.shortJalali}: ${cell.completedTasks.toPersianDigits()} وظیفه، ${cell.focusMinutes.toPersianDigits()} دقیقه"
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(18.dp)
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(cellColor)
                                    .semantics { contentDescription = cellDesc },
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("کمتر", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                Spacer(Modifier.width(6.dp))
                listOf(
                    cs.surfaceContainerHighest.copy(alpha = 0.72f),
                    cs.primary.copy(alpha = 0.25f),
                    cs.primary.copy(alpha = 0.48f),
                    cs.primary.copy(alpha = 0.74f),
                    cs.primary,
                ).forEach { color ->
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 1.5.dp)
                            .size(10.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(color),
                    )
                }
                Spacer(Modifier.width(6.dp))
                Text("بیشتر", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun MetricStat(
    label: String,
    value: String,
    subValue: String,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = cs.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = cs.primary,
            maxLines = 1,
        )
        Text(
            text = subValue,
            style = MaterialTheme.typography.bodySmall.tabular,
            color = cs.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
