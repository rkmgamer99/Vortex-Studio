package com.vortexstudio.ai.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.TimeUnit

data class ApkDownloadProgress(
    val fileName: String,
    val bytesDownloaded: Long,
    val totalBytes: Long,
    val attempt: Int,
    val maxAttempts: Int,
    val isResuming: Boolean,
    val statusMessage: String
)

sealed class ApkDownloadResult {
    data class Success(val file: File, val releaseTag: String, val shaHint: String = "") : ApkDownloadResult()
    data class Failure(val message: String, val partialBytes: Long = 0L) : ApkDownloadResult()
}

private data class ReleaseApkAsset(
    val name: String,
    val releaseTag: String,
    val browserDownloadUrl: String,
    val apiAssetUrl: String,
    val sizeBytes: Long
)

class ApkDownloader(
    private val context: Context,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(45, TimeUnit.SECONDS)
        .readTimeout(180, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .retryOnConnectionFailure(true)
        .build()
) {
    companion object {
        const val MAX_ATTEMPTS = 4
    }

    @Volatile
    private var cancelled = false

    fun cancel() {
        cancelled = true
    }

    fun getApkDir(): File = File(context.cacheDir, "apks").apply { mkdirs() }

    fun getCachedApkForRepo(repoName: String): File? {
        val safePrefix = sanitizeFileBase(repoName)
        val dir = getApkDir()
        val exact = File(dir, "$safePrefix.apk")
        if (exact.exists() && isValidApkFile(exact)) return exact
        return dir.listFiles()?.firstOrNull {
            it.name.startsWith(safePrefix) && it.name.endsWith(".apk") && isValidApkFile(it)
        }
    }

    fun getPartialBytes(repoName: String): Long {
        val safeName = sanitizeFileBase(repoName) + ".apk.part"
        val part = File(getApkDir(), safeName)
        return if (part.exists()) part.length() else 0L
    }

    fun clearPartial(repoName: String) {
        val safeName = sanitizeFileBase(repoName) + ".apk.part"
        val part = File(getApkDir(), safeName)
        if (part.exists()) part.delete()
    }

    suspend fun downloadLatestReleaseApk(
        owner: String,
        repo: String,
        githubToken: String,
        resetPartial: Boolean = false,
        onProgress: (ApkDownloadProgress) -> Unit
    ): ApkDownloadResult = withContext(Dispatchers.IO) {
        cancelled = false
        val cleanOwner = owner.trim()
        val cleanRepo = repo.trim().substringAfterLast("/")
        if (cleanOwner.isBlank() || cleanRepo.isBlank()) {
            return@withContext ApkDownloadResult.Failure("GitHub owner and repository name are required.")
        }

        val safeName = sanitizeFileBase(cleanRepo) + ".apk"
        val targetFile = File(getApkDir(), safeName)
        val partFile = File(getApkDir(), "$safeName.part")
        if (resetPartial && partFile.exists()) {
            partFile.delete()
        }

        onProgress(
            ApkDownloadProgress(
                fileName = safeName,
                bytesDownloaded = if (partFile.exists()) partFile.length() else 0L,
                totalBytes = -1L,
                attempt = 1,
                maxAttempts = MAX_ATTEMPTS,
                isResuming = partFile.exists() && partFile.length() > 0L,
                statusMessage = "Checking GitHub Releases for $cleanOwner/$cleanRepo..."
            )
        )

        val assetInfo = resolveLatestApkAsset(cleanOwner, cleanRepo, githubToken)
            ?: return@withContext ApkDownloadResult.Failure(
                "No APK asset found in GitHub Releases for $cleanOwner/$cleanRepo. Run a workflow build first.",
                partialBytes = if (partFile.exists()) partFile.length() else 0L
            )

        var lastError = "Download interrupted"

        for (attempt in 1..MAX_ATTEMPTS) {
            if (cancelled) {
                return@withContext ApkDownloadResult.Failure(
                    "Download paused. Progress saved for safe resume.",
                    partialBytes = if (partFile.exists()) partFile.length() else 0L
                )
            }

            val existingBytes = if (partFile.exists()) partFile.length() else 0L
            val isResuming = existingBytes > 0L

            onProgress(
                ApkDownloadProgress(
                    fileName = safeName,
                    bytesDownloaded = existingBytes,
                    totalBytes = assetInfo.sizeBytes,
                    attempt = attempt,
                    maxAttempts = MAX_ATTEMPTS,
                    isResuming = isResuming,
                    statusMessage = if (isResuming) {
                        "Resuming ${assetInfo.name} from ${formatBytes(existingBytes)} (attempt $attempt/$MAX_ATTEMPTS)..."
                    } else {
                        "Downloading ${assetInfo.name} (${assetInfo.releaseTag}, attempt $attempt/$MAX_ATTEMPTS)..."
                    }
                )
            )

            try {
                val useApiUrl = githubToken.isNotBlank() && assetInfo.apiAssetUrl.isNotBlank()
                val url = if (useApiUrl) assetInfo.apiAssetUrl else assetInfo.browserDownloadUrl
                val reqBuilder = Request.Builder()
                    .url(url)
                    .header("User-Agent", "VortexStudio-Android")
                    .header("Accept", if (useApiUrl) "application/octet-stream" else "*/*")

                if (githubToken.isNotBlank() && useApiUrl) {
                    reqBuilder.header("Authorization", "Bearer $githubToken")
                }
                if (isResuming) {
                    reqBuilder.header("Range", "bytes=$existingBytes-")
                }

                client.newCall(reqBuilder.build()).execute().use { response ->
                    if (response.code == 416 && partFile.exists() && isValidApkFile(partFile)) {
                        movePartToTarget(partFile, targetFile)
                        return@withContext ApkDownloadResult.Success(
                            file = targetFile,
                            releaseTag = assetInfo.releaseTag,
                            shaHint = computeSha256Short(targetFile)
                        )
                    }

                    if (response.code == 416) {
                        partFile.delete()
                        lastError = "Range reset required (HTTP 416) — retrying cleanly"
                    } else if (!response.isSuccessful && response.code != 206) {
                        lastError = "HTTP ${response.code} downloading APK"
                    } else {
                        val append = response.code == 206 && isResuming
                        val body = response.body ?: throw IOException("Empty response body")
                        val contentLen = body.contentLength()
                        val totalExpected = when {
                            append && contentLen > 0 -> existingBytes + contentLen
                            contentLen > 0 -> contentLen
                            else -> assetInfo.sizeBytes
                        }

                        var downloaded = if (append) existingBytes else 0L
                        body.byteStream().use { input ->
                            FileOutputStream(partFile, append).use { output ->
                                val buffer = ByteArray(16 * 1024)
                                var lastEmit = 0L
                                while (true) {
                                    if (cancelled) {
                                        output.flush()
                                        return@withContext ApkDownloadResult.Failure(
                                            "Download paused at ${formatBytes(downloaded)}. Resume anytime.",
                                            partialBytes = downloaded
                                        )
                                    }
                                    val read = input.read(buffer)
                                    if (read == -1) break
                                    output.write(buffer, 0, read)
                                    downloaded += read

                                    val now = System.currentTimeMillis()
                                    if (now - lastEmit >= 120L || (totalExpected > 0 && downloaded >= totalExpected)) {
                                        lastEmit = now
                                        onProgress(
                                            ApkDownloadProgress(
                                                fileName = safeName,
                                                bytesDownloaded = downloaded,
                                                totalBytes = totalExpected,
                                                attempt = attempt,
                                                maxAttempts = MAX_ATTEMPTS,
                                                isResuming = append,
                                                statusMessage = "${formatBytes(downloaded)} / ${if (totalExpected > 0) formatBytes(totalExpected) else "?"} (${assetInfo.releaseTag})"
                                            )
                                        )
                                    }
                                }
                                output.flush()
                            }
                        }

                        if (!isValidApkFile(partFile)) {
                            partFile.delete()
                            throw IOException("Downloaded file failed APK integrity verification")
                        }

                        movePartToTarget(partFile, targetFile)
                        return@withContext ApkDownloadResult.Success(
                            file = targetFile,
                            releaseTag = assetInfo.releaseTag,
                            shaHint = computeSha256Short(targetFile)
                        )
                    }
                }
            } catch (e: IOException) {
                lastError = e.message ?: "Network interrupted during download"
            } catch (e: Exception) {
                lastError = e.message ?: "Unexpected download error"
            }

            if (attempt < MAX_ATTEMPTS && !cancelled) {
                val backoffMs = when (attempt) {
                    1 -> 1500L
                    2 -> 3000L
                    else -> 5000L
                }
                onProgress(
                    ApkDownloadProgress(
                        fileName = safeName,
                        bytesDownloaded = if (partFile.exists()) partFile.length() else 0L,
                        totalBytes = assetInfo.sizeBytes,
                        attempt = attempt,
                        maxAttempts = MAX_ATTEMPTS,
                        isResuming = partFile.exists() && partFile.length() > 0L,
                        statusMessage = "$lastError — retrying in ${backoffMs / 1000}s..."
                    )
                )
                delay(backoffMs)
            }
        }

        return@withContext ApkDownloadResult.Failure(
            message = "$lastError (after $MAX_ATTEMPTS attempts). Partial progress saved.",
            partialBytes = if (partFile.exists()) partFile.length() else 0L
        )
    }

    fun installApk(file: File): Result<Unit> {
        if (!file.exists() || !isValidApkFile(file)) {
            return Result.failure(IllegalStateException("APK file is missing or invalid."))
        }
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
                val settingsIntent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}")
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(settingsIntent)
                return Result.failure(IllegalStateException("Allow 'Install unknown apps' for Vortex Studio, then tap Install APK again."))
            }
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(installIntent)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun resolveLatestApkAsset(owner: String, repo: String, token: String): ReleaseApkAsset? {
        val urls = listOf(
            "https://api.github.com/repos/$owner/$repo/releases/latest",
            "https://api.github.com/repos/$owner/$repo/releases?per_page=10"
        )
        for (url in urls) {
            val req = Request.Builder()
                .url(url)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "VortexStudio-Android")
                .apply { if (token.isNotBlank()) header("Authorization", "Bearer $token") }
                .get()
                .build()

            try {
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use
                    val body = resp.body?.string().orEmpty()
                    if (body.trimStart().startsWith("[")) {
                        val arr = JSONArray(body)
                        for (i in 0 until arr.length()) {
                            val asset = parseReleaseForApk(arr.optJSONObject(i))
                            if (asset != null) return asset
                        }
                    } else {
                        val asset = parseReleaseForApk(JSONObject(body))
                        if (asset != null) return asset
                    }
                }
            } catch (_: Exception) {
            }
        }
        return null
    }

    private fun parseReleaseForApk(release: JSONObject?): ReleaseApkAsset? {
        if (release == null) return null
        val tag = release.optString("tag_name", "latest")
        val assets = release.optJSONArray("assets") ?: return null
        for (i in 0 until assets.length()) {
            val asset = assets.optJSONObject(i) ?: continue
            val name = asset.optString("name", "")
            if (name.endsWith(".apk", ignoreCase = true)) {
                return ReleaseApkAsset(
                    name = name,
                    releaseTag = tag,
                    browserDownloadUrl = asset.optString("browser_download_url", ""),
                    apiAssetUrl = asset.optString("url", ""),
                    sizeBytes = asset.optLong("size", -1L)
                )
            }
        }
        return null
    }

    private fun movePartToTarget(part: File, target: File) {
        if (target.exists()) target.delete()
        if (!part.renameTo(target)) {
            part.copyTo(target, overwrite = true)
            part.delete()
        }
    }

    private fun isValidApkFile(file: File): Boolean {
        if (!file.exists() || file.length() < 1024L) return false
        return try {
            FileInputStream(file).use { fis ->
                val header = ByteArray(4)
                if (fis.read(header) != 4) return false
                header[0] == 'P'.code.toByte() &&
                    header[1] == 'K'.code.toByte() &&
                    header[2] == 0x03.toByte() &&
                    header[3] == 0x04.toByte()
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun computeSha256Short(file: File): String {
        return try {
            val digest = MessageDigest.getInstance("SHA-256")
            FileInputStream(file).use { fis ->
                val buf = ByteArray(8192)
                while (true) {
                    val n = fis.read(buf)
                    if (n <= 0) break
                    digest.update(buf, 0, n)
                }
            }
            digest.digest().joinToString("") { "%02x".format(it) }.take(12)
        } catch (_: Exception) {
            ""
        }
    }

    private fun sanitizeFileBase(repoName: String): String {
        return repoName.substringAfterLast("/")
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
            .ifBlank { "app" }
    }

    fun formatBytes(bytes: Long): String {
        if (bytes < 0) return "0 B"
        return when {
            bytes >= 1024L * 1024L -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
            bytes >= 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
            else -> "$bytes B"
        }
    }
}
