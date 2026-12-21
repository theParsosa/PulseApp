package com.pulse.feature.common

import com.pulse.domain.text.bidiIsolate
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.BorderStroke
import com.pulse.ui.designsystem.PulseShapes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pulse.domain.date.JalaliCalendar
import com.pulse.domain.engine.RecurrenceEditScope
import com.pulse.domain.model.RecurrenceRule
import com.pulse.domain.model.RecurrenceType
import com.pulse.domain.model.StudyItem
import com.pulse.domain.model.StudyItemStatus
import com.pulse.domain.model.Subject
import com.pulse.domain.model.TaskPriority
import com.pulse.domain.text.PersianTaskNlpParser
import com.pulse.domain.text.toPersianDigits
import com.pulse.domain.text.toPersianDurationCompact
import com.pulse.ui.designsystem.PulseDatePickerDialog
import com.pulse.ui.designsystem.PulseDurationPickerDialog
import com.pulse.ui.designsystem.PulseTimePickerDialog
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.UUID

private val TASK_PLACEHOLDERS = listOf(
    "مثلاً: پیاده‌روی فردا ساعت ۷ صبح",
    "مثلاً: خوردن قرص هر ۶ ساعت",
    "مثلاً: خوردن میوه هر یکشنبه و سه‌شنبه",
    "مثلاً: مرور گزارش ماهانه ۴۵ دقیقه مهم",
    "مثلاً: تماس با مشتری پس‌فردا ساعت ۱۱",
    "مثلاً: خرید هفتگی جمعه عصر",
    "مثلاً: پرداخت قبض ۲۳ ام هر ماه",
    "مثلاً: تمرین زبان نیم ساعت هر روز",
    "مثلاً: مرتب کردن میز کار امشب",
    "مثلاً: جلسه با تیم چهارشنبه ۱۴:۳۰",
    "مثلاً: آب دادن به گل‌ها یک روز در میان",
    "مثلاً: مطالعه کتاب ۲۰ دقیقه قبل خواب",
    "مثلاً: بررسی ایمیل‌های مهم فردا صبح",
    "مثلاً: ورزش روزهای زوج ساعت ۶ عصر",
    "مثلاً: ارسال پیش‌نویس پروژه تا ۳ روز دیگه",
    "مثلاً: نوشیدن آب هر ۲ ساعت",
    "مثلاً: خرید دفترچه یادداشت",
    "مثلاً: مرور هدف‌های هفته هر جمعه",
    "مثلاً: رزرو وقت دکتر فردا ساعت ۱۰ صبح",
    "مثلاً: پشتیبان‌گیری از فایل‌ها آخر هر ماه",
)

