package com.pulse.data.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.pulse.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

@Serializable
data class GitHubReleaseAsset(
    val name: String = "",
    val size: Long = 0L,
    val browser_download_url: String = "",
)

@Serializable
data class GitHubReleaseDto(
    val tag_name: String = "",
    val name: String = "",
    val body: String = "",
    val prerelease: Boolean = false,
    val draft: Boolean = false,
    val html_url: String = "",
    val assets: List<GitHubReleaseAsset> = emptyList(),
)

data class AvailableAppUpdate(
    val versionTag: String,
    val title: String,
    val releaseNotes: String,
    val apkDownloadUrl: String,
    val apkSizeBytes: Long,
    val htmlUrl: String,
    val isPrerelease: Boolean,
)

class AppUpdateChecker(
    private val context: Context,
) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    suspend fun checkForUpdate(
        currentVersion: String = BuildConfig.VERSION_NAME,
    ): Result<AvailableAppUpdate?> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("https://api.github.com/repos/theParsosa/PulseApp/releases?per_page=10")
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "PulseApp/${BuildConfig.VERSION_NAME}")
                .build()

            val body = client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    error("خطا در بررسی نسخه جدید (HTTP ${resp.code})")
                }
                resp.body.string()
            }

            val currentIsStable = parseVersion(currentVersion).preParts.isEmpty()
            val releases = json.decodeFromString<List<GitHubReleaseDto>>(body)
            val candidate = releases
                .asSequence()
                .filter { !it.draft }
                .filter { !currentIsStable || !it.prerelease }
                .mapNotNull { rel ->
                    val apkAsset = rel.assets.firstOrNull { it.name.endsWith(".apk", ignoreCase = true) }
                        ?: return@mapNotNull null
                    rel to apkAsset
                }
                .filter { (rel, _) -> compareVersions(rel.tag_name, currentVersion) > 0 }
                .maxWithOrNull { a, b -> compareVersions(a.first.tag_name, b.first.tag_name) }
                ?: return@runCatching null

            val (rel, asset) = candidate
            AvailableAppUpdate(
                versionTag = rel.tag_name,
                title = rel.name.ifBlank { rel.tag_name },
                releaseNotes = rel.body.trim(),
                apkDownloadUrl = asset.browser_download_url,
                apkSizeBytes = asset.size,
                htmlUrl = rel.html_url,
                isPrerelease = rel.prerelease,
            )
        }
    }

    suspend fun downloadApk(
        downloadUrl: String,
        onProgress: (Float) -> Unit,
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
            val outFile = File(updatesDir, "pulse-update.apk")
            if (outFile.exists()) outFile.delete()

            val req = Request.Builder()
                .url(downloadUrl)
                .header("User-Agent", "PulseApp/${BuildConfig.VERSION_NAME}")
                .build()

            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    error("دانلود فایل به‌روزرسانی انجام نشد (HTTP ${resp.code})")
                }
                val respBody = resp.body
                val totalBytes = respBody.contentLength().coerceAtLeast(1L)
                respBody.byteStream().use { input ->
                    FileOutputStream(outFile).use { output ->
                        val buf = ByteArray(16 * 1024)
                        var downloaded = 0L
                        while (true) {
                            val read = input.read(buf)
                            if (read <= 0) break
                            output.write(buf, 0, read)
                            downloaded += read
                            onProgress((downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f))
                        }
                        output.flush()
                    }
                }
            }
            onProgress(1f)
            outFile
        }
    }

    fun canRequestPackageInstalls(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }

    fun openInstallPermissionSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}"),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }
    }

    fun launchApkInstaller(apkFile: File) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile,
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    companion object {
        /**
         * Compares two semantic version strings such as "v0.9.0-beta.3" and "0.9.0-beta.2-preview".
         * Returns >0 if a > b, <0 if a < b, 0 if equal.
         */
        fun compareVersions(aRaw: String, bRaw: String): Int {
            val a = parseVersion(aRaw)
            val b = parseVersion(bRaw)
            for (i in 0..2) {
                val cmp = a.core[i].compareTo(b.core[i])
                if (cmp != 0) return cmp
            }
            // Stable release (no pre-release tag) is newer than a pre-release of the same core version
            if (a.preParts.isEmpty() && b.preParts.isNotEmpty()) return 1
            if (a.preParts.isNotEmpty() && b.preParts.isEmpty()) return -1
            val maxPre = maxOf(a.preParts.size, b.preParts.size)
            for (i in 0 until maxPre) {
                val pa = a.preParts.getOrNull(i) ?: return -1
                val pb = b.preParts.getOrNull(i) ?: return 1
                val na = pa.toIntOrNull()
                val nb = pb.toIntOrNull()
                val cmp = when {
                    na != null && nb != null -> na.compareTo(nb)
                    na != null -> -1
                    nb != null -> 1
                    else -> pa.compareTo(pb)
                }
                if (cmp != 0) return cmp
            }
            return 0
        }

        private data class ParsedSemVer(val core: IntArray, val preParts: List<String>)

        private fun parseVersion(raw: String): ParsedSemVer {
            val clean = raw.trim().removePrefix("v").removePrefix("V")
                .substringBefore("+")
                .replace("-preview", "")
            val dashIdx = clean.indexOf('-')
            val coreStr = if (dashIdx >= 0) clean.substring(0, dashIdx) else clean
            val preStr = if (dashIdx >= 0) clean.substring(dashIdx + 1) else ""
            val nums = coreStr.split('.').mapNotNull { it.toIntOrNull() }
            val core = intArrayOf(
                nums.getOrElse(0) { 0 },
                nums.getOrElse(1) { 0 },
                nums.getOrElse(2) { 0 },
            )
            val preParts = if (preStr.isBlank()) emptyList() else preStr.split('.', '-')
            return ParsedSemVer(core, preParts)
        }
    }
}
