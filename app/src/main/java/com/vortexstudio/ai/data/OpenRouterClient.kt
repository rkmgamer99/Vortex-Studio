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
        val apiModelId: String,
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

sealed class OpenRouterResult {
    data class Success(
        val modelUsed: String,
        val apiModelId: String,
        val content: String,
        val latencyMs: Long
    ) : OpenRouterResult()

    data class Failure(
        val code: Int,
        val message: String,
        val modelAttempted: String,
        val isTimeout: Boolean = false
    ) : OpenRouterResult()
}

class OpenRouterClient(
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
        val safeTimeout = timeoutSeconds.coerceAtLeast(15L)
        return baseClient.newBuilder()
            .connectTimeout(minOf(safeTimeout, 60L), TimeUnit.SECONDS)
            .readTimeout(safeTimeout, TimeUnit.SECONDS)
            .writeTimeout(safeTimeout, TimeUnit.SECONDS)
            .callTimeout(safeTimeout + 30L, TimeUnit.SECONDS)
            .retryOnConnectionFailure(false)
            .build()
    }

    suspend fun generateWithFallback(
        apiKey: String,
        startingModel: String,
        autoFallbackEnabled: Boolean,
        mode: BuildMode,
        repoName: String,
        userPrompt: String,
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
                code = 401,
                message = "OpenRouter API key is empty. Configure it in Settings.",
                modelAttempted = VortexDefaults.sanitizeModel(startingModel)
            )
        }

        val timeoutSeconds = resolveTimeoutSeconds(mode, timeoutOverrideSeconds)
        val queue = if (autoFallbackEnabled) {
            VortexDefaults.buildFallbackOrder(startingModel, modelPriorityOrder)
        } else {
            listOf(VortexDefaults.sanitizeModel(startingModel))
        }

        val systemPrompt = buildSystemPrompt()
        val instructionText = if (isAutoFix) {
            buildAutoFixPrompt(mode, repoName, userPrompt, errorContext, workspaceConfig)
        } else {
            buildArchitectPrompt(mode, repoName, userPrompt, workspaceConfig)
        }

        val attempted = mutableListOf<String>()
        var switches = 0
        var lastFailure = ApiResult.Failure(
            code = -1,
            message = "No OpenRouter models available.",
            modelAttempted = VortexDefaults.DEFAULT_MODEL
        )

        for (idx in queue.indices) {
            val modelKey = queue[idx]
            if (VortexDefaults.isExcludedModel(modelKey)) continue

            attempted.add(modelKey)
            onAttemptStart(modelKey, timeoutSeconds, idx + 1, queue.size)

            val result = generateCompletion(
                modelId = modelKey,
                userPrompt = instructionText,
                systemPrompt = systemPrompt,
                apiKey = cleanKey,
                timeoutSeconds = timeoutSeconds
            )

            when (result) {
                is OpenRouterResult.Success -> {
                    return@withContext ApiResult.Success(
                        modelUsed = result.modelUsed,
                        apiModelId = result.apiModelId,
                        content = result.content,
                        latencyMs = result.latencyMs,
                        fallbackSwitches = switches,
                        timeoutSeconds = timeoutSeconds
                    )
                }

                is OpenRouterResult.Failure -> {
                    onModelFailed(modelKey, result.code, result.message)
                    lastFailure = ApiResult.Failure(
                        code = result.code,
                        message = result.message,
                        modelAttempted = modelKey,
                        attemptedModels = attempted.toList(),
                        isTimeout = result.isTimeout
                    )

                    val canFallback = autoFallbackEnabled &&
                        idx < queue.lastIndex &&
                        shouldFallback(result.code, result.isTimeout)

                    if (canFallback) {
                        val nextModel = queue[idx + 1]
                        switches++
                        val reason = when {
                            result.isTimeout -> "timeout (${timeoutSeconds}s)"
                            result.code == 429 -> "HTTP 429 rate limit"
                            result.code == 503 -> "HTTP 503 unavailable"
                            result.code == 404 -> "HTTP 404 model not found"
                            else -> "HTTP ${result.code}"
                        }
                        onModelSwitch(modelKey, nextModel, reason)
                    } else {
                        return@withContext lastFailure
                    }
                }
            }
        }

        lastFailure
    }

    suspend fun generateCompletion(
        modelId: String,
        userPrompt: String,
        systemPrompt: String = "",
        apiKey: String,
        timeoutSeconds: Long = DEFAULT_TIMEOUT_SECONDS,
        maxTokens: Int? = null
    ): OpenRouterResult = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        val logicalModel = VortexDefaults.sanitizeModel(modelId)
        val apiModelId = VortexDefaults.resolveOpenRouterApiModelId(logicalModel)
        val cleanPrompt = userPrompt.trim()
        val cleanSystem = systemPrompt.trim()

        if (cleanKey.isBlank()) {
            return@withContext OpenRouterResult.Failure(
                code = 401,
                message = "HTTP 401 Unauthorized: OpenRouter API key is empty. Configure it in Settings.",
                modelAttempted = logicalModel
            )
        }
        if (cleanPrompt.isBlank()) {
            return@withContext OpenRouterResult.Failure(
                code = 400,
                message = "HTTP 400 Bad Request: Prompt cannot be empty.",
                modelAttempted = logicalModel
            )
        }

        val messages = JSONArray().apply {
            if (cleanSystem.isNotEmpty()) {
                put(
                    JSONObject().apply {
                        put("role", "system")
                        put("content", cleanSystem)
                    }
                )
            }
            put(
                JSONObject().apply {
                    put("role", "user")
                    put("content", cleanPrompt)
                }
            )
        }

        val payload = JSONObject().apply {
            put("model", apiModelId)
            put("messages", messages)
            put("temperature", 0.2)
            if (maxTokens != null && maxTokens > 0) {
                put("max_tokens", maxTokens)
            }
        }

        val request = Request.Builder()
            .url(VortexDefaults.OPENROUTER_API_URL)
            .addHeader("Authorization", "Bearer $cleanKey")
            .addHeader("Content-Type", "application/json")
            .addHeader("HTTP-Referer", VortexDefaults.OPENROUTER_HTTP_REFERER)
            .addHeader("X-Title", VortexDefaults.OPENROUTER_X_TITLE)
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()

        val client = clientForTimeout(timeoutSeconds)
        val startTime = System.currentTimeMillis()

        try {
            client.newCall(request).execute().use { response ->
                val latencyMs = System.currentTimeMillis() - startTime
                val bodyString = response.body?.string().orEmpty()

                if (!response.isSuccessful) {
                    return@withContext OpenRouterResult.Failure(
                        code = response.code,
                        message = formatHttpError(response.code, response.message, bodyString, logicalModel, apiModelId),
                        modelAttempted = logicalModel,
                        isTimeout = response.code == 408 || response.code == 504
                    )
                }

                val root = try {
                    JSONObject(bodyString)
                } catch (e: Exception) {
                    return@withContext OpenRouterResult.Failure(
                        code = 502,
                        message = "Invalid JSON returned by OpenRouter for $logicalModel: ${e.message ?: "parse error"}",
                        modelAttempted = logicalModel
                    )
                }

                val embeddedError = root.optJSONObject("error")
                if (embeddedError != null) {
                    val errCode = embeddedError.optInt("code", 503)
                    val errMsg = embeddedError.optString("message").ifBlank { "Upstream provider error" }
                    return@withContext OpenRouterResult.Failure(
                        code = errCode,
                        message = "OpenRouter [$logicalModel → $apiModelId] ($errCode): $errMsg",
                        modelAttempted = logicalModel,
                        isTimeout = errCode == 408 || errCode == 504 || errMsg.contains("timeout", ignoreCase = true)
                    )
                }

                val content = extractAssistantContent(root)
                if (content.isBlank()) {
                    return@withContext OpenRouterResult.Failure(
                        code = 503,
                        message = "OpenRouter model '$logicalModel' returned an empty completion.",
                        modelAttempted = logicalModel
                    )
                }

                val actualModel = root.optString("model").ifBlank { apiModelId }
                OpenRouterResult.Success(
                    modelUsed = logicalModel,
                    apiModelId = actualModel,
                    content = content,
                    latencyMs = latencyMs
                )
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: SocketTimeoutException) {
            OpenRouterResult.Failure(
                code = 408,
                message = "Request timed out after ${timeoutSeconds}s on $logicalModel ($apiModelId).",
                modelAttempted = logicalModel,
                isTimeout = true
            )
        } catch (e: InterruptedIOException) {
            OpenRouterResult.Failure(
                code = 408,
                message = "Connection interrupted/timed out on $logicalModel: ${e.message ?: "timeout"}.",
                modelAttempted = logicalModel,
                isTimeout = true
            )
        } catch (e: IOException) {
            val msg = e.message ?: "Network I/O error"
            val looksLikeTimeout = msg.contains("timeout", ignoreCase = true)
            OpenRouterResult.Failure(
                code = if (looksLikeTimeout) 408 else -1,
                message = "Network failure calling $logicalModel: $msg",
                modelAttempted = logicalModel,
                isTimeout = looksLikeTimeout
            )
        } catch (e: Exception) {
            OpenRouterResult.Failure(
                code = -1,
                message = "Unexpected error on $logicalModel: ${e.message ?: e.javaClass.simpleName}",
                modelAttempted = logicalModel
            )
        }
    }

    fun shouldFallback(code: Int, isTimeout: Boolean): Boolean {
        return isTimeout || code in VortexDefaults.fallbackHttpCodes
    }

    private fun extractAssistantContent(root: JSONObject): String {
        val choices = root.optJSONArray("choices") ?: return ""
        val first = choices.optJSONObject(0) ?: return ""
        val message = first.optJSONObject("message") ?: return first.optString("text").orEmpty()
        val rawContent = message.opt("content") ?: return ""
        return when (rawContent) {
            is String -> rawContent.trim()
            is JSONArray -> buildString {
                for (i in 0 until rawContent.length()) {
                    val part = rawContent.opt(i)
                    when (part) {
                        is JSONObject -> append(part.optString("text"))
                        is String -> append(part)
                    }
                }
            }.trim()
            else -> rawContent.toString().trim()
        }
    }

    private fun formatHttpError(
        code: Int,
        statusMessage: String,
        bodyString: String,
        logicalModel: String,
        apiModelId: String
    ): String {
        val parsedError = try {
            JSONObject(bodyString).optJSONObject("error")?.optString("message")
                ?.takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
        val detail = parsedError ?: statusMessage.ifBlank { "HTTP $code" }
        return when (code) {
            401 -> "HTTP 401 Unauthorized: Invalid OpenRouter API key — $detail"
            402 -> "HTTP 402 Credits Required: $detail"
            403 -> "HTTP 403 Forbidden: $detail"
            404 -> "HTTP 404 Model '$logicalModel' ($apiModelId) unavailable — $detail"
            408, 504 -> "HTTP $code Timeout on '$logicalModel' — $detail"
            429 -> "HTTP 429 Rate Limit on '$logicalModel' — $detail"
            503 -> "HTTP 503 Provider Overloaded on '$logicalModel' — $detail"
            else -> "HTTP $code on '$logicalModel' ($apiModelId): $detail"
        }
    }

    private fun buildSystemPrompt(): String {
        return """
            You are Vortex Studio AI, a principal software engineer specializing in Android (Kotlin/Jetpack Compose), Minecraft Java plugins & mods, Godot 4 games, and automation scripts.
            Respond ONLY with a single valid, parseable JSON object (no markdown fences, no commentary outside JSON) with exact schema:
            {"summary":"short build summary","files":[{"path":"relative/path/to/file","content":"complete file content"}]}
            Ensure every generated file is complete, compilable, and production-ready.
        """.trimIndent()
    }

    private fun buildArchitectPrompt(
        mode: BuildMode,
        repoName: String,
        userPrompt: String,
        config: WorkspaceBuildConfig
    ): String {
        val signingDirective = ProjectTemplateGenerator.buildSigningPromptDirective(mode, repoName, config)
        val toolchain = MinecraftJavaMapper.resolveToolchain(
            minecraftVersion = config.minecraftVersion,
            javaRuntime = config.selectedJavaRuntime,
            universalMode = config.universalMode
        )
        val modeContext = when (mode) {
            BuildMode.PLUGIN -> "Minecraft Plugin (${config.pluginPlatform.label}) for MC ${config.minecraftVersion}, Java ${toolchain.javaVersion}, Universal=${config.universalMode}"
            BuildMode.MOD -> "Minecraft Mod (${config.modLoader.label}) for MC ${config.minecraftVersion}, Java ${toolchain.javaVersion}"
            BuildMode.ANDROID_APP -> "Native Android App (Kotlin + Jetpack Compose + Material3 + Gradle 8.9 + JDK 17)"
            BuildMode.GODOT_GAME -> "Godot 4 3D Game (${config.godotGamePreset.label}, Graphics=${config.godotGraphicsTier.label}, Style=${config.godotRealismPreset.label})"
            BuildMode.SCRIPT -> "Automation Script (${config.scriptRuntime.label}, .${config.scriptRuntime.fileExt})"
            BuildMode.MY_EDITION -> "Custom Minecraft Java Launcher APK (Kotlin + Jetpack Compose + persistent signing keystore)"
        }
        return """
            PROJECT: $repoName
            MODE: $modeContext

            $signingDirective

            USER REQUEST:
            $userPrompt

            Return ONLY the JSON object with "summary" and "files". Include complete working source files and CI workflow (.github/workflows/build.yml).
        """.trimIndent()
    }

    private fun buildAutoFixPrompt(
        mode: BuildMode,
        repoName: String,
        userPrompt: String,
        errorContext: String,
        config: WorkspaceBuildConfig
    ): String {
        val signingDirective = ProjectTemplateGenerator.buildSigningPromptDirective(mode, repoName, config)
        return """
            AUTO-FIX BUILD FAILURE FOR PROJECT: $repoName (${mode.label})

            $signingDirective

            ORIGINAL GOAL:
            $userPrompt

            BUILD / CI ERROR LOGS:
            $errorContext

            Fix the root cause completely. Return ONLY the JSON object with "summary" and "files" containing every modified/required complete file.
        """.trimIndent()
    }

    companion object {
        private const val DEFAULT_TIMEOUT_SECONDS = 180L
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