private enum class QuickExpandPanel {
    NONE,
    PRIORITY,
    SUBJECT,
    RECURRENCE,
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TaskEditorSheet(
    initialItem: StudyItem?,
    subjects: List<Subject>,
    defaultDate: String = LocalDate.now().toString(),
    reviewBoxEnabled: Boolean = false,
    onDismiss: () -> Unit,
    onSave: (StudyItem) -> Unit,
    onSaveScoped: ((StudyItem, RecurrenceEditScope) -> Unit)? = null,
    onDuplicate: ((StudyItem) -> Unit)? = null,
    onDelete: ((String) -> Unit)? = null,
    onDeleteScoped: ((StudyItem, RecurrenceEditScope) -> Unit)? = null,
    onSkipOccurrence: ((StudyItem) -> Unit)? = null,
    onRequestNewSubject: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isEditing = initialItem != null
    val focusRequester = remember { FocusRequester() }

    var title by remember(initialItem) { mutableStateOf(initialItem?.title.orEmpty()) }
    var notes by remember(initialItem) { mutableStateOf(initialItem?.notes.orEmpty()) }
    var estimatedMinutes by remember(initialItem) { mutableIntStateOf(initialItem?.estimatedMinutes ?: 25) }
    var selectedSubjectId by remember(initialItem, subjects) {
        mutableStateOf(
            initialItem?.subjectId ?: subjects.firstOrNull { !it.isArchived }?.id.orEmpty(),
        )
    }
    var scheduledDate by remember(initialItem, defaultDate) {
        mutableStateOf(if (initialItem != null) initialItem.scheduledDate else defaultDate)
    }
    var scheduledTime by remember(initialItem) { mutableStateOf(initialItem?.scheduledTime) }
    var priority by remember(initialItem) { mutableStateOf(initialItem?.priority ?: TaskPriority.NORMAL) }
    var recurrenceType by remember(initialItem) {
        mutableStateOf(initialItem?.recurrence?.type ?: RecurrenceType.NONE)
    }
    var selectedDaysOfWeek by remember(initialItem) {
        mutableStateOf(
            initialItem?.recurrence?.daysOfWeek ?: setOf(
                DayOfWeek.SATURDAY.value,
                DayOfWeek.MONDAY.value,
                DayOfWeek.WEDNESDAY.value,
            ),
        )
    }
    var monthlyDayOfMonth by remember(initialItem) {
        mutableStateOf(initialItem?.recurrence?.dayOfMonth)
    }
    var intervalHours by remember(initialItem) {
        mutableStateOf(initialItem?.recurrence?.intervalHours)
    }
    var isReviewItem by remember(initialItem) { mutableStateOf(initialItem?.isReviewItem ?: false) }
    val placeholderText = remember(initialItem) {
        if (isEditing) "عنوان وظیفه..." else "کار جدید... ${TASK_PLACEHOLDERS.random()}"
    }

    // Track manual overrides so live NLP doesn't stomp user chip picks
    var manualDate by remember { mutableStateOf(false) }
    var manualTime by remember { mutableStateOf(false) }
    var manualMinutes by remember { mutableStateOf(false) }
    var manualPriority by remember { mutableStateOf(false) }
    var manualRecurrence by remember { mutableStateOf(false) }

    var expandedPanel by remember { mutableStateOf(QuickExpandPanel.NONE) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var showDurationPicker by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var pendingScopedSave by remember { mutableStateOf<StudyItem?>(null) }
    var showScopedDelete by remember { mutableStateOf(false) }

    val todayStr = remember { LocalDate.now().toString() }
    val tomorrowStr = remember { LocalDate.now().plusDays(1).toString() }

    val liveParsed = remember(title, isEditing) {
        if (isEditing) null else PersianTaskNlpParser.parse(title)
    }

    LaunchedEffect(liveParsed) {
        val p = liveParsed ?: return@LaunchedEffect
        if (!manualDate) p.scheduledDate?.let { scheduledDate = it.toString() }
        if (!manualTime) p.scheduledTime?.let { scheduledTime = it }
        if (!manualMinutes) p.estimatedMinutes?.let { estimatedMinutes = it }
        if (!manualPriority) p.priority?.let { priority = it }
        if (!manualRecurrence) {
            p.recurrence?.let { rec ->
                recurrenceType = rec.type
                if (rec.daysOfWeek.isNotEmpty()) {
                    selectedDaysOfWeek = rec.daysOfWeek
                }
                monthlyDayOfMonth = rec.dayOfMonth
                intervalHours = rec.intervalHours
            }
        }
    }

    LaunchedEffect(Unit) {
        if (!isEditing) {
            runCatching { focusRequester.requestFocus() }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = null,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Borderless Todoist-style Title Input
            BasicTextField(
                value = title,
                onValueChange = { title = it },
                singleLine = true,
                textStyle = MaterialTheme.typography.titleLarge.copy(
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Medium,
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester),
                decorationBox = { inner ->
                    if (title.isEmpty()) {
                        Text(
                            text = placeholderText,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    inner()
                },
            )

            // Live smart NLP extraction preview with removable chips
            AnimatedVisibility(visible = liveParsed != null && liveParsed.hasAnyExtraction) {
                liveParsed?.let { parsed ->
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Surface(
                            shape = PulseShapes.Chip,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = "عنوان: ${parsed.cleanTitle.bidiIsolate()}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            if (parsed.scheduledDate != null && !manualDate) {
                                val dateLabel = runCatching {
                                    JalaliCalendar.formatShort(parsed.scheduledDate!!)
                                }.getOrDefault(parsed.scheduledDate.toString())
                                FilterChip(
                                    selected = true,
                                    onClick = {
                                        manualDate = true
                                        scheduledDate = defaultDate
                                    },
                                    label = { Text(dateLabel, maxLines = 1) },
                                    trailingIcon = {
                                        Icon(
                                            Icons.Rounded.Close,
                                            contentDescription = "حذف تاریخ پیشنهادی",
                                            modifier = Modifier.size(14.dp),
                                        )
                                    },
                                )
                            }
                            if (parsed.scheduledTime != null && !manualTime) {
                                FilterChip(
                                    selected = true,
                                    onClick = {
                                        manualTime = true
                                        scheduledTime = null
                                    },
                                    label = { Text(parsed.scheduledTime!!.toPersianDigits(), maxLines = 1) },
                                    trailingIcon = {
                                        Icon(
                                            Icons.Rounded.Close,
                                            contentDescription = "حذف ساعت پیشنهادی",
                                            modifier = Modifier.size(14.dp),
                                        )
                                    },
                                )
                            }
                            if (parsed.estimatedMinutes != null && !manualMinutes) {
                                FilterChip(
                                    selected = true,
                                    onClick = {
                                        manualMinutes = true
                                        estimatedMinutes = 25
                                    },
                                    label = { Text(parsed.estimatedMinutes!!.toPersianDurationCompact(), maxLines = 1) },
                                    trailingIcon = {
                                        Icon(
                                            Icons.Rounded.Close,
                                            contentDescription = "حذف مدت پیشنهادی",
                                            modifier = Modifier.size(14.dp),
                                        )
                                    },
                                )
                            }
                            if (parsed.priority != null && !manualPriority) {
                                FilterChip(
                                    selected = true,
                                    onClick = {
                                        manualPriority = true
                                        priority = TaskPriority.NORMAL
                                    },
                                    label = { Text(parsed.priority!!.labelFa, maxLines = 1) },
                                    trailingIcon = {
                                        Icon(
                                            Icons.Rounded.Close,
                                            contentDescription = "حذف اولویت پیشنهادی",
                                            modifier = Modifier.size(14.dp),
                                        )
                                    },
                                )
                            }
                            if (parsed.recurrence != null && !manualRecurrence) {
                                val parsedRec = parsed.recurrence!!
                                val recLabel = when {
                                    parsedRec.intervalHours != null -> "هر ${parsedRec.intervalHours!!.toPersianDigits()} ساعت"
                                    parsedRec.type == RecurrenceType.DAILY -> "هر روز"
                                    parsedRec.type == RecurrenceType.WEEKDAYS -> "روزهای کاری"
                                    parsedRec.type == RecurrenceType.SPECIFIC_DAYS -> {
                                        val dayNames = parsedRec.daysOfWeek.sorted().map { d ->
                                            when (d) {
                                                DayOfWeek.SATURDAY.value -> "ش"
                                                DayOfWeek.SUNDAY.value -> "ی"
                                                DayOfWeek.MONDAY.value -> "د"
                                                DayOfWeek.TUESDAY.value -> "س"
                                                DayOfWeek.WEDNESDAY.value -> "چ"
                                                DayOfWeek.THURSDAY.value -> "پ"
                                                DayOfWeek.FRIDAY.value -> "ج"
                                                else -> ""
                                            }
                                        }.filter { it.isNotEmpty() }.joinToString("، ")
                                        if (dayNames.isNotEmpty()) "روزهای $dayNames" else "روزهای انتخابی"
                                    }
                                    parsedRec.type == RecurrenceType.WEEKLY -> "هر هفته"
                                    parsedRec.type == RecurrenceType.MONTHLY -> "هر ماه"
                                    parsedRec.type == RecurrenceType.INTERVAL_DAYS -> "هر ${parsedRec.intervalDays.toPersianDigits()} روز"
                                    else -> ""
                                }
                                FilterChip(
                                    selected = true,
                                    onClick = {
                                        manualRecurrence = true
                                        recurrenceType = RecurrenceType.NONE
                                        intervalHours = null
                                    },
                                    label = { Text(recLabel, maxLines = 1) },
                                    trailingIcon = {
                                        Icon(
                                            Icons.Rounded.Close,
                                            contentDescription = "حذف تکرار پیشنهادی",
                                            modifier = Modifier.size(14.dp),
                                        )
                                    },
                                )
                            }
                        }
                    }
                }
            }

            // Minimal 1-line description
            BasicTextField(
                value = notes,
                onValueChange = { notes = it },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier.fillMaxWidth(),
                decorationBox = { inner ->
                    if (notes.isEmpty()) {
                        Text(
                            text = "توضیح کوتاه (اختیاری)",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    inner()
                },
            )

            // Compact Todoist-style horizontal action chips row
            val dateLabel = when (scheduledDate) {
                todayStr -> "امروز"
                tomorrowStr -> "فردا"
                null -> "صندوق"
                else -> runCatching { JalaliCalendar.formatShort(LocalDate.parse(scheduledDate)) }.getOrDefault("تاریخ")
            }
            val priorityLabel = when (priority) {
                TaskPriority.P1 -> "P1 · فوری"
                TaskPriority.P2 -> "P2 · بالا"
                TaskPriority.P3 -> "P3 · متوسط"
                TaskPriority.P4 -> "اولویت"
            }
            val priorityTint = when (priority) {
                TaskPriority.P1 -> MaterialTheme.colorScheme.error
                TaskPriority.P2 -> MaterialTheme.colorScheme.tertiary
                TaskPriority.P3 -> MaterialTheme.colorScheme.primary
                TaskPriority.P4 -> MaterialTheme.colorScheme.onSurfaceVariant
            }
            val subjectName = subjects.firstOrNull { it.id == selectedSubjectId }?.name ?: "عمومی"
            val recurrenceLabel = when (recurrenceType) {
                RecurrenceType.NONE -> "یک‌بار"
                RecurrenceType.DAILY -> "هر روز"
                RecurrenceType.WEEKDAYS -> "روزهای کاری"
                RecurrenceType.SPECIFIC_DAYS -> "روزهای خاص"
                RecurrenceType.WEEKLY -> "هفتگی"
                RecurrenceType.MONTHLY -> monthlyDayOfMonth?.let { "${it.toPersianDigits()} ام هر ماه" } ?: "ماهانه"
                RecurrenceType.INTERVAL_DAYS -> "دوره‌ای"
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                FilterChip(
                    selected = showDatePicker || scheduledDate != null,
                    onClick = {
                        expandedPanel = QuickExpandPanel.NONE
                        showDatePicker = true
                    },
                    leadingIcon = { Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(15.dp)) },
                    label = { Text(dateLabel) },
                )
                FilterChip(
                    selected = showTimePicker || scheduledTime != null,
                    onClick = {
                        expandedPanel = QuickExpandPanel.NONE
                        showTimePicker = true
                    },
                    leadingIcon = { Icon(Icons.Rounded.AccessTime, contentDescription = null, modifier = Modifier.size(15.dp)) },
                    label = { Text(scheduledTime?.toPersianDigits() ?: "ساعت") },
                )
                FilterChip(
                    selected = showDurationPicker,
                    onClick = {
                        expandedPanel = QuickExpandPanel.NONE
                        showDurationPicker = true
                    },
                    leadingIcon = { Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(15.dp)) },
                    label = { Text(estimatedMinutes.toPersianDurationCompact()) },
                )
                FilterChip(
                    selected = expandedPanel == QuickExpandPanel.PRIORITY || priority != TaskPriority.P4,
                    onClick = {
                        expandedPanel = if (expandedPanel == QuickExpandPanel.PRIORITY) QuickExpandPanel.NONE else QuickExpandPanel.PRIORITY
                    },
                    leadingIcon = {
                        Icon(
                            Icons.Rounded.Flag,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                            tint = priorityTint,
                        )
                    },
                    label = { Text(priorityLabel.bidiIsolate(), maxLines = 1) },
                )
                FilterChip(
                    selected = expandedPanel == QuickExpandPanel.SUBJECT,
                    onClick = {
                        expandedPanel = if (expandedPanel == QuickExpandPanel.SUBJECT) QuickExpandPanel.NONE else QuickExpandPanel.SUBJECT
                    },
                    leadingIcon = { Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(15.dp)) },
                    label = { Text(subjectName.bidiIsolate(), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 140.dp)) },
                )
                FilterChip(
                    selected = expandedPanel == QuickExpandPanel.RECURRENCE || recurrenceType != RecurrenceType.NONE,
                    onClick = {
                        expandedPanel = if (expandedPanel == QuickExpandPanel.RECURRENCE) QuickExpandPanel.NONE else QuickExpandPanel.RECURRENCE
                    },
                    leadingIcon = { Icon(Icons.Rounded.Repeat, contentDescription = null, modifier = Modifier.size(15.dp)) },
                    label = { Text(recurrenceLabel) },
                )
                if (reviewBoxEnabled) {
                    FilterChip(
                        selected = isReviewItem,
                        onClick = { isReviewItem = !isReviewItem },
                        leadingIcon = { Icon(Icons.Rounded.Style, contentDescription = null, modifier = Modifier.size(15.dp)) },
                        label = { Text("مروری") },
                    )
                }
            }

            // Expandable compact sub-panel
            AnimatedVisibility(visible = expandedPanel != QuickExpandPanel.NONE) {
                Surface(
                    shape = PulseShapes.Control,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        when (expandedPanel) {
                            QuickExpandPanel.PRIORITY -> {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    listOf(
                                        Triple(TaskPriority.P1, "فوری", MaterialTheme.colorScheme.error),
                                        Triple(TaskPriority.P2, "بالا", MaterialTheme.colorScheme.tertiary),
                                        Triple(TaskPriority.P3, "متوسط", MaterialTheme.colorScheme.primary),
                                        Triple(TaskPriority.P4, "عادی", MaterialTheme.colorScheme.onSurfaceVariant),
                                    ).forEach { (p, label, tint) ->
                                        val selected = priority == p
                                        Surface(
                                            onClick = { manualPriority = true; priority = p; expandedPanel = QuickExpandPanel.NONE },
                                            shape = PulseShapes.Chip,
                                            color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                                            modifier = Modifier.weight(1f),
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 9.dp),
                                                horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Icon(
                                                    Icons.Rounded.Flag,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(14.dp),
                                                    tint = tint,
                                                )
                                                Text(
                                                    text = label,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            QuickExpandPanel.SUBJECT -> {
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    subjects.filter { !it.isArchived }.forEach { sub ->
                                        FilterChip(
                                            selected = selectedSubjectId == sub.id,
                                            onClick = { selectedSubjectId = sub.id; expandedPanel = QuickExpandPanel.NONE },
                                            label = { Text(sub.name.bidiIsolate(), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                        )
                                    }
                                    TextButton(onClick = onRequestNewSubject) {
                                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Text("جدید")
                                    }
                                }
                            }
                            QuickExpandPanel.RECURRENCE -> {
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf(
                                        RecurrenceType.NONE to "یک‌بار",
                                        RecurrenceType.DAILY to "هر روز",
                                        RecurrenceType.WEEKDAYS to "شنبه تا چهارشنبه",
                                        RecurrenceType.SPECIFIC_DAYS to "روزهای خاص",
                                        RecurrenceType.WEEKLY to "هفتگی",
                                        RecurrenceType.MONTHLY to "ماهانه",
                                    ).forEach { (type, label) ->
                                        FilterChip(
                                            selected = recurrenceType == type,
                                            onClick = { manualRecurrence = true; recurrenceType = type },
                                            label = { Text(label) },
                                        )
                                    }
                                }
                                if (recurrenceType == RecurrenceType.SPECIFIC_DAYS) {
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        listOf(
                                            DayOfWeek.SATURDAY.value to "ش",
                                            DayOfWeek.SUNDAY.value to "ی",
                                            DayOfWeek.MONDAY.value to "د",
                                            DayOfWeek.TUESDAY.value to "س",
                                            DayOfWeek.WEDNESDAY.value to "چ",
                                            DayOfWeek.THURSDAY.value to "پ",
                                            DayOfWeek.FRIDAY.value to "ج",
                                        ).forEach { (dow, shortLabel) ->
                                            val picked = dow in selectedDaysOfWeek
                                            FilterChip(
                                                selected = picked,
                                                onClick = {
                                                    manualRecurrence = true
                                                    selectedDaysOfWeek = if (picked && selectedDaysOfWeek.size > 1) {
                                                        selectedDaysOfWeek - dow
                                                    } else {
                                                        selectedDaysOfWeek + dow
                                                    }
                                                },
                                                label = { Text(shortLabel) },
                                            )
                                        }
                                    }
                                }
                            }
                            QuickExpandPanel.NONE -> Unit
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (isEditing && (onDelete != null || onDeleteScoped != null)) {
                        IconButton(
                            onClick = {
                                if (initialItem.isRecurring && onDeleteScoped != null) {
                                    showScopedDelete = true
                                } else {
                                    confirmDelete = true
                                }
                            },
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "حذف", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                    if (isEditing && onDuplicate != null) {
                        IconButton(
                            onClick = {
                                val cleanTitle = title.trim()
                                if (cleanTitle.isNotEmpty()) {
                                    val now = System.currentTimeMillis()
                                    onDuplicate(
                                        buildItemFromForm(
                                            id = "item-${UUID.randomUUID()}",
                                            title = "$cleanTitle (کپی)",
                                            subjectId = selectedSubjectId.ifBlank { "sub-general" },
                                            minutes = estimatedMinutes.coerceIn(1, 720),
                                            scheduledDate = scheduledDate,
                                            scheduledTime = scheduledTime,
                                            priority = priority,
                                            recurrenceType = recurrenceType,
                                            selectedDaysOfWeek = selectedDaysOfWeek,
                                            monthlyDayOfMonth = monthlyDayOfMonth,
                                            notes = notes,
                                            isReviewItem = isReviewItem,
                                            createdAt = now,
                                            updatedAt = now,
                                        ),
                                    )
                                    onDismiss()
                                }
                            },
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "کپی")
                        }
                    }
                    if (isEditing && initialItem.isRecurring && onSkipOccurrence != null) {
                        TextButton(
                            onClick = {
                                onSkipOccurrence(initialItem)
                                onDismiss()
                            },
                        ) {
                            Text("این بار رد کن", maxLines = 1)
                        }
                    }
                }

                var hasSubmitted by remember { mutableStateOf(false) }
                Surface(
                    onClick = {
                        if (hasSubmitted) return@Surface
                        val finalTitle = (liveParsed?.cleanTitle ?: title).trim()
                        if (finalTitle.isEmpty()) return@Surface
                        hasSubmitted = true
                        val now = System.currentTimeMillis()
                        val built = buildItemFromForm(
                            id = initialItem?.id ?: "item-${UUID.randomUUID()}",
                            title = finalTitle,
                            subjectId = selectedSubjectId.ifBlank { "sub-general" },
                            minutes = estimatedMinutes.coerceIn(1, 720),
                            scheduledDate = scheduledDate,
                            scheduledTime = scheduledTime,
                            priority = priority,
                            recurrenceType = recurrenceType,
                            selectedDaysOfWeek = selectedDaysOfWeek,
                            monthlyDayOfMonth = monthlyDayOfMonth,
                            notes = notes,
                            isReviewItem = isReviewItem,
                            status = initialItem?.status ?: StudyItemStatus.TODO,
                            sortOrder = initialItem?.sortOrder ?: 0,
                            createdAt = initialItem?.createdAt ?: now,
                            updatedAt = now,
                            legacyTaskId = initialItem?.legacyTaskId,
                            planId = initialItem?.planId,
                            tags = initialItem?.tags.orEmpty(),
                            existingSkippedDates = initialItem?.recurrence?.skippedDates.orEmpty(),
                            existingEndDate = initialItem?.recurrence?.endDate,
                            existingIntervalDays = initialItem?.recurrence?.intervalDays ?: 2,
                            existingIntervalHours = intervalHours,
                        )
                        if (isEditing && initialItem.isRecurring && onSaveScoped != null) {
                            pendingScopedSave = built
                            hasSubmitted = false
                        } else {
                            onSave(built)
                            onDismiss()
                        }
                    },
                    enabled = title.trim().isNotEmpty() && !hasSubmitted,
                    shape = CircleShape,
                    color = if (title.trim().isNotEmpty()) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHighest
                    },
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ArrowUpward,
                        contentDescription = if (isEditing) "ذخیره" else "افزودن",
                        tint = if (title.trim().isNotEmpty()) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
        }
    }

    if (showDatePicker) {
        val currentPicked = scheduledDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        PulseDatePickerDialog(
            initialDate = currentPicked,
            allowClear = true,
            onDismiss = { showDatePicker = false },
            onSelectDate = { picked ->
                manualDate = true
                scheduledDate = picked?.toString()
            },
        )
    }

    if (showTimePicker) {
        val parts = scheduledTime?.split(":")
        val initH = parts?.getOrNull(0)?.toIntOrNull() ?: 9
        val initM = parts?.getOrNull(1)?.toIntOrNull() ?: 0
        PulseTimePickerDialog(
            initialHour = initH,
            initialMinute = initM,
            onDismiss = { showTimePicker = false },
            onConfirm = { h, m ->
                manualTime = true
                scheduledTime = "%02d:%02d".format(h, m)
            },
            onClear = {
                manualTime = true
                scheduledTime = null
            },
        )
    }

    if (showDurationPicker) {
        PulseDurationPickerDialog(
            initialMinutes = estimatedMinutes,
            onDismiss = { showDurationPicker = false },
            onConfirm = { picked ->
                manualMinutes = true
                estimatedMinutes = picked
            },
        )
    }

    if (confirmDelete && initialItem != null && onDelete != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("حذف وظیفه") },
            text = { Text("آیا از حذف «${initialItem.title}» مطمئن هستید؟") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDelete = false
                        onDelete(initialItem.id)
                        onDismiss()
                    },
                ) {
                    Text("حذف", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("انصراف") }
            },
        )
    }

    pendingScopedSave?.let { editedItem ->
        RecurrenceScopeDialog(
            title = "این تغییر روی کدوم مورد اعمال بشه؟",
            destructive = false,
            onDismiss = { pendingScopedSave = null },
            onSelectScope = { scope ->
                pendingScopedSave = null
                onSaveScoped?.invoke(editedItem, scope)
                onDismiss()
            },
        )
    }

    if (showScopedDelete && initialItem != null && onDeleteScoped != null) {
        RecurrenceScopeDialog(
            title = "کدوم مورد از این تکرار حذف بشه؟",
            destructive = true,
            onDismiss = { showScopedDelete = false },
            onSelectScope = { scope ->
                showScopedDelete = false
                onDeleteScoped(initialItem, scope)
                onDismiss()
            },
        )
    }
}

@Composable
private fun RecurrenceScopeDialog(
    title: String,
    destructive: Boolean,
    onDismiss: () -> Unit,
    onSelectScope: (RecurrenceEditScope) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val accent = if (destructive) cs.error else cs.primary
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    RecurrenceEditScope.THIS_ONLY to "فقط همین یک بار",
                    RecurrenceEditScope.THIS_AND_FUTURE to "این بار و بعدی‌ها",
                    RecurrenceEditScope.ALL to "همه‌ی موارد",
                ).forEach { (scope, label) ->
                    Surface(
                        onClick = { onSelectScope(scope) },
                        shape = PulseShapes.Chip,
                        color = cs.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.titleSmall,
                            color = accent,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("انصراف") }
        },
    )
}

