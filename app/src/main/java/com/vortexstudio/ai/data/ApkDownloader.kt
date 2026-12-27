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

    suspend fun downloadLatestReleaseApk(
        owner: String,
        repo: String,
        githubToken: String,
        onProgress: (ApkDownloadProgress) -> Unit
    ): ApkDownloadResult = withContext(Dispatchers.IO) {
        cancelled = false
        val cleanOwner = owner.trim()
        val cleanRepo = repo.trim().substringAfterLast("/")
        if (cleanOwner.isBlank() || cleanRepo.isBlank()) {
            return@withContext ApkDownloadResult.Failure("GitHub owner and repository name are required.")
        }

        onProgress(
            ApkDownloadProgress(
                fileName = "$cleanRepo.apk",
                bytesDownloaded = 0L,
                totalBytes = -1L,
                attempt = 1,
                maxAttempts = MAX_ATTEMPTS,
                isResuming = false,
                statusMessage = "Checking GitHub Releases for $cleanOwner/$cleanRepo..."
            )
        )

        val assetInfo = resolveLatestApkAsset(cleanOwner, cleanRepo, githubToken)
            ?: return@withContext ApkDownloadResult.Failure(
                "No APK asset found in GitHub Releases for $cleanOwner/$cleanRepo. Run a workflow build first."
            )

        val safeName = sanitizeFileBase(cleanRepo) + ".apk"
        val targetFile = File(getApkDir(), safeName)
        val partFile = File(getApkDir(), "$safeName.part")
        var lastError = "Download interrupted"

        for (attempt in 1..MAX_ATTEMPTS) {
            if (cancelled) {
                return@withContext ApkDownloadResult.Failure(
                    "Download paused/cancelled. Progress saved for resume.",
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
                        "Downloading ${assetInfo.name} (attempt $attempt/$MAX_ATTEMPTS)..."
                    }
                )
            )

            val reqBuilder = Request.Builder()
                .url(assetInfo.downloadUrl)
                .header("Accept", "application/octet-stream")
                .header("User-Agent", "VortexStudio-Android")
            if (githubToken.isNotBlank()) {
                reqBuilder.header("Authorization", "Bearer $githubToken")
            }
            if (existingBytes > 0L) {
                reqBuilder.header("Range", "bytes=$existingBytes-")
            }

            try {
                client.newCall(reqBuilder.build()).execute().use { response ->
                    if (response.code == 416) {
                        // Existing partial file may already be complete
                        if (isValidApkFile(partFile)) {
                            finalizePartFile(partFile, targetFile)
                            return@withContext ApkDownloadResult.Success(targetFile, assetInfo.releaseTag)
                        } else {
                            partFile.delete()
                            lastError = "Server range mismatch; restarting download."
                        }
                    } else if (!response.isSuccessful) {
                        lastError = "HTTP ${response.code} while downloading APK"
                        if (response.code in listOf(401, 403, 404)) {
                            return@withContext ApkDownloadResult.Failure(lastError, existingBytes)
                        }
                    } else {
                        val body = response.body ?: throw IOException("Empty response body")
                        val append = response.code == 206 && existingBytes > 0L
                        val contentLen = body.contentLength()
                        val totalBytes = when {
                            append && contentLen > 0L -> existingBytes + contentLen
                            contentLen > 0L -> contentLen
                            assetInfo.sizeBytes > 0L -> assetInfo.sizeBytes
                            else -> -1L
                        }

                        var written = if (append) existingBytes else 0L
                        body.byteStream().use { input ->
                            FileOutputStream(partFile, append).use { output ->
                                val buffer = ByteArray(16 * 1024)
                                var lastNotify = 0L
                                while (true) {
                                    if (cancelled) {
                                        return@withContext ApkDownloadResult.Failure(
                                            "Download paused at ${formatBytes(written)}. Tap Retry to resume.",
                                            partialBytes = written
                                        )
                                    }
                                    val read = input.read(buffer)
                                    if (read == -1) break
                                    output.write(buffer, 0, read)
                                    written += read

                                    val now = System.currentTimeMillis()
                                    if (now - lastNotify > 160L || (totalBytes > 0 && written >= totalBytes)) {
                                        lastNotify = now
                                        onProgress(
                                            ApkDownloadProgress(
                                                fileName = safeName,
                                                bytesDownloaded = written,
                                                totalBytes = totalBytes,
                                                attempt = attempt,
                                                maxAttempts = MAX_ATTEMPTS,
                                                isResuming = append,
                                                statusMessage = if (append) {
                                                    "Resuming download (${assetInfo.releaseTag})..."
                                                } else {
                                                    "Downloading release ${assetInfo.releaseTag}..."
                                                }
                                            )
                                        )
                                    }
                                }
                                output.flush()
                            }
                        }

                        if (isValidApkFile(partFile)) {
                            finalizePartFile(partFile, targetFile)
                            return@withContext ApkDownloadResult.Success(targetFile, assetInfo.releaseTag)
                        } else {
                            partFile.delete()
                            lastError = "Downloaded file failed APK integrity verification."
                        }
                    }
                }
            } catch (e: IOException) {
                lastError = e.message ?: "Network interrupted"
            } catch (e: Exception) {
                lastError = e.message ?: "Unexpected download error"
            }

            if (attempt < MAX_ATTEMPTS) {
                val backoffMs = (1500L * attempt).coerceAtMost(8000L)
                val saved = if (partFile.exists()) partFile.length() else 0L
                onProgress(
                    ApkDownloadProgress(
                        fileName = safeName,
                        bytesDownloaded = saved,
                        totalBytes = assetInfo.sizeBytes,
                        attempt = attempt,
                        maxAttempts = MAX_ATTEMPTS,
                        isResuming = saved > 0L,
                        statusMessage = "$lastError — retrying in ${backoffMs / 1000}s..."
                    )
                )
                delay(backoffMs)
            }
        }

        val partial = if (partFile.exists()) partFile.length() else 0L
        return@withContext ApkDownloadResult.Failure(
            "Failed after $MAX_ATTEMPTS attempts: $lastError",
            partialBytes = partial
        )
    }

    fun launchInstallApk(file: File): Result<String> {
        return try {
            if (!file.exists() || !isValidApkFile(file)) {
                return Result.failure(IllegalStateException("APK file missing or corrupted."))
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                !context.packageManager.canRequestPackageInstalls()
            ) {
                val settingsIntent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}")
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(settingsIntent)
                return Result.success("Grant 'Install unknown apps' permission, then tap Install APK again.")
            }

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(installIntent)
            Result.success("Opening Android installer for ${file.name}")
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private data class ReleaseAssetInfo(
        val name: String,
        val downloadUrl: String,
        val sizeBytes: Long,
        val releaseTag: String
    )

    private fun resolveLatestApkAsset(owner: String, repo: String, token: String): ReleaseAssetInfo? {
        val latestUrl = "https://api.github.com/repos/$owner/$repo/releases/latest"
        fetchReleaseJson(latestUrl, token)?.let { obj ->
            parseApkAssetFromRelease(obj)?.let { return it }
        }

        val listUrl = "https://api.github.com/repos/$owner/$repo/releases?per_page=10"
        val reqBuilder = Request.Builder()
            .url(listUrl)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "VortexStudio-Android")
        if (token.isNotBlank()) reqBuilder.header("Authorization", "Bearer $token")
        return try {
            client.newCall(reqBuilder.build()).execute().use { res ->
                if (!res.isSuccessful) return null
                val arr = JSONArray(res.body?.string().orEmpty())
                for (i in 0 until arr.length()) {
                    val rel = arr.optJSONObject(i) ?: continue
                    parseApkAssetFromRelease(rel)?.let { return it }
                }
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun fetchReleaseJson(url: String, token: String): JSONObject? {
        val reqBuilder = Request.Builder()
            .url(url)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "VortexStudio-Android")
        if (token.isNotBlank()) reqBuilder.header("Authorization", "Bearer $token")
        return try {
            client.newCall(reqBuilder.build()).execute().use { res ->
                if (!res.isSuccessful) return null
                JSONObject(res.body?.string().orEmpty())
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun parseApkAssetFromRelease(releaseObj: JSONObject): ReleaseAssetInfo? {
        val tag = releaseObj.optString("tag_name", "latest")
        val assets = releaseObj.optJSONArray("assets") ?: return null
        for (i in 0 until assets.length()) {
            val asset = assets.optJSONObject(i) ?: continue
            val name = asset.optString("name")
            if (name.endsWith(".apk", ignoreCase = true)) {
                val downloadUrl = asset.optString("url").ifBlank { asset.optString("browser_download_url") }
                val size = asset.optLong("size", -1L)
                if (downloadUrl.isNotBlank()) {
                    return ReleaseAssetInfo(name, downloadUrl, size, tag)
                }
            }
        }
        return null
    }

    private fun finalizePartFile(partFile: File, targetFile: File) {
        if (targetFile.exists()) targetFile.delete()
        if (!partFile.renameTo(targetFile)) {
            partFile.copyTo(targetFile, overwrite = true)
            partFile.delete()
        }
    }

    private fun isValidApkFile(file: File): Boolean {
        if (!file.exists() || file.length() < 1024L) return false
        return try {
            FileInputStream(file).use { input ->
                val magic = ByteArray(2)
                val count = input.read(magic)
                count == 2 && magic[0] == 0x50.toByte() && magic[1] == 0x4B.toByte()
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun sanitizeFileBase(name: String): String {
        return name.substringAfterLast("/")
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
            .ifBlank { "vortex_app" }
    }

    private fun formatBytes(bytes: Long): String {
        return when {
            bytes >= 1024L * 1024L -> String.format("%.2f MB", bytes / (1024.0 * 1024.0))
            bytes >= 1024L -> String.format("%.1f KB", bytes / 1024.0)
            else -> "$bytes B"
        }
    }
}
