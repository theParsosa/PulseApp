package com.pulse.feature.errors

import com.pulse.ui.designsystem.PulseShapes
import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.pulse.domain.text.bidiIsolate
import com.pulse.domain.text.toPersianSubject
import com.pulse.system.ErrorAttachmentStore

/**
 * G16: capture bottom sheet replacing the cramped AlertDialog.
 * Subject = chips of known subjects (+ custom), camera capture via FileProvider, or gallery pick.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun ErrorCaptureSheet(
    subjects: List<String>,
    defaultSubject: String,
    attachmentStore: ErrorAttachmentStore,
    onSave: (subject: String, question: String, note: String, uri: Uri?) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val chipSubjects = remember(subjects, defaultSubject) {
        (listOf(defaultSubject) + subjects).filter { it.isNotBlank() }.distinct()
    }
    var subject by rememberSaveable(defaultSubject) { mutableStateOf(defaultSubject) }
    var customMode by rememberSaveable { mutableStateOf(false) }
    var question by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    var imageUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    // Survives process death while the camera app is in front.
    var pendingCapture by rememberSaveable { mutableStateOf<Uri?>(null) }
    var cameraUnavailable by remember { mutableStateOf(false) }
    var showDiscardConfirm by remember { mutableStateOf(false) }
    val hasUnsaved = question.isNotBlank() || note.isNotBlank() || imageUri != null
    val requestDismiss = {
        if (hasUnsaved) showDiscardConfirm = true else onDismiss()
    }
    BackHandler(enabled = hasUnsaved) { showDiscardConfirm = true }

    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        if (ok) imageUri = pendingCapture
        pendingCapture = null
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) imageUri = uri
    }
    val launchCamera: () -> Unit = {
        val uri = attachmentStore.createCaptureUri()
        pendingCapture = uri
        try {
            camera.launch(uri)
        } catch (_: ActivityNotFoundException) {
            pendingCapture = null
            cameraUnavailable = true
        }
    }

    ModalBottomSheet(onDismissRequest = requestDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("ثبت خطا", style = MaterialTheme.typography.titleLarge)

            Text("گروه", style = MaterialTheme.typography.labelLarge)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                chipSubjects.forEach { s ->
                    FilterChip(
                        selected = !customMode && subject == s,
                        onClick = { subject = s; customMode = false },
                        label = { Text(s.toPersianSubject().bidiIsolate()) },
                    )
                }
                FilterChip(
                    selected = customMode,
                    onClick = { customMode = true; subject = "" },
                    label = { Text("گروه دیگر") },
                    leadingIcon = { Icon(Icons.Rounded.Add, null, Modifier.size(FilterChipDefaults.IconSize)) },
                )
            }
            AnimatedVisibility(visible = customMode) {
                OutlinedTextField(
                    value = subject,
                    onValueChange = { subject = it },
                    label = { Text("نام گروه") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            OutlinedTextField(
                value = question,
                onValueChange = { question = it },
                label = { Text("سوال یا کلیدواژه") },
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("پاسخ و نکته") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth(),
            )

            imageUri?.let { uri ->
                Box(Modifier.fillMaxWidth()) {
                    AsyncImage(
                        model = uri,
                        contentDescription = "عکس پیوست",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp)
                            .clip(PulseShapes.Control),
                    )
                    FilledTonalIconButton(
                        onClick = { imageUri = null },
                        modifier = Modifier.align(Alignment.TopEnd).padding(8.dp),
                    ) { Icon(Icons.Rounded.Close, contentDescription = "حذف عکس") }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = launchCamera, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.PhotoCamera, null, Modifier.size(ButtonDefaults.IconSize))
                    Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                    Text(if (imageUri == null) "دوربین" else "عکس دوباره")
                }
                OutlinedButton(
                    onClick = { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Rounded.PhotoLibrary, null, Modifier.size(ButtonDefaults.IconSize))
                    Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                    Text("گالری")
                }
            }
            if (cameraUnavailable) {
                Text(
                    "دوربین در دسترس نیست؛ از گالری انتخاب کن.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                TextButton(onClick = requestDismiss) { Text("لغو") }
                Button(
                    enabled = question.isNotBlank() || imageUri != null,
                    onClick = {
                        onSave(
                            subject.trim().ifBlank { defaultSubject },
                            question.trim().ifBlank { "نکته تصویری" },
                            note.trim(),
                            imageUri,
                        )
                    },
                ) { Text("ذخیره") }
            }
        }
    }

    if (showDiscardConfirm) {
        AlertDialog(
            onDismissRequest = { showDiscardConfirm = false },
            title = { Text("صرف‌نظر از تغییرات؟") },
            text = { Text("متن یا عکس واردشده ذخیره نشده است.") },
            confirmButton = {
                Button(
                    onClick = {
                        showDiscardConfirm = false
                        onDismiss()
                    },
                ) { Text("بستن") }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardConfirm = false }) { Text("ادامه ویرایش") }
            },
        )
    }
}