private fun buildItemFromForm(
    id: String,
    title: String,
    subjectId: String,
    minutes: Int,
    scheduledDate: String?,
    scheduledTime: String?,
    priority: TaskPriority,
    recurrenceType: RecurrenceType,
    selectedDaysOfWeek: Set<Int>,
    monthlyDayOfMonth: Int? = null,
    notes: String,
    isReviewItem: Boolean = false,
    status: StudyItemStatus = StudyItemStatus.TODO,
    sortOrder: Int = 0,
    createdAt: Long,
    updatedAt: Long,
    legacyTaskId: Int? = null,
    planId: String? = null,
    tags: List<String> = emptyList(),
    existingSkippedDates: Set<String> = emptySet(),
    existingEndDate: String? = null,
    existingIntervalDays: Int = 2,
    existingIntervalHours: Int? = null,
): StudyItem {
    val recurrence = when (recurrenceType) {
        RecurrenceType.NONE -> null
        RecurrenceType.DAILY -> RecurrenceRule(
            type = RecurrenceType.DAILY,
            intervalHours = existingIntervalHours,
            endDate = existingEndDate,
            skippedDates = existingSkippedDates,
        )
        RecurrenceType.WEEKDAYS -> RecurrenceRule(
            type = RecurrenceType.WEEKDAYS,
            endDate = existingEndDate,
            skippedDates = existingSkippedDates,
        )
        RecurrenceType.WEEKLY -> RecurrenceRule(
            type = RecurrenceType.WEEKLY,
            endDate = existingEndDate,
            skippedDates = existingSkippedDates,
        )
        RecurrenceType.MONTHLY -> RecurrenceRule(
            type = RecurrenceType.MONTHLY,
            dayOfMonth = monthlyDayOfMonth,
            endDate = existingEndDate,
            skippedDates = existingSkippedDates,
        )
        RecurrenceType.SPECIFIC_DAYS -> RecurrenceRule(
            type = RecurrenceType.SPECIFIC_DAYS,
            daysOfWeek = selectedDaysOfWeek,
            endDate = existingEndDate,
            skippedDates = existingSkippedDates,
        )
        RecurrenceType.INTERVAL_DAYS -> RecurrenceRule(
            type = RecurrenceType.INTERVAL_DAYS,
            intervalDays = existingIntervalDays,
            endDate = existingEndDate,
            skippedDates = existingSkippedDates,
        )
    }
    return StudyItem(
        id = id,
        subjectId = subjectId,
        title = title,
        notes = notes.trim(),
        estimatedMinutes = minutes,
        scheduledDate = scheduledDate,
        scheduledTime = scheduledTime,
        priority = priority,
        status = status,
        recurrence = recurrence,
        tags = tags,
        sortOrder = sortOrder,
        legacyTaskId = legacyTaskId,
        planId = planId,
        isReviewItem = isReviewItem,
        createdAt = createdAt,
        updatedAt = updatedAt,
    )
}
