package com.vortexstudio.ai.data

import com.vortexstudio.ai.model.BuildMode
import com.vortexstudio.ai.model.VortexDefaults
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
            buildAutoFixPrompt(mode, repoName, prompt, errorContext)
        } else {
            buildArchitectPrompt(mode, repoName, prompt)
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
                    val shouldSwitch = autoFallbackEnabled &&
                        !isAuthFailure &&
                        idx < queue.lastIndex &&
                        isFallbackTrigger(result)

                    if (shouldSwitch) {
                        val nextModel = queue[idx + 1]
                        switches++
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
        val payload = JSONObject().apply {
            put(
                "contents",
                JSONArray().put(
                    JSONObject().apply {
                        put("role", "user")
                        put(
                            "parts",
                            JSONArray().put(JSONObject().put("text", instructionText))
                        )
                    }
                )
            )
            put(
                "generationConfig",
                JSONObject().apply {
                    put("temperature", 0.25)
                    put("maxOutputTokens", 8192)
                }
            )
        }

        val mediaType = "application/json; charset=utf-8".toMediaType()
        val request = Request.Builder()
            .url(url)
            .post(payload.toString().toRequestBody(mediaType))
            .build()

        return try {
            clientForTimeout(timeoutSeconds).newCall(request).execute().use { response ->
                val latency = System.currentTimeMillis() - start
                val rawBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val apiError = extractGeminiError(rawBody).ifBlank { "HTTP ${response.code}" }
                    return ApiResult.Failure(
                        code = response.code,
                        message = apiError,
                        modelAttempted = model,
                        isTimeout = response.code == 408 || response.code == 504
                    )
                }
                val text = extractCandidateText(rawBody)
                if (text.isBlank()) {
                    return ApiResult.Failure(
                        code = 502,
                        message = "Empty response payload from $model",
                        modelAttempted = model
                    )
                }
                ApiResult.Success(
                    modelUsed = model,
                    content = text,
                    latencyMs = latency,
                    timeoutSeconds = timeoutSeconds
                )
            }
        } catch (e: SocketTimeoutException) {
            ApiResult.Failure(
                code = 408,
                message = e.message ?: "Socket timeout after ${timeoutSeconds}s",
                modelAttempted = model,
                isTimeout = true
            )
        } catch (e: InterruptedIOException) {
            ApiResult.Failure(
                code = 408,
                message = e.message ?: "Request timed out after ${timeoutSeconds}s",
                modelAttempted = model,
                isTimeout = true
            )
        } catch (e: IOException) {
            ApiResult.Failure(
                code = -1,
                message = e.message ?: "Network I/O error",
                modelAttempted = model
            )
        } catch (e: Exception) {
            ApiResult.Failure(
                code = -2,
                message = e.message ?: "Unexpected Gemini engine error",
                modelAttempted = model
            )
        }
    }

    private fun isFallbackTrigger(failure: ApiResult.Failure): Boolean {
        if (failure.isTimeout) return true
        if (failure.code in VortexDefaults.fallbackTriggerCodes) return true
        if (failure.code <= 0) return true
        val lower = failure.message.lowercase()
        return "quota" in lower ||
            "rate" in lower ||
            "overload" in lower ||
            "unavailable" in lower ||
            "resource_exhausted" in lower ||
            "not found" in lower
    }

    private fun formatFailureReason(failure: ApiResult.Failure, timeoutSeconds: Long): String {
        return when {
            failure.code == 429 -> "HTTP 429 Quota/Rate-Limit (${failure.message.take(72)})"
            failure.code == 503 -> "HTTP 503 Overloaded/Unavailable (${failure.message.take(72)})"
            failure.isTimeout -> "Timeout after ${timeoutSeconds}s"
            failure.code in listOf(500, 502, 504) -> "HTTP ${failure.code} Server Error"
            failure.code == 404 -> "HTTP 404 Model Not Found"
            failure.code > 0 -> "HTTP ${failure.code}: ${failure.message.take(72)}"
            else -> failure.message.take(80)
        }
    }

    private fun extractCandidateText(rawJson: String): String {
        return try {
            val root = JSONObject(rawJson)
            val candidates = root.optJSONArray("candidates") ?: return ""
            if (candidates.length() == 0) return ""
            val content = candidates.optJSONObject(0)?.optJSONObject("content") ?: return ""
            val parts = content.optJSONArray("parts") ?: return ""
            buildString {
                for (i in 0 until parts.length()) {
                    val partText = parts.optJSONObject(i)?.optString("text").orEmpty()
                    if (partText.isNotEmpty()) {
                        append(partText)
                    }
                }
            }.trim()
        } catch (_: Exception) {
            ""
        }
    }

    private fun extractGeminiError(rawJson: String): String {
        return try {
            val err = JSONObject(rawJson).optJSONObject("error") ?: return ""
            val status = err.optString("status")
            val message = err.optString("message")
            listOf(status, message).filter { it.isNotBlank() }.joinToString(": ")
        } catch (_: Exception) {
            ""
        }
    }

    private fun buildArchitectPrompt(mode: BuildMode, repoName: String, userPrompt: String): String {
        val signingDirective = ProjectTemplateGenerator.buildSigningPromptDirective(mode, repoName)
        return """
            You are Vortex Studio Autonomous Build Architect.
            Target Mode: ${mode.label} (${mode.targetTag})
            Repository Name: $repoName
            Timeout Window: ${mode.timeoutLabel}

            $signingDirective

            USER SPECIFICATION:
            $userPrompt

            OUTPUT REQUIREMENT:
            Return a valid JSON object ONLY with schema:
            {
              "summary": "concise build summary",
              "files": [
                { "path": "relative/path", "content": "complete file content" }
              ]
            }
        """.trimIndent()
    }

    private fun buildAutoFixPrompt(
        mode: BuildMode,
        repoName: String,
        userPrompt: String,
        errorContext: String
    ): String {
        val signingDirective = ProjectTemplateGenerator.buildSigningPromptDirective(mode, repoName)
        return """
            You are Vortex Studio Autonomous Auto-Fix Engine.
            Target Mode: ${mode.label} (${mode.targetTag})
            Repository Name: $repoName

            PREVIOUS FAILURE CONTEXT:
            $errorContext

            $signingDirective

            ORIGINAL USER SPECIFICATION:
            $userPrompt

            OUTPUT REQUIREMENT:
            Fix the root cause and return a valid JSON object ONLY with schema:
            {
              "summary": "concise fix summary",
              "files": [
                { "path": "relative/path", "content": "complete fixed file content" }
              ]
            }
        """.trimIndent()
    }
}
