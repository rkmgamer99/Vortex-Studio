package com.vortexstudio.ai.data

import android.util.Base64
import com.vortexstudio.ai.model.BuildMode
import com.vortexstudio.ai.model.VortexDefaults
import com.vortexstudio.ai.model.WorkspaceBuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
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

data class ParsedBuildPlan(
    val summary: String,
    val files: List<GeneratedFileSpec>
)

data class GitHubPushResult(
    val ok: Boolean,
    val message: String,
    val repoFullName: String,
    val filesCommitted: Int = 0
)

data class WorkflowRunStatus(
    val id: Long,
    val status: String,
    val conclusion: String?,
    val htmlUrl: String,
    val failureSummary: String = ""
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

    suspend fun testGeminiConnection(candidateKey: String, activeModel: String): PingResult = withContext(Dispatchers.IO) {
        val cleanKey = candidateKey.trim()
        if (cleanKey.isBlank()) {
            return@withContext PingResult(false, 400, "Gemini API key is blank", 0L)
        }

        val targetModel = VortexDefaults.sanitizeModel(activeModel)
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$targetModel:generateContent?key=$cleanKey"
        val bodyJson = JSONObject().apply {
            put("contents", JSONArray().put(JSONObject().apply {
                put("parts", JSONArray().put(JSONObject().apply {
                    put("text", "ping")
                }))
            }))
            put("generationConfig", JSONObject().apply {
                put("maxOutputTokens", 4)
            })
        }

        val request = Request.Builder()
            .url(url)
            .post(bodyJson.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        val start = System.currentTimeMillis()
        val pingClient = clientForPing(15L)
        try {
            pingClient.newCall(request).execute().use { response ->
                val latency = System.currentTimeMillis() - start
                val bodyStr = response.body?.string().orEmpty()
                if (response.isSuccessful) {
                    PingResult(true, response.code, "Gemini connection active via $targetModel", latency)
                } else {
                    val errorMsg = try {
                        val errJson = JSONObject(bodyStr).optJSONObject("error")
                        errJson?.optString("message") ?: "HTTP ${response.code}"
                    } catch (_: Exception) {
                        "HTTP ${response.code}"
                    }
                    PingResult(false, response.code, errorMsg, latency)
                }
            }
        } catch (e: Exception) {
            val latency = System.currentTimeMillis() - start
            PingResult(false, 0, e.message ?: "Network error", latency)
        }
    }

    suspend fun testGitHubConnection(candidateToken: String): PingResult = withContext(Dispatchers.IO) {
        val cleanToken = candidateToken.trim()
        if (cleanToken.isBlank()) {
            return@withContext PingResult(false, 400, "GitHub token is blank", 0L)
        }

        val request = Request.Builder()
            .url("https://api.github.com/user")
            .header("Authorization", "Bearer $cleanToken")
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .header("User-Agent", "Vortex-Studio-Android")
            .get()
            .build()

        val start = System.currentTimeMillis()
        val pingClient = clientForPing(15L)
        try {
            pingClient.newCall(request).execute().use { response ->
                val latency = System.currentTimeMillis() - start
                val bodyStr = response.body?.string().orEmpty()
                if (response.isSuccessful) {
                    val login = try {
                        JSONObject(bodyStr).optString("login")
                    } catch (_: Exception) {
                        null
                    }
                    PingResult(true, response.code, "GitHub authenticated as @$login", latency, login)
                } else {
                    val errorMsg = try {
                        JSONObject(bodyStr).optString("message", "HTTP ${response.code}")
                    } catch (_: Exception) {
                        "HTTP ${response.code}"
                    }
                    PingResult(false, response.code, errorMsg, latency)
                }
            }
        } catch (e: Exception) {
            val latency = System.currentTimeMillis() - start
            PingResult(false, 0, e.message ?: "Network error", latency)
        }
    }

    suspend fun generateBuildPlan(
        apiKey: String,
        model: String,
        autoFallbackEnabled: Boolean,
        mode: BuildMode,
        repoName: String,
        prompt: String,
        workspaceConfig: WorkspaceBuildConfig = WorkspaceBuildConfig(),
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
            workspaceConfig = workspaceConfig,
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
        workspaceConfig: WorkspaceBuildConfig = WorkspaceBuildConfig(),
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
            workspaceConfig = workspaceConfig,
            isAutoFix = true,
            errorContext = errorContext,
            modelPriorityOrder = modelPriorityOrder,
            onAttemptStart = onAttemptStart,
            onModelFailed = onModelFailed,
            onModelSwitch = onModelSwitch
        )
    }

    fun parseBuildPlanJson(rawContent: String): ParsedBuildPlan? {
        val cleaned = extractJsonObjectString(rawContent)
        if (cleaned.isBlank()) return null
        return try {
            val root = JSONObject(cleaned)
            val summary = root.optString("summary", "Generated Build Plan")
            val filesArr = root.optJSONArray("files") ?: JSONArray()
            val filesList = mutableListOf<GeneratedFileSpec>()
            for (i in 0 until filesArr.length()) {
                val fObj = filesArr.optJSONObject(i) ?: continue
                val path = fObj.optString("path", "").trim()
                val content = fObj.optString("content", "")
                if (path.isNotBlank()) {
                    filesList.add(GeneratedFileSpec(path, content))
                }
            }
            ParsedBuildPlan(summary = summary, files = filesList)
        } catch (_: Exception) {
            null
        }
    }

    private fun extractJsonObjectString(raw: String): String {
        val firstBrace = raw.indexOf('{')
        val lastBrace = raw.lastIndexOf('}')
        return if (firstBrace in 0 until lastBrace) {
            raw.substring(firstBrace, lastBrace + 1)
        } else ""
    }
}
