package com.vortexstudio.ai.data

import android.util.Base64
import com.vortexstudio.ai.model.BuildMode
import com.vortexstudio.ai.model.VortexDefaults
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.nio.charset.StandardCharsets
import java.util.concurrent.TimeUnit

data class PingResult(
    val ok: Boolean,
    val statusCode: Int,
    val message: String,
    val latencyMs: Long,
    val githubLogin: String? = null
)

data class GeneratedFileSpec(
    val path: String,
    val content: String
)

data class GitHubPushResult(
    val ok: Boolean,
    val message: String,
    val repoFullName: String,
    val filesCommitted: Int = 0
)

class NetworkClient {

    private val baseClient: OkHttpClient = OkHttpClient.Builder()
        .retryOnConnectionFailure(true)
        .build()

    val geminiClient: GeminiClient = GeminiClient(baseClient)

    private fun clientForPing(timeoutSeconds: Long): OkHttpClient {
        return baseClient.newBuilder()
            .connectTimeout(timeoutSeconds, TimeUnit.SECONDS)
            .readTimeout(timeoutSeconds, TimeUnit.SECONDS)
            .writeTimeout(timeoutSeconds, TimeUnit.SECONDS)
            .callTimeout(timeoutSeconds + 10L, TimeUnit.SECONDS)
            .build()
    }

    suspend fun generateBuildPlan(
        apiKey: String,
        model: String,
        autoFallbackEnabled: Boolean,
        mode: BuildMode,
        repoName: String,
        prompt: String,
        modelPriorityOrder: List<String> = VortexDefaults.availableModels,
        onAttemptStart: (model: String, timeoutSeconds: Long, attemptIndex: Int, total: Int) -> Unit = { _, _, _, _ -> },
        onModelFailed: (model: String, code: Int, reason: String) -> Unit = { _, _, _ -> },
        onModelSwitch: (fromModel: String, toModel: String, reason: String) -> Unit = { _, _, _ -> }
    ): ApiResult {
        return geminiClient.generateWithFallback(
            apiKey = apiKey,
            startingModel = model,
            autoFallbackEnabled = autoFallbackEnabled,
            mode = mode,
            repoName = repoName,
            prompt = prompt,
            isAutoFix = false,
            modelPriorityOrder = modelPriorityOrder,
            onAttemptStart = onAttemptStart,
            onModelFailed = onModelFailed,
            onModelSwitch = onModelSwitch
        )
    }

    suspend fun generateAutoFix(
        apiKey: String,
        model: String,
        autoFallbackEnabled: Boolean,
        mode: BuildMode,
        repoName: String,
        prompt: String,
        errorContext: String,
        modelPriorityOrder: List<String> = VortexDefaults.availableModels,
        onAttemptStart: (model: String, timeoutSeconds: Long, attemptIndex: Int, total: Int) -> Unit = { _, _, _, _ -> },
        onModelFailed: (model: String, code: Int, reason: String) -> Unit = { _, _, _ -> },
        onModelSwitch: (fromModel: String, toModel: String, reason: String) -> Unit = { _, _, _ -> }
    ): ApiResult {
        return geminiClient.generateWithFallback(
            apiKey = apiKey,
            startingModel = model,
            autoFallbackEnabled = autoFallbackEnabled,
            mode = mode,
            repoName = repoName,
            prompt = prompt,
            isAutoFix = true,
            errorContext = errorContext,
            modelPriorityOrder = modelPriorityOrder,
            onAttemptStart = onAttemptStart,
            onModelFailed = onModelFailed,
            onModelSwitch = onModelSwitch
        )
    }

    suspend fun verifyGeminiKey(apiKey: String, timeoutSeconds: Long = 25L): PingResult =
        withContext(Dispatchers.IO) {
            val start = System.currentTimeMillis()
            val url = "https://generativelanguage.googleapis.com/v1beta/models?key=$apiKey"
            val request = Request.Builder().url(url).get().build()
            return@withContext try {
                clientForPing(timeoutSeconds).newCall(request).execute().use { response ->
                    val latency = System.currentTimeMillis() - start
                    if (response.isSuccessful) {
                        PingResult(true, response.code, "Gemini API key verified", latency)
                    } else {
                        val raw = response.body?.string().orEmpty()
                        val errMsg = extractJsonError(raw).ifBlank { "HTTP ${response.code}" }
                        PingResult(false, response.code, errMsg, latency)
                    }
                }
            } catch (e: IOException) {
                PingResult(false, -1, e.message ?: "Network I/O error", System.currentTimeMillis() - start)
            } catch (e: Exception) {
                PingResult(false, -2, e.message ?: "Unexpected error", System.currentTimeMillis() - start)
            }
        }

    suspend fun verifyGitHubToken(token: String, timeoutSeconds: Long = 20L): PingResult =
        withContext(Dispatchers.IO) {
            val start = System.currentTimeMillis()
            val request = Request.Builder()
                .url("https://api.github.com/user")
                .header("Accept", "application/vnd.github+json")
                .header("Authorization", "Bearer $token")
                .header("User-Agent", "Vortex-Studio-Android")
                .get()
                .build()
            return@withContext try {
                clientForPing(timeoutSeconds).newCall(request).execute().use { response ->
                    val latency = System.currentTimeMillis() - start
                    val raw = response.body?.string().orEmpty()
                    if (response.isSuccessful) {
                        val login = JSONObject(raw).optString("login").ifBlank { null }
                        PingResult(true, response.code, "GitHub token verified", latency, githubLogin = login)
                    } else {
                        val errMsg = extractJsonError(raw).ifBlank { "HTTP ${response.code}" }
                        PingResult(false, response.code, errMsg, latency)
                    }
                }
            } catch (e: IOException) {
                PingResult(false, -1, e.message ?: "Network I/O error", System.currentTimeMillis() - start)
            } catch (e: Exception) {
                PingResult(false, -2, e.message ?: "Unexpected error", System.currentTimeMillis() - start)
            }
        }

