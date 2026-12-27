package com.vortexstudio.ai.data

import com.vortexstudio.ai.model.BuildMode
import com.vortexstudio.ai.model.MinecraftJavaMapper
import com.vortexstudio.ai.model.VortexDefaults
import com.vortexstudio.ai.model.WorkspaceBuildConfig
import kotlinx.coroutines.CancellationException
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

    fun resolveTimeoutSeconds(mode: BuildMode, overrideTimeoutSeconds: Long? = null): Long {
        if (overrideTimeoutSeconds != null && overrideTimeoutSeconds > 0L) {
            return if (mode == BuildMode.MY_EDITION) {
                maxOf(overrideTimeoutSeconds, VortexDefaults.LAUNCHER_TIMEOUT_SECONDS)
            } else {
                overrideTimeoutSeconds
            }
        }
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
        timeoutOverrideSeconds: Long? = null,
        onAttemptStart: (model: String, timeoutSeconds: Long, attemptIndex: Int, total: Int) -> Unit = { _, _, _, _ -> },
        onModelFailed: (model: String, code: Int, reason: String) -> Unit = { _, _, _ -> },
        onModelSwitch: (fromModel: String, toModel: String, reason: String) -> Unit = { _, _, _ -> }
    ): ApiResult = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        if (cleanKey.isBlank()) {
            return@withContext ApiResult.Failure(
                code = 400,
                message = "Gemini API key is empty. Configure it in Settings.",
                modelAttempted = VortexDefaults.sanitizeModel(startingModel)
            )
        }

        val timeoutSeconds = resolveTimeoutSeconds(mode, timeoutOverrideSeconds)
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
                apiKey = cleanKey,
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
                    val shouldSkip = shouldFallbackForResult(result)
                    val hasNext = idx < queue.lastIndex

                    if (!autoFallbackEnabled || isAuthFailure || !shouldSkip || !hasNext) {
                        return@withContext lastFailure
                    }

                    val nextModel = queue[idx + 1]
                    switches += 1
                    onModelSwitch(model, nextModel, reason)
                }
            }
        }

        lastFailure
    }

    private fun shouldFallbackForResult(failure: ApiResult.Failure): Boolean {
        if (failure.isTimeout) return true
        return when (failure.code) {
            404, 408, 429, 500, 502, 503, 504 -> true
            0 -> true
            else -> false
        }
    }

    private fun formatFailureReason(failure: ApiResult.Failure, timeoutSeconds: Long): String {
        return when {
            failure.isTimeout -> "Timeout after ${timeoutSeconds}s"
            failure.code == 429 -> "Rate limited (429)"
            failure.code == 503 -> "Overloaded / unavailable (503)"
            failure.code == 404 -> "Model unavailable (404)"
            failure.code > 0 -> "HTTP ${failure.code}: ${failure.message}"
            else -> failure.message
        }
    }

    private fun executeGenerateRequest(
        apiKey: String,
        model: String,
        instructionText: String,
        timeoutSeconds: Long
    ): ApiResult {
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$apiKey"
        val requestBody = JSONObject().apply {
            put(
                "contents",
                JSONArray().put(
                    JSONObject().apply {
                        put("role", "user")
                        put(
                            "parts",
                            JSONArray().put(
                                JSONObject().put("text", instructionText)
                            )
                        )
                    }
                )
            )
            put(
                "generationConfig",
                JSONObject().apply {
                    put("temperature", 0.35)
                    put("topP", 0.92)
                    put("maxOutputTokens", 16384)
                    put("responseMimeType", "application/json")
                }
            )
        }

        val httpClient = clientForTimeout(timeoutSeconds)
        val request = Request.Builder()
            .url(url)
            .post(requestBody.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()

        val startMs = System.currentTimeMillis()
        return try {
            httpClient.newCall(request).execute().use { response ->
                val latencyMs = System.currentTimeMillis() - startMs
                val rawBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val message = extractErrorMessage(rawBody, "HTTP ${response.code}")
                    return ApiResult.Failure(
                        code = response.code,
                        message = message,
                        modelAttempted = model
                    )
                }

                val content = extractCandidateText(rawBody)
                if (content.isBlank()) {
                    return ApiResult.Failure(
                        code = 502,
                        message = "Empty response payload from $model",
                        modelAttempted = model
                    )
                }

                ApiResult.Success(
                    modelUsed = model,
                    content = content,
                    latencyMs = latencyMs
                )
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: SocketTimeoutException) {
            ApiResult.Failure(
                code = 408,
                message = "Request timed out after ${timeoutSeconds}s",
                modelAttempted = model,
                isTimeout = true
            )
        } catch (e: InterruptedIOException) {
            ApiResult.Failure(
                code = 408,
                message = e.message ?: "Connection timed out",
                modelAttempted = model,
                isTimeout = true
            )
        } catch (e: IOException) {
            ApiResult.Failure(
                code = 0,
                message = e.message ?: "Network I/O error",
                modelAttempted = model
            )
        } catch (e: Exception) {
            ApiResult.Failure(
                code = -1,
                message = e.message ?: "Unexpected error calling $model",
                modelAttempted = model
            )
        }
    }

    private fun extractErrorMessage(rawBody: String, fallback: String): String {
        return try {
            val root = JSONObject(rawBody)
            root.optJSONObject("error")?.optString("message")?.takeIf { it.isNotBlank() } ?: fallback
        } catch (_: Exception) {
            fallback
        }
    }

    private fun extractCandidateText(rawBody: String): String {
        return try {
            val root = JSONObject(rawBody)
            val candidates = root.optJSONArray("candidates") ?: return ""
            if (candidates.length() == 0) return ""
            val parts = candidates.optJSONObject(0)
                ?.optJSONObject("content")
                ?.optJSONArray("parts") ?: return ""
            buildString {
                for (i in 0 until parts.length()) {
                    val text = parts.optJSONObject(i)?.optString("text").orEmpty()
                    if (text.isNotEmpty()) {
                        append(text)
                    }
                }
            }
        } catch (_: Exception) {
            ""
        }
    }

    private fun buildArchitectPrompt(
        mode: BuildMode,
        repoName: String,
        userPrompt: String,
        config: WorkspaceBuildConfig
    ): String {
        val signingDirective = ProjectTemplateGenerator.buildSigningPromptDirective(mode, repoName, config)
        val modeContext = buildModeContext(mode, config)
        return """
            You are Vortex Studio AI, a principal software engineer generating a complete, build-ready project.
            Project Repository: $repoName
            Target Type: ${mode.label} (${mode.targetTag})
            $modeContext

            $signingDirective

            USER REQUEST:
            $userPrompt

            STRICT OUTPUT FORMAT:
            Return ONLY a valid JSON object matching this exact schema with NO markdown fences and NO commentary:
            {
              "summary": "concise 1-sentence build summary",
              "files": [
                {
                  "path": "relative/path/to/file",
                  "content": "complete file content"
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
        val signingDirective = ProjectTemplateGenerator.buildSigningPromptDirective(mode, repoName, config)
        val modeContext = buildModeContext(mode, config)
        return """
            You are Vortex Studio AI performing an automated build repair.
            Project Repository: $repoName
            Target Type: ${mode.label} (${mode.targetTag})
            $modeContext

            $signingDirective

            ORIGINAL REQUEST:
            $originalPrompt

            BUILD / CI FAILURE LOGS TO FIX:
            $errorContext

            STRICT OUTPUT FORMAT:
            Return ONLY a valid JSON object matching this exact schema with NO markdown fences and NO commentary:
            {
              "summary": "concise 1-sentence fix summary",
              "files": [
                {
                  "path": "relative/path/to/file",
                  "content": "complete corrected file content"
                }
              ]
            }
        """.trimIndent()
    }

    private fun buildModeContext(mode: BuildMode, config: WorkspaceBuildConfig): String {
        val toolchain = MinecraftJavaMapper.resolveToolchain(config.minecraftVersion)
        return when (mode) {
            BuildMode.PLUGIN -> "Plugin Platform: ${config.pluginPlatform.label} (${config.pluginPlatform.apiSlug}) | MC: ${config.minecraftVersion} | Java ${toolchain.javaVersion}, Gradle ${toolchain.gradleVersion}"
            BuildMode.MOD -> "Mod Loader: ${config.modLoader.label} | MC: ${config.minecraftVersion} | Java ${toolchain.javaVersion}, Gradle ${toolchain.gradleVersion}"
            BuildMode.SCRIPT -> "Script Runtime: ${config.scriptRuntime.label} (.${config.scriptRuntime.fileExt})"
            BuildMode.GODOT_GAME -> {
                val realism = config.godotRealismPresets.joinToString { it.label }
                "Godot 4 Preset: ${config.godotPreset.label} | Graphics Tier: ${config.godotGraphicsTier.label} (${config.godotGraphicsTier.subtitle}) | Realism: $realism"
            }
            BuildMode.ANDROID_APP -> "Platform: Android Kotlin + Jetpack Compose (compileSdk 35, minSdk 24)"
            BuildMode.MY_EDITION -> "Platform: Custom Minecraft Java Launcher Android App (extended 30m build budget)"
        }
    }

    companion object {
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
