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
        .retryOnConnectionFailure(true)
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
            .connectTimeout(timeoutSeconds, TimeUnit.SECONDS)
            .readTimeout(timeoutSeconds, TimeUnit.SECONDS)
            .writeTimeout(timeoutSeconds, TimeUnit.SECONDS)
            .callTimeout(timeoutSeconds + 30L, TimeUnit.SECONDS)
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
        onAttemptStart: (model: String, timeoutSeconds: Long, attemptIndex: Int, total: Int) -> Unit = { _, _, _, _ -> },
        onModelSwitch: (fromModel: String, toModel: String, reason: String) -> Unit = { _, _, _ -> }
    ): ApiResult = withContext(Dispatchers.IO) {
        val timeoutSeconds = resolveTimeoutSeconds(mode)
        val queue = if (autoFallbackEnabled) {
            VortexDefaults.buildFallbackOrder(startingModel)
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

                    val isAuthFailure = result.code == 401 || result.code == 403
                    val shouldSwitch = autoFallbackEnabled &&
                        !isAuthFailure &&
                        idx < queue.lastIndex &&
                        isFallbackTrigger(result)

                    if (shouldSwitch) {
                        val nextModel = queue[idx + 1]
                        val reason = when {
                            result.isTimeout -> "Timeout (${timeoutSeconds}s)"
                            result.code in VortexDefaults.fallbackTriggerCodes -> "HTTP ${result.code}"
                            result.code > 0 -> "HTTP ${result.code}: ${result.message.take(72)}"
                            else -> result.message.take(72)
                        }
                        switches++
                        onModelSwitch(model, nextModel, reason)
                    } else {
                        return@withContext lastFailure
                    }
                }
            }
        }

        return@withContext lastFailure
    }

    private fun isFallbackTrigger(failure: ApiResult.Failure): Boolean {
        if (failure.isTimeout) return true
        if (failure.code in VortexDefaults.fallbackTriggerCodes) return true
        if (failure.code in setOf(404, 500, 502, 504)) return true
        val lower = failure.message.lowercase()
        return lower.contains("timeout") ||
            lower.contains("timed out") ||
            lower.contains("rate limit") ||
            lower.contains("quota") ||
            lower.contains("overloaded") ||
            lower.contains("unavailable") ||
            lower.contains("conflict")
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
            put(
                "contents",
                JSONArray().put(
                    JSONObject().put(
                        "parts",
                        JSONArray().put(JSONObject().put("text", instructionText))
                    )
                )
            )
            put(
                "generationConfig",
                JSONObject()
                    .put("temperature", 0.32)
                    .put("maxOutputTokens", 1024)
            )
        }

        val request = Request.Builder()
            .url(url)
            .post(bodyJson.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        return try {
            clientForTimeout(timeoutSeconds).newCall(request).execute().use { response ->
                val latency = System.currentTimeMillis() - start
                val rawBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val apiMsg = extractErrorMessage(rawBody).ifBlank { "HTTP ${response.code}" }
                    ApiResult.Failure(
                        code = response.code,
                        message = apiMsg,
                        modelAttempted = model,
                        isTimeout = response.code == 408 || response.code == 504
                    )
                } else {
                    val text = extractGeminiText(rawBody)
                    if (text.isBlank()) {
                        ApiResult.Failure(
                            code = response.code,
                            message = "Empty response body from Gemini",
                            modelAttempted = model
                        )
                    } else {
                        ApiResult.Success(
                            modelUsed = model,
                            content = text.trim(),
                            latencyMs = latency,
                            timeoutSeconds = timeoutSeconds
                        )
                    }
                }
            }
        } catch (e: SocketTimeoutException) {
            ApiResult.Failure(
                code = 408,
                message = "Request timed out after ${timeoutSeconds}s (${e.message ?: "socket timeout"})",
                modelAttempted = model,
                isTimeout = true
            )
        } catch (e: InterruptedIOException) {
            ApiResult.Failure(
                code = 408,
                message = "Connection timed out after ${timeoutSeconds}s (${e.message ?: "interrupted I/O"})",
                modelAttempted = model,
                isTimeout = true
            )
        } catch (e: IOException) {
            val msg = e.message ?: "Network I/O error"
            val looksLikeTimeout = msg.contains("timeout", ignoreCase = true) ||
                msg.contains("timed out", ignoreCase = true)
            ApiResult.Failure(
                code = if (looksLikeTimeout) 408 else -1,
                message = msg,
                modelAttempted = model,
                isTimeout = looksLikeTimeout
            )
        } catch (e: Exception) {
            ApiResult.Failure(
                code = -2,
                message = e.message ?: "Unexpected client/JSON error",
                modelAttempted = model
            )
        }
    }

    private fun buildArchitectPrompt(mode: BuildMode, repoName: String, prompt: String): String {
        val signingRules = ProjectTemplateGenerator.buildSigningPromptDirective(mode, repoName)
        return buildString {
            append("You are Vortex Studio autonomous build architect.\n")
            append("Produce a concise, production-ready architecture, signing, and CI build plan (max 12 bullet points).\n")
            append("Repository: ").append(repoName).append("\n")
            append("Mode: ").append(mode.label).append(" (").append(mode.targetTag).append(")\n")
            append("Timeout Window: ").append(mode.timeoutLabel).append("\n")
            append(signingRules).append("\n")
            append("User Build Prompt: ").append(prompt)
        }
    }

    private fun buildAutoFixPrompt(
        mode: BuildMode,
        repoName: String,
        prompt: String,
        errorContext: String
    ): String {
        return buildString {
            append("You are Vortex Studio Auto-Fix Engine.\n")
            append("A build error occurred. Diagnose the root cause and output a concise concrete fix checklist (max 8 bullet points).\n")
            append("Repository: ").append(repoName).append("\n")
            append("Mode: ").append(mode.label).append(" (").append(mode.targetTag).append(")\n")
            append("Build Error: ").append(errorContext.ifBlank { "Unknown build/CI error" }).append("\n")
            append("Original Prompt: ").append(prompt).append("\n")
            append("Preserve applicationId and persistent signing keystore configs so updates install seamlessly.")
        }
    }

    private fun extractGeminiText(rawBody: String): String {
        return try {
            val root = JSONObject(rawBody)
            val candidates = root.optJSONArray("candidates") ?: return ""
            val first = candidates.optJSONObject(0) ?: return ""
            val content = first.optJSONObject("content") ?: return ""
            val parts = content.optJSONArray("parts") ?: return ""
            buildString {
                for (i in 0 until parts.length()) {
                    val part = parts.optJSONObject(i) ?: continue
                    val text = part.optString("text")
                    if (text.isNotBlank()) {
                        if (isNotEmpty()) append("\n")
                        append(text)
                    }
                }
            }
        } catch (_: Exception) {
            ""
        }
    }

    private fun extractErrorMessage(rawBody: String): String {
        return try {
            val root = JSONObject(rawBody)
            root.optJSONObject("error")?.optString("message").orEmpty()
        } catch (_: Exception) {
            ""
        }
    }
}
