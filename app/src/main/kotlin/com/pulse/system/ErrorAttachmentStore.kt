package com.pulse.system

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import java.util.UUID

class ErrorAttachmentStore(private val context: Context) {
    private val dir: File
        get() = File(context.filesDir, "error_attachments").apply { mkdirs() }

    private val captureDir: File
        get() = File(context.cacheDir, "captures").apply { mkdirs() }

    /**
     * G16: content:// target for ActivityResultContracts.TakePicture. The photo lands in cache and is
     * copied into [dir] by [importFromUri] on save; [clearCaptures] removes the temporaries.
     */
    fun createCaptureUri(): Uri {
        val file = File(captureDir, "capture_${UUID.randomUUID()}.jpg")
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    fun clearCaptures() {
        runCatching { captureDir.listFiles()?.forEach { it.delete() } }
    }

    fun importFromUri(uri: Uri): String? {
        val filename = "${UUID.randomUUID()}.jpg"
        val dest = File(dir, filename)
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                dest.outputStream().use { output -> input.copyTo(output) }
            }
            if (dest.exists() && dest.length() > 0L) filename else null
        }.getOrNull()
    }

    fun resolveLocalFile(relativeName: String?): File? {
        if (relativeName.isNullOrBlank()) return null
        val file = File(dir, relativeName)
        return file.takeIf { it.exists() }
    }
}
