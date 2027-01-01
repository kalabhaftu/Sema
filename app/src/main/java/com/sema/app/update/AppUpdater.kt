package com.sema.app.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

data class UpdateInfo(
    val tagName: String,
    val versionName: String,
    val releaseNotes: String,
    val apkDownloadUrl: String?,
    val releasePageUrl: String
)

sealed class UpdateState {
    data object Idle : UpdateState()
    data object Checking : UpdateState()
    data class UpToDate(val message: String) : UpdateState()
    data class Available(val info: UpdateInfo) : UpdateState()
    data class Downloading(val info: UpdateInfo, val progressPercent: Int) : UpdateState()
    data class ReadyToInstall(val info: UpdateInfo, val apkFile: File) : UpdateState()
    data class NeedsInstallPermission(val info: UpdateInfo, val apkFile: File) : UpdateState()
    data class Error(val message: String, val fallbackUrl: String) : UpdateState()
}

enum class InstallOutcome {
    LAUNCHED,
    NEEDS_PERMISSION,
    FAILED_OPENED_BROWSER
}

object AppUpdater {
    const val GITHUB_REPO = "kalabhaftu/Sema"
    const val LATEST_RELEASE_API_URL = "https://api.github.com/repos/$GITHUB_REPO/releases/latest"
    const val RELEASES_PAGE_URL = "https://github.com/$GITHUB_REPO/releases/latest"

    private const val CONNECT_TIMEOUT_MS = 10_000
    private const val READ_TIMEOUT_MS = 20_000
    private const val UPDATES_SUBDIR = "updates"

    suspend fun checkForUpdate(currentVersion: String): UpdateState = withContext(Dispatchers.IO) {
        var conn: HttpURLConnection? = null
        try {
            conn = (URL(LATEST_RELEASE_API_URL).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "Sema-Android")
            }

            val code = conn.responseCode
            if (code == HttpURLConnection.HTTP_NOT_FOUND) {
                return@withContext UpdateState.UpToDate("No GitHub release published yet (v$currentVersion)")
            }
            if (code !in 200..299) {
                return@withContext UpdateState.Error(
                    message = "Update check failed (HTTP $code)",
                    fallbackUrl = RELEASES_PAGE_URL
                )
            }

            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            val tag = json.optString("tag_name").trim()
            val remoteVersion = tag.removePrefix("v").removePrefix("V").trim()
            val htmlUrl = json.optString("html_url").ifBlank { RELEASES_PAGE_URL }
            val notes = json.optString("body").trim()

            if (remoteVersion.isEmpty()) {
                return@withContext UpdateState.UpToDate("No newer release found (v$currentVersion)")
            }

            val assets = json.optJSONArray("assets")
            var preferredApkUrl: String? = null
            var fallbackApkUrl: String? = null
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val name = asset.optString("name").lowercase()
                    val url = asset.optString("browser_download_url").takeIf { it.isNotBlank() } ?: continue
                    if (name.endsWith(".apk")) {
                        if (!name.contains("unsigned")) {
                            preferredApkUrl = url
                            break
                        } else if (fallbackApkUrl == null) {
                            fallbackApkUrl = url
                        }
                    }
                }
            }

            if (compareVersions(remoteVersion, currentVersion) > 0) {
                UpdateState.Available(
                    UpdateInfo(
                        tagName = tag,
                        versionName = remoteVersion,
                        releaseNotes = notes,
                        apkDownloadUrl = preferredApkUrl ?: fallbackApkUrl,
                        releasePageUrl = htmlUrl
                    )
                )
            } else {
                UpdateState.UpToDate("You're on the latest version (v$currentVersion)")
            }
        } catch (t: Throwable) {
            UpdateState.Error(
                message = "Could not check for updates: ${t.localizedMessage ?: "network error"}",
                fallbackUrl = RELEASES_PAGE_URL
            )
        } finally {
            conn?.disconnect()
        }
    }

    suspend fun downloadApk(
        context: Context,
        info: UpdateInfo,
        onProgress: (Int) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        val downloadUrl = info.apkDownloadUrl
            ?: return@withContext Result.failure(IllegalStateException("Release has no APK asset"))

        val updatesDir = File(context.cacheDir, UPDATES_SUBDIR).apply {
            mkdirs()
            listFiles()?.forEach { old -> old.delete() }
        }
        val safeTag = info.tagName.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val targetFile = File(updatesDir, "Sema-$safeTag.apk")

        var conn: HttpURLConnection? = null
        try {
            conn = (URL(downloadUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("User-Agent", "Sema-Android")
            }

            val code = conn.responseCode
            if (code !in 200..299) {
                return@withContext Result.failure(IllegalStateException("Download failed (HTTP $code)"))
            }

            val totalBytes = conn.contentLengthLong
            var downloaded = 0L
            var lastReported = -1

            conn.inputStream.use { input ->
                FileOutputStream(targetFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        if (totalBytes > 0L) {
                            val pct = ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 100)
                            if (pct != lastReported) {
                                lastReported = pct
                                onProgress(pct)
                            }
                        }
                    }
                    output.flush()
                }
            }

            if (downloaded <= 0L || !targetFile.exists() || targetFile.length() <= 0L) {
                targetFile.delete()
                return@withContext Result.failure(IllegalStateException("Downloaded APK is empty"))
            }

            onProgress(100)
            Result.success(targetFile)
        } catch (t: Throwable) {
            runCatching { targetFile.delete() }
            Result.failure(t)
        } finally {
            conn?.disconnect()
        }
    }

    fun canRequestPackageInstalls(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun installApkOrOpenBrowser(
        context: Context,
        apkFile: File,
        fallbackUrl: String
    ): InstallOutcome {
        if (!apkFile.exists() || apkFile.length() <= 0L) {
            openInBrowser(context, fallbackUrl)
            return InstallOutcome.FAILED_OPENED_BROWSER
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !canRequestPackageInstalls(context)) {
            val opened = runCatching {
                val permIntent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}")
                ).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(permIntent)
            }.isSuccess
            return if (opened) {
                InstallOutcome.NEEDS_PERMISSION
            } else {
                openInBrowser(context, fallbackUrl)
                InstallOutcome.FAILED_OPENED_BROWSER
            }
        }

        return try {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(installIntent)
            InstallOutcome.LAUNCHED
        } catch (_: Throwable) {
            openInBrowser(context, fallbackUrl)
            InstallOutcome.FAILED_OPENED_BROWSER
        }
    }

    fun openInBrowser(context: Context, url: String) {
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    internal fun compareVersions(a: String, b: String): Int {
        val partsA = a.split('.').map { it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
        val partsB = b.split('.').map { it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
        val maxLen = maxOf(partsA.size, partsB.size)
        for (i in 0 until maxLen) {
            val va = partsA.getOrElse(i) { 0 }
            val vb = partsB.getOrElse(i) { 0 }
            if (va != vb) return va.compareTo(vb)
        }
        return 0
    }
}
