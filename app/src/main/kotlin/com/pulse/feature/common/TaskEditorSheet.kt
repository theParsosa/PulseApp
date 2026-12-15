package com.pulse.feature.common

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarToday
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
import com.pulse.domain.model.RecurrenceRule
import com.pulse.domain.model.RecurrenceType
import com.pulse.domain.model.StudyItem
import com.pulse.domain.model.StudyItemStatus
import com.pulse.domain.model.Subject
import com.pulse.domain.model.TaskPriority
import com.pulse.domain.text.PersianTaskNlpParser
import com.pulse.domain.text.toPersianDigits
import com.pulse.domain.text.toPersianDurationCompact
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.UUID

private enum class QuickExpandPanel {
    NONE,
    DATE,
    TIME,
    DURATION,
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
    onDuplicate: ((StudyItem) -> Unit)? = null,
    onDelete: ((String) -> Unit)? = null,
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
    var isReviewItem by remember(initialItem) { mutableStateOf(initialItem?.isReviewItem ?: false) }

    // Track manual overrides so live NLP doesn't stomp user chip picks
    var manualDate by remember { mutableStateOf(false) }
    var manualTime by remember { mutableStateOf(false) }
    var manualMinutes by remember { mutableStateOf(false) }
    var manualPriority by remember { mutableStateOf(false) }
    var manualRecurrence by remember { mutableStateOf(false) }

