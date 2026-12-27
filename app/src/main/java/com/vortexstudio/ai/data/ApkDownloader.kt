package com.vortexstudio.ai.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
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

    private fun sanitizeFileBase(name: String): String {
        return name.replace(Regex("[^a-zA-Z0-9._-]"), "_")
    }

    private fun isValidApkFile(file: File): Boolean {
        return file.exists() && file.isFile && file.length() > 50_000L
    }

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
                return@withContext ApkDownloadResult.Failure("Download was canceled by user.", partFile.length())
            }

            try {
                val currentOffset = if (partFile.exists()) partFile.length() else 0L
                val reqBuilder = Request.Builder()
                    .url(assetInfo.apiAssetUrl.ifBlank { assetInfo.browserDownloadUrl })
                    .addHeader("Accept", "application/octet-stream")
                    .addHeader("User-Agent", "VortexStudio-Mobile")

                if (githubToken.isNotBlank()) {
                    reqBuilder.addHeader("Authorization", "Bearer ${githubToken.trim()}")
                }
                if (currentOffset > 0L) {
                    reqBuilder.addHeader("Range", "bytes=$currentOffset-")
                }

                client.newCall(reqBuilder.build()).execute().use { response ->
                    if (!response.isSuccessful && response.code != 206) {
                        lastError = "HTTP ${response.code}: ${response.message}"
                        return@use
                    }

                    val body = response.body ?: return@use
                    val isAppend = response.code == 206 && currentOffset > 0L
                    val totalSize = if (isAppend) {
                        currentOffset + body.contentLength()
                    } else {
                        if (body.contentLength() > 0) body.contentLength() else assetInfo.sizeBytes
                    }

                    val output = FileOutputStream(partFile, isAppend)
                    val buffer = ByteArray(32 * 1024)
                    var downloaded = if (isAppend) currentOffset else 0L

                    body.byteStream().use { input ->
                        output.use { out ->
                            var read: Int
                            while (input.read(buffer).also { read = it } != -1) {
                                if (cancelled) {
                                    return@withContext ApkDownloadResult.Failure("Canceled by user", partFile.length())
                                }
                                out.write(buffer, 0, read)
                                downloaded += read
                                onProgress(
                                    ApkDownloadProgress(
                                        fileName = safeName,
                                        bytesDownloaded = downloaded,
                                        totalBytes = totalSize,
                                        attempt = attempt,
                                        maxAttempts = MAX_ATTEMPTS,
                                        isResuming = isAppend,
                                        statusMessage = "Downloading APK (${downloaded / 1024 / 1024} MB)..."
                                    )
                                )
                            }
                        }
                    }

                    if (partFile.exists() && partFile.length() > 50_000L) {
                        if (targetFile.exists()) targetFile.delete()
                        partFile.renameTo(targetFile)
                        return@withContext ApkDownloadResult.Success(targetFile, assetInfo.releaseTag)
                    }
                }
            } catch (io: IOException) {
                lastError = io.message ?: "Network stream dropped"
            }
        }

        ApkDownloadResult.Failure(lastError, partFile.length())
    }

    private fun resolveLatestApkAsset(owner: String, repo: String, token: String): ReleaseApkAsset? {
        val url = "https://api.github.com/repos/$owner/$repo/releases/latest"
        val reqBuilder = Request.Builder()
            .url(url)
            .addHeader("Accept", "application/vnd.github+json")
            .addHeader("User-Agent", "VortexStudio-Mobile")
        if (token.isNotBlank()) {
            reqBuilder.addHeader("Authorization", "Bearer ${token.trim()}")
        }

        return try {
            client.newCall(reqBuilder.build()).execute().use { res ->
                if (!res.isSuccessful) return null
                val body = JSONObject(res.body?.string().orEmpty())
                val tag = body.optString("tag_name", "latest")
                val assets = body.optJSONArray("assets") ?: JSONArray()
                for (i in 0 until assets.length()) {
                    val asset = assets.getJSONObject(i)
                    val name = asset.optString("name", "")
                    if (name.endsWith(".apk", ignoreCase = true)) {
                        return ReleaseApkAsset(
                            name = name,
                            releaseTag = tag,
                            browserDownloadUrl = asset.optString("browser_download_url"),
                            apiAssetUrl = asset.optString("url"),
                            sizeBytes = asset.optLong("size", 0L)
                        )
                    }
                }
                null
            }
        } catch (_: Exception) {
            null
        }
    }
}
