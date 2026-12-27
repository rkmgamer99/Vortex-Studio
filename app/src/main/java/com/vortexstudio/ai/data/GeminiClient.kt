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
        var lastFailure = ApiResult.Failure(-1, "No models available", VortexDefaults.DEFAULT_MODEL)

        for (idx in queue.indices) {
            val model = queue[idx]
            attempted.add(model)
            onAttemptStart(model, timeoutSeconds, idx + 1, queue.size)

            val result = executeGenerateRequest(
                apiKey = cleanKey,
                model = model,
                promptText = instructionText,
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
                    onModelFailed(model, result.code, result.message)

                    val canRetryNext = autoFallbackEnabled &&
                        idx < queue.lastIndex &&
                        isFallbackEligible(result)

                    if (!canRetryNext) {
                        return@withContext lastFailure
                    }

                    val nextModel = queue[idx + 1]
                    switches++
                    val reason = when {
                        result.code == 429 -> "Rate limited (429)"
                        result.code == 503 -> "Overloaded (503)"
                        result.code == 404 -> "Unavailable (404)"
                        result.isTimeout -> "Timed out"
                        else -> "HTTP ${result.code}"
                    }
                    onModelSwitch(model, nextModel, reason)
                }
            }
        }

        lastFailure
    }

    private fun isFallbackEligible(failure: ApiResult.Failure): Boolean {
        if (failure.isTimeout) return true
        return failure.code in setOf(404, 429, 500, 502, 503, 504)
    }

    private fun executeGenerateRequest(
        apiKey: String,
        model: String,
        promptText: String,
        timeoutSeconds: Long
    ): ApiResult {
        val targetModel = VortexDefaults.sanitizeModel(model)
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$targetModel:generateContent?key=$apiKey"
        val payload = JSONObject().apply {
            put(
                "contents",
                JSONArray().put(
                    JSONObject().apply {
                        put("role", "user")
                        put(
                            "parts",
                            JSONArray().put(JSONObject().put("text", promptText))
                        )
                    }
                )
            )
            put(
                "generationConfig",
                JSONObject().apply {
                    put("temperature", 0.35)
                    put("maxOutputTokens", 32768)
                }
            )
        }

        val request = Request.Builder()
            .url(url)
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()

        val startMs = System.currentTimeMillis()
        val client = clientForTimeout(timeoutSeconds)

        return try {
            client.newCall(request).execute().use { response ->
                val latency = System.currentTimeMillis() - startMs
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val message = extractErrorMessage(body, response.message.ifBlank { "HTTP ${response.code}" })
                    return ApiResult.Failure(
                        code = response.code,
                        message = message,
                        modelAttempted = targetModel
                    )
                }

                val text = extractGeneratedText(body)
                if (text.isBlank()) {
                    return ApiResult.Failure(
                        code = 502,
                        message = "Model $targetModel returned an empty response.",
                        modelAttempted = targetModel
                    )
                }

                ApiResult.Success(
                    modelUsed = targetModel,
                    content = text,
                    latencyMs = latency,
                    timeoutSeconds = timeoutSeconds
                )
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (ste: SocketTimeoutException) {
            ApiResult.Failure(
                code = 408,
                message = "Request timed out after ${timeoutSeconds}s on $targetModel (${ste.message ?: "socket timeout"})",
                modelAttempted = targetModel,
                isTimeout = true
            )
        } catch (iio: InterruptedIOException) {
            ApiResult.Failure(
                code = 408,
                message = "Connection timed out on $targetModel (${iio.message ?: "interrupted"})",
                modelAttempted = targetModel,
                isTimeout = true
            )
        } catch (ioe: IOException) {
            ApiResult.Failure(
                code = -1,
                message = "Network error on $targetModel: ${ioe.message ?: "IO failure"}",
                modelAttempted = targetModel
            )
        } catch (e: Exception) {
            ApiResult.Failure(
                code = -1,
                message = "Unexpected error on $targetModel: ${e.message ?: "unknown"}",
                modelAttempted = targetModel
            )
        }
    }

    private fun extractErrorMessage(rawBody: String, fallback: String): String {
        return try {
            JSONObject(rawBody)
                .optJSONObject("error")
                ?.optString("message")
                ?.takeIf { it.isNotBlank() }
                ?: fallback
        } catch (_: Exception) {
            fallback
        }
    }

    private fun extractGeneratedText(rawBody: String): String {
        return try {
            val root = JSONObject(rawBody)
            val candidates = root.optJSONArray("candidates") ?: return ""
            if (candidates.length() == 0) return ""
            val parts = candidates.optJSONObject(0)
                ?.optJSONObject("content")
                ?.optJSONArray("parts") ?: return ""
            buildString {
                for (i in 0 until parts.length()) {
                    val piece = parts.optJSONObject(i)?.optString("text").orEmpty()
                    append(piece)
                }
            }.trim()
        } catch (_: Exception) {
            ""
        }
    }

    private fun buildArchitectPrompt(
        mode: BuildMode,
        repoName: String,
        prompt: String,
        workspaceConfig: WorkspaceBuildConfig
    ): String {
        val signingDirective = ProjectTemplateGenerator.buildSigningPromptDirective(
            mode = mode,
            repoName = repoName,
            config = workspaceConfig
        )
        val toolchain = MinecraftJavaMapper.resolveToolchain(
            minecraftVersion = workspaceConfig.minecraftVersion,
            javaRuntime = workspaceConfig.selectedJavaRuntime,
            universalMode = workspaceConfig.universalMode
        )
        val modeContext = when (mode) {
            BuildMode.PLUGIN -> "Platform: ${workspaceConfig.pluginPlatform.label} | MC: ${toolchain.minecraftVersion} | Java: ${toolchain.javaVersion} | Universal: ${workspaceConfig.universalMode}"
            BuildMode.MOD -> "Loader: ${workspaceConfig.modLoader.label} | MC: ${toolchain.minecraftVersion} | Java: ${toolchain.javaVersion}"
            BuildMode.SCRIPT -> "Runtime: ${workspaceConfig.scriptRuntime.label} (.${workspaceConfig.scriptRuntime.fileExt})"
            BuildMode.GODOT_GAME -> "Godot 4 Preset: ${workspaceConfig.godotPreset.label} | Graphics: ${workspaceConfig.godotGraphicsTier.label} | Realism: ${workspaceConfig.godotRealismPresets.joinToString { it.label }}"
            BuildMode.ANDROID_APP -> "Platform: Android Kotlin + Jetpack Compose (compileSdk 35, minSdk 24, JDK 17)"
            BuildMode.MY_EDITION -> "Custom Minecraft Java Android Launcher (compileSdk 35, minSdk 24, JDK 17)"
        }

        return """
            You are Vortex Studio AI, a principal software engineer generating a complete, build-ready project.
            Project Name: $repoName
            Target Mode: ${mode.label}
            Target Spec: $modeContext

            User Prompt:
            $prompt

            $signingDirective

            OUTPUT STRICTLY AS A SINGLE VALID JSON OBJECT (no markdown commentary outside JSON):
            {
              "summary": "concise architecture summary",
              "files": [
                {
                  "path": "relative/path/to/file",
                  "content": "full compilable source content"
                }
              ]
            }
        """.trimIndent()
    }

    private fun buildAutoFixPrompt(
        mode: BuildMode,
        repoName: String,
        prompt: String,
        errorContext: String,
        workspaceConfig: WorkspaceBuildConfig
    ): String {
        val signingDirective = ProjectTemplateGenerator.buildSigningPromptDirective(
            mode = mode,
            repoName = repoName,
            config = workspaceConfig
        )
        return """
            You are Vortex Studio AI performing an automated build-error repair.
            Project Name: $repoName
            Mode: ${mode.label}
            Original Goal: $prompt

            Build Error Context:
            $errorContext

            $signingDirective

            Return ONLY a valid JSON object containing the fixed files:
            {
              "summary": "root cause and fix summary",
              "files": [
                {
                  "path": "relative/path/to/file",
                  "content": "complete fixed file content"
                }
              ]
            }
        """.trimIndent()
    }

    companion object {
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
