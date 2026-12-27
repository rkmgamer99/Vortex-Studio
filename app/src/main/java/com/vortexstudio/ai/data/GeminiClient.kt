package com.vortexstudio.ai.data

import com.vortexstudio.ai.model.BuildMode
import com.vortexstudio.ai.model.MinecraftJavaMapper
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
import java.io.InterruptedIOException
import java.net.SocketTimeoutException
import java.util.concurrent.TimeUnit

sealed class ApiResult {
    data class Success(
        val modelUsed: String,
        val content: String,
        val latencyMs: Long,
        val fallbackSwitches: Int = 0,
        val timeoutSeconds: Long = VortexDefaults.STANDARD_TIMEOUT_SECONDS
    ) : ApiResult()

    data class Failure(
        val code: Int,
        val message: String,
        val modelAttempted: String,
        val attemptedModels: List<String> = listOf(modelAttempted),
        val isTimeout: Boolean = false
    ) : ApiResult()
}

class GeminiClient(
    private val baseClient: OkHttpClient = OkHttpClient.Builder()
        .retryOnConnectionFailure(false)
        .build()
) {

    fun resolveTimeoutSeconds(mode: BuildMode): Long {
        return if (mode == BuildMode.MY_EDITION) {
            VortexDefaults.LAUNCHER_TIMEOUT_SECONDS
        } else {
            VortexDefaults.STANDARD_TIMEOUT_SECONDS
        }
    }

    private fun clientForTimeout(timeoutSeconds: Long): OkHttpClient {
        return baseClient.newBuilder()
            .connectTimeout(minOf(timeoutSeconds, 60L), TimeUnit.SECONDS)
            .readTimeout(timeoutSeconds, TimeUnit.SECONDS)
            .writeTimeout(timeoutSeconds, TimeUnit.SECONDS)
            .callTimeout(timeoutSeconds + 30L, TimeUnit.SECONDS)
            .retryOnConnectionFailure(false)
            .build()
    }

    suspend fun generateWithFallback(
        apiKey: String,
        startingModel: String,
        autoFallbackEnabled: Boolean,
        mode: BuildMode,
        repoName: String,
        prompt: String,
        workspaceConfig: WorkspaceBuildConfig = WorkspaceBuildConfig(),
        isAutoFix: Boolean = false,
        errorContext: String = "",
        modelPriorityOrder: List<String> = VortexDefaults.availableModels,
        onAttemptStart: (model: String, timeoutSeconds: Long, attemptIndex: Int, total: Int) -> Unit = { _, _, _, _ -> },
        onModelFailed: (model: String, code: Int, reason: String) -> Unit = { _, _, _ -> },
        onModelSwitch: (fromModel: String, toModel: String, reason: String) -> Unit = { _, _, _ -> }
    ): ApiResult = withContext(Dispatchers.IO) {
        val timeoutSeconds = resolveTimeoutSeconds(mode)
        val queue = if (autoFallbackEnabled) {
            VortexDefaults.buildFallbackOrder(startingModel, modelPriorityOrder)
        } else {
            listOf(VortexDefaults.sanitizeModel(startingModel))
        }

        val instructionText = if (isAutoFix) {
            buildAutoFixPrompt(mode, repoName, prompt, errorContext, workspaceConfig)
        } else {
            buildArchitectPrompt(mode, repoName, prompt, workspaceConfig)
        }

        val attempted = mutableListOf<String>()
        var switches = 0
        var lastFailure = ApiResult.Failure(-1, "No models available", startingModel)

        for (idx in queue.indices) {
            val model = queue[idx]
            attempted.add(model)
            onAttemptStart(model, timeoutSeconds, idx + 1, queue.size)

            val result = executeGenerateRequest(
                apiKey = apiKey,
                model = model,
                instructionText = instructionText,
                timeoutSeconds = timeoutSeconds
            )

            when (result) {
                is ApiResult.Success -> {
                    return@withContext result.copy(
                        fallbackSwitches = switches,
                        timeoutSeconds = timeoutSeconds
                    )
                }

                is ApiResult.Failure -> {
                    lastFailure = result.copy(attemptedModels = attempted.toList())
                    val reason = formatFailureReason(result, timeoutSeconds)
                    onModelFailed(model, result.code, reason)

                    val isAuthFailure = result.code == 401 || result.code == 403
                    val hasNext = idx < queue.lastIndex

                    if (autoFallbackEnabled && hasNext && !isAuthFailure) {
                        switches++
                        val nextModel = queue[idx + 1]
                        onModelSwitch(model, nextModel, reason)
                    } else {
                        return@withContext lastFailure
                    }
                }
            }
        }

        lastFailure
    }

    private fun executeGenerateRequest(
        apiKey: String,
        model: String,
        instructionText: String,
        timeoutSeconds: Long
    ): ApiResult {
        val start = System.currentTimeMillis()
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$apiKey"

        val bodyJson = JSONObject().apply {
            put("contents", JSONArray().put(JSONObject().apply {
                put("role", "user")
                put("parts", JSONArray().put(JSONObject().apply {
                    put("text", instructionText)
                }))
            }))
            put("generationConfig", JSONObject().apply {
                put("temperature", 0.2)
                put("maxOutputTokens", 8192)
                put("responseMimeType", "application/json")
            })
        }

        val request = Request.Builder()
            .url(url)
            .post(bodyJson.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        val client = clientForTimeout(timeoutSeconds)
        return try {
            client.newCall(request).execute().use { response ->
                val latency = System.currentTimeMillis() - start
                val bodyStr = response.body?.string().orEmpty()

                if (response.isSuccessful) {
                    val text = extractGeneratedText(bodyStr)
                    if (text.isNotBlank()) {
                        ApiResult.Success(
                            modelUsed = model,
                            content = text,
                            latencyMs = latency,
                            timeoutSeconds = timeoutSeconds
                        )
                    } else {
                        ApiResult.Failure(204, "Model returned empty content body", model)
                    }
                } else {
                    val errMessage = parseGeminiError(bodyStr, response.code)
                    ApiResult.Failure(response.code, errMessage, model)
                }
            }
        } catch (e: SocketTimeoutException) {
            ApiResult.Failure(408, "Request timed out after ${timeoutSeconds}s", model, isTimeout = true)
        } catch (e: InterruptedIOException) {
            ApiResult.Failure(408, "Connection interrupted/timed out", model, isTimeout = true)
        } catch (e: IOException) {
            ApiResult.Failure(503, e.message ?: "Network I/O error", model)
        } catch (e: Exception) {
            ApiResult.Failure(500, e.message ?: "Unexpected internal error", model)
        }
    }

    private fun extractGeneratedText(bodyStr: String): String {
        return try {
            val root = JSONObject(bodyStr)
            val candidates = root.optJSONArray("candidates") ?: return ""
            val first = candidates.optJSONObject(0) ?: return ""
            val content = first.optJSONObject("content") ?: return ""
            val parts = content.optJSONArray("parts") ?: return ""
            val sb = StringBuilder()
            for (i in 0 until parts.length()) {
                val part = parts.optJSONObject(i) ?: continue
                sb.append(part.optString("text", ""))
            }
            sb.toString()
        } catch (_: Exception) {
            ""
        }
    }

    private fun parseGeminiError(bodyStr: String, statusCode: Int): String {
        return try {
            val root = JSONObject(bodyStr)
            val err = root.optJSONObject("error")
            err?.optString("message") ?: "HTTP $statusCode error from Gemini"
        } catch (_: Exception) {
            "HTTP $statusCode"
        }
    }

    private fun formatFailureReason(failure: ApiResult.Failure, timeoutSeconds: Long): String {
        return when (failure.code) {
            429 -> "Rate limit / Quota exceeded (429)"
            503 -> "Service temporarily unavailable (503)"
            500 -> "Internal server error (500)"
            408 -> "Timed out after ${timeoutSeconds}s"
            401 -> "Invalid API key (401)"
            403 -> "Access forbidden (403)"
            else -> failure.message
        }
    }

    private fun buildArchitectPrompt(
        mode: BuildMode,
        repoName: String,
        prompt: String,
        config: WorkspaceBuildConfig
    ): String {
        val toolchain = MinecraftJavaMapper.resolveToolchain(config.minecraftVersion)
        return """
            You are Vortex Studio AI, an elite software architect.
            Build mode: ${mode.label}
            Target: ${mode.targetTag}
            Project Name: $repoName
            Minecraft Toolchain: MC ${config.minecraftVersion} / Java ${toolchain.javaVersion} / Gradle ${toolchain.gradleVersion}
            Godot Preset: ${config.godotPreset.label}
            Godot Tier: ${config.godotGraphicsTier.label}
            
            PROMPT:
            $prompt
            
            Return ONLY a valid JSON object matching this schema:
            {
              "summary": "Concise project summary",
              "files": [
                {
                  "path": "relative/path/to/file",
                  "content": "complete source code without truncation"
                }
              ]
            }
        """.trimIndent()
    }

    private fun buildAutoFixPrompt(
        mode: BuildMode,
        repoName: String,
        originalPrompt: String,
        errorContext: String,
        config: WorkspaceBuildConfig
    ): String {
        return """
            You are Vortex Studio Auto-Fix AI.
            A CI/CD workflow or compile failure occurred in project: $repoName
            Mode: ${mode.label}
            Target: ${mode.targetTag}
            
            ORIGINAL PROMPT:
            $originalPrompt
            
            ERROR LOGS & CONTEXT:
            $errorContext
            
            Analyze the compile/workflow error and provide fixed source files.
            Return ONLY a valid JSON object matching this schema:
            {
              "summary": "Fixed issue summary",
              "files": [
                {
                  "path": "relative/path/to/file",
                  "content": "fixed source code"
                }
              ]
            }
        """.trimIndent()
    }
}
