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
                            result.code > 0 -> "HTTP ${result.code}: ${result.message.take(60)}"
                            else -> result.message.take(60)
                        }
                        switches++
                        onModelSwitch(model, nextModel, reason)
                        continue
                    }

                    if (!autoFallbackEnabled || isAuthFailure) {
                        return@withContext lastFailure
                    }
                }
            }
        }

        return@withContext lastFailure
    }

    private fun isFallbackTrigger(failure: ApiResult.Failure): Boolean {
        if (failure.isTimeout) return true
        if (failure.code == 429 || failure.code == 503 || failure.code == 409) return true
        if (failure.code in VortexDefaults.fallbackTriggerCodes) return true
        if (failure.code == 404) return true
        if (failure.code < 0) return true
        return false
    }

    private fun executeGenerateRequest(
        apiKey: String,
        model: String,
        instructionText: String,
        timeoutSeconds: Long
    ): ApiResult {
        val start = System.currentTimeMillis()
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$apiKey"
        val payload = JSONObject()
            .put(
                "contents",
                JSONArray().put(
                    JSONObject().put(
                        "parts",
                        JSONArray().put(JSONObject().put("text", instructionText))
                    )
                )
            )
            .put(
                "generationConfig",
                JSONObject()
                    .put("temperature", 0.35)
                    .put("maxOutputTokens", 4096)
            )
            .toString()

        val mediaType = "application/json; charset=utf-8".toMediaType()
        val request = Request.Builder()
            .url(url)
            .post(payload.toRequestBody(mediaType))
            .build()

        return try {
            clientForTimeout(timeoutSeconds).newCall(request).execute().use { response ->
                val latency = System.currentTimeMillis() - start
                val bodyText = response.body?.string().orEmpty()
                if (response.isSuccessful) {
                    val text = extractCandidateText(bodyText)
                    if (text.isBlank()) {
                        ApiResult.Failure(
                            code = 502,
                            message = "Empty response from $model",
                            modelAttempted = model
                        )
                    } else {
                        ApiResult.Success(
                            modelUsed = model,
                            content = text,
                            latencyMs = latency,
                            timeoutSeconds = timeoutSeconds
                        )
                    }
                } else {
                    val errMsg = extractJsonError(bodyText).ifBlank { "HTTP ${response.code}" }
                    ApiResult.Failure(
                        code = response.code,
                        message = errMsg,
                        modelAttempted = model,
                        isTimeout = response.code == 408 || response.code == 504
                    )
                }
            }
        } catch (e: SocketTimeoutException) {
            ApiResult.Failure(
                code = 408,
                message = "Timed out after ${timeoutSeconds}s on $model",
                modelAttempted = model,
                isTimeout = true
            )
        } catch (e: InterruptedIOException) {
            ApiResult.Failure(
                code = 408,
                message = e.message ?: "I/O timeout after ${timeoutSeconds}s on $model",
                modelAttempted = model,
                isTimeout = true
            )
        } catch (e: IOException) {
            ApiResult.Failure(
                code = -1,
                message = e.message ?: "Network I/O failure on $model",
                modelAttempted = model,
                isTimeout = false
            )
        } catch (e: Exception) {
            ApiResult.Failure(
                code = -2,
                message = e.message ?: "Unexpected client error on $model",
                modelAttempted = model,
                isTimeout = false
            )
        }
    }

    private fun buildArchitectPrompt(mode: BuildMode, repoName: String, userPrompt: String): String {
        val signingDirective = ProjectTemplateGenerator.buildSigningPromptDirective(mode, repoName)
        return """
            You are Vortex Studio Autonomous Build Engine (com.vortexstudio.ai).
            Target Mode: ${mode.label} (${mode.targetTag})
            Repository: $repoName
            Timeout Profile: ${mode.timeoutLabel}

            $signingDirective

            User Specification:
            $userPrompt

            Return a concise, production-ready implementation plan including:
            1. Project architecture & key modules/files.
            2. Key Gradle/export/dependency configuration.
            3. Persistent signing keystore & dual Artifact + GitHub Release CI verification.
            4. Final build verification checklist.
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
            Target Mode: ${mode.label} | Repository: $repoName
            The previous build attempt failed with:
            $errorContext

            $signingDirective

            Original Specification:
            $userPrompt

            Provide the exact minimal fix patch, updated workflow checks, and verification summary.
        """.trimIndent()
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
                    val text = parts.optJSONObject(i)?.optString("text").orEmpty()
                    if (text.isNotEmpty()) {
                        if (isNotEmpty()) append("\n")
                        append(text)
                    }
                }
            }.trim()
        } catch (_: Exception) {
            ""
        }
    }

    private fun extractJsonError(rawJson: String): String {
        return try {
            val obj = JSONObject(rawJson)
            obj.optJSONObject("error")?.optString("message").orEmpty()
        } catch (_: Exception) {
            ""
        }
    }
}