    var expandedPanel by remember { mutableStateOf(QuickExpandPanel.NONE) }
    var confirmDelete by remember { mutableStateOf(false) }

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
                            text = if (isEditing) "عنوان وظیفه..." else "کار جدید... مثلاً خوندن شیمی فردا ساعت ۷ صبح",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                        )
                    }
                    inner()
                },
            )

            // Live smart NLP extraction preview pill
            AnimatedVisibility(visible = liveParsed != null && liveParsed.hasAnyExtraction) {
                liveParsed?.let { parsed ->
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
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
                                text = "تشخیص خودکار: ${parsed.cleanTitle}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                maxLines = 1,
                            )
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
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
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
                    selected = expandedPanel == QuickExpandPanel.DATE || scheduledDate != null,
                    onClick = {
                        expandedPanel = if (expandedPanel == QuickExpandPanel.DATE) QuickExpandPanel.NONE else QuickExpandPanel.DATE
                    },
                    leadingIcon = { Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(15.dp)) },
                    label = { Text(dateLabel) },
                )
                FilterChip(
                    selected = expandedPanel == QuickExpandPanel.TIME || scheduledTime != null,
                    onClick = {
                        expandedPanel = if (expandedPanel == QuickExpandPanel.TIME) QuickExpandPanel.NONE else QuickExpandPanel.TIME
                    },
                    leadingIcon = { Icon(Icons.Rounded.AccessTime, contentDescription = null, modifier = Modifier.size(15.dp)) },
                    label = { Text(scheduledTime?.toPersianDigits() ?: "ساعت") },
                )
                FilterChip(
                    selected = expandedPanel == QuickExpandPanel.DURATION,
                    onClick = {
                        expandedPanel = if (expandedPanel == QuickExpandPanel.DURATION) QuickExpandPanel.NONE else QuickExpandPanel.DURATION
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
                    label = { Text(priorityLabel) },
                )
                FilterChip(
                    selected = expandedPanel == QuickExpandPanel.SUBJECT,
                    onClick = {
                        expandedPanel = if (expandedPanel == QuickExpandPanel.SUBJECT) QuickExpandPanel.NONE else QuickExpandPanel.SUBJECT
                    },
                    leadingIcon = { Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(15.dp)) },
                    label = { Text(subjectName) },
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
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        when (expandedPanel) {
                            QuickExpandPanel.DATE -> {
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    FilterChip(selected = scheduledDate == todayStr, onClick = { manualDate = true; scheduledDate = todayStr; expandedPanel = QuickExpandPanel.NONE }, label = { Text("امروز") })
                                    FilterChip(selected = scheduledDate == tomorrowStr, onClick = { manualDate = true; scheduledDate = tomorrowStr; expandedPanel = QuickExpandPanel.NONE }, label = { Text("فردا") })
                                    FilterChip(selected = scheduledDate == null, onClick = { manualDate = true; scheduledDate = null; expandedPanel = QuickExpandPanel.NONE }, label = { Text("صندوق ورودی") })
                                    val base = runCatching { LocalDate.parse(scheduledDate ?: todayStr) }.getOrDefault(LocalDate.now())
                                    TextButton(onClick = { manualDate = true; scheduledDate = base.plusDays(1).toString() }) { Text("+۱ روز") }
                                }
                            }
                            QuickExpandPanel.TIME -> {
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf(null to "بدون ساعت", "07:00" to "۰۷:۰۰", "09:00" to "۰۹:۰۰", "14:00" to "۱۴:۰۰", "17:00" to "۱۷:۰۰", "21:00" to "۲۱:۰۰").forEach { (t, lbl) ->
                                        FilterChip(
                                            selected = scheduledTime == t,
                                            onClick = { manualTime = true; scheduledTime = t; expandedPanel = QuickExpandPanel.NONE },
                                            label = { Text(lbl) },
                                        )
                                    }
                                }
                            }
                            QuickExpandPanel.DURATION -> {
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf(15, 25, 45, 60, 90, 120).forEach { m ->
                                        FilterChip(
                                            selected = estimatedMinutes == m,
                                            onClick = { manualMinutes = true; estimatedMinutes = m; expandedPanel = QuickExpandPanel.NONE },
                                            label = { Text(m.toPersianDurationCompact()) },
                                        )
                                    }
                                }
                            }
                            QuickExpandPanel.PRIORITY -> {
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf(
                                        Triple(TaskPriority.P1, "P1 فوری", MaterialTheme.colorScheme.error),
                                        Triple(TaskPriority.P2, "P2 بالا", MaterialTheme.colorScheme.tertiary),
                                        Triple(TaskPriority.P3, "P3 متوسط", MaterialTheme.colorScheme.primary),
                                        Triple(TaskPriority.P4, "P4 عادی", MaterialTheme.colorScheme.onSurfaceVariant),
                                    ).forEach { (p, label, tint) ->
                                        FilterChip(
                                            selected = priority == p,
                                            onClick = { manualPriority = true; priority = p; expandedPanel = QuickExpandPanel.NONE },
                                            leadingIcon = {
                                                Icon(
                                                    Icons.Rounded.Flag,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(15.dp),
                                                    tint = tint,
                                                )
                                            },
                                            label = { Text(label) },
                                        )
                                    }
                                }
                            }
                            QuickExpandPanel.SUBJECT -> {
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    subjects.filter { !it.isArchived }.forEach { sub ->
                                        FilterChip(
                                            selected = selectedSubjectId == sub.id,
                                            onClick = { selectedSubjectId = sub.id; expandedPanel = QuickExpandPanel.NONE },
                                            label = { Text(sub.name) },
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
                    if (isEditing && onDelete != null) {
                        IconButton(onClick = { confirmDelete = true }) {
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
                }

                Surface(
                    onClick = {
                        val finalTitle = (liveParsed?.cleanTitle ?: title).trim()
                        if (finalTitle.isEmpty()) return@Surface
                        val now = System.currentTimeMillis()
                        onSave(
                            buildItemFromForm(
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
                            ),
                        )
                        onDismiss()
                    },
                    enabled = title.trim().isNotEmpty(),
                    shape = CircleShape,
                    color = if (title.trim().isNotEmpty()) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHighest
                    },
                    modifier = Modifier.size(44.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ArrowUpward,
                        contentDescription = if (isEditing) "ذخیره" else "افزودن",
                        tint = if (title.trim().isNotEmpty()) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
        }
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
): StudyItem {
    val recurrence = when (recurrenceType) {
        RecurrenceType.NONE -> null
        RecurrenceType.DAILY -> RecurrenceRule(type = RecurrenceType.DAILY)
        RecurrenceType.WEEKDAYS -> RecurrenceRule(type = RecurrenceType.WEEKDAYS)
        RecurrenceType.WEEKLY -> RecurrenceRule(type = RecurrenceType.WEEKLY)
        RecurrenceType.MONTHLY -> RecurrenceRule(
            type = RecurrenceType.MONTHLY,
            dayOfMonth = monthlyDayOfMonth,
        )
        RecurrenceType.SPECIFIC_DAYS -> RecurrenceRule(
            type = RecurrenceType.SPECIFIC_DAYS,
            daysOfWeek = selectedDaysOfWeek,
        )
        RecurrenceType.INTERVAL_DAYS -> RecurrenceRule(type = RecurrenceType.INTERVAL_DAYS, intervalDays = 2)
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