    suspend fun pushFilesToGitHub(
        token: String,
        owner: String,
        repoName: String,
        files: List<GeneratedFileSpec>,
        commitMessage: String
    ): GitHubPushResult = withContext(Dispatchers.IO) {
        val cleanOwner = owner.trim().removePrefix("@")
        val cleanRepo = repoName.trim().substringAfterLast("/")
        val fullRepo = "$cleanOwner/$cleanRepo"
        if (token.isBlank() || cleanOwner.isBlank() || cleanRepo.isBlank()) {
            return@withContext GitHubPushResult(false, "Missing GitHub owner, token, or repo name", fullRepo)
        }

        val client = clientForPing(35L)
        val mediaType = "application/json; charset=utf-8".toMediaType()

        // Ensure repo exists
        val checkReq = Request.Builder()
            .url("https://api.github.com/repos/$fullRepo")
            .header("Accept", "application/vnd.github+json")
            .header("Authorization", "Bearer $token")
            .header("User-Agent", "Vortex-Studio-Android")
            .get()
            .build()

        val repoExists = try {
            client.newCall(checkReq).execute().use { it.isSuccessful }
        } catch (_: Exception) {
            false
        }

        if (!repoExists) {
            val createBody = JSONObject()
                .put("name", cleanRepo)
                .put("private", false)
                .put("auto_init", true)
                .put("description", "Generated by Vortex Studio Autonomous Build Engine")
                .toString()
                .toRequestBody(mediaType)
            val createReq = Request.Builder()
                .url("https://api.github.com/user/repos")
                .header("Accept", "application/vnd.github+json")
                .header("Authorization", "Bearer $token")
                .header("User-Agent", "Vortex-Studio-Android")
                .post(createBody)
                .build()
            try {
                client.newCall(createReq).execute().use { resp ->
                    if (!resp.isSuccessful && resp.code != 422) {
                        val err = extractJsonError(resp.body?.string().orEmpty()).ifBlank { "HTTP ${resp.code}" }
                        return@withContext GitHubPushResult(false, "Repo creation failed: $err", fullRepo)
                    }
                }
            } catch (e: Exception) {
                return@withContext GitHubPushResult(false, e.message ?: "Repo creation failed", fullRepo)
            }
        }

        var committed = 0
        for (file in files) {
            val cleanPath = file.path.trimStart('/')
            val existingSha = fetchFileSha(client, token, fullRepo, cleanPath)
            val encoded = Base64.encodeToString(
                file.content.toByteArray(StandardCharsets.UTF_8),
                Base64.NO_WRAP
            )
            val putJson = JSONObject().apply {
                put("message", commitMessage)
                put("content", encoded)
                if (!existingSha.isNullOrBlank()) {
                    put("sha", existingSha)
                }
            }
            val putReq = Request.Builder()
                .url("https://api.github.com/repos/$fullRepo/contents/$cleanPath")
                .header("Accept", "application/vnd.github+json")
                .header("Authorization", "Bearer $token")
                .header("User-Agent", "Vortex-Studio-Android")
                .put(putJson.toString().toRequestBody(mediaType))
                .build()

            try {
                client.newCall(putReq).execute().use { resp ->
                    if (resp.isSuccessful) {
                        committed++
                    } else {
                        val err = extractJsonError(resp.body?.string().orEmpty()).ifBlank { "HTTP ${resp.code}" }
                        return@withContext GitHubPushResult(
                            false,
                            "Failed committing $cleanPath: $err",
                            fullRepo,
                            committed
                        )
                    }
                }
            } catch (e: Exception) {
                return@withContext GitHubPushResult(
                    false,
                    "Error committing $cleanPath: ${e.message}",
                    fullRepo,
                    committed
                )
            }
        }

        GitHubPushResult(true, "Pushed $committed files to $fullRepo", fullRepo, committed)
    }

    private fun fetchFileSha(
        client: OkHttpClient,
        token: String,
        fullRepo: String,
        path: String
    ): String? {
        val req = Request.Builder()
            .url("https://api.github.com/repos/$fullRepo/contents/$path")
            .header("Accept", "application/vnd.github+json")
            .header("Authorization", "Bearer $token")
            .header("User-Agent", "Vortex-Studio-Android")
            .get()
            .build()
        return try {
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val raw = resp.body?.string().orEmpty()
                JSONObject(raw).optString("sha").ifBlank { null }
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun extractJsonError(raw: String): String {
        return try {
            val obj = JSONObject(raw)
            val errObj = obj.optJSONObject("error")
            if (errObj != null) {
                errObj.optString("message").ifBlank { errObj.optString("status") }
            } else {
                obj.optString("message")
            }
        } catch (_: Exception) {
            ""
        }
    }
}
