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
                instruction = instructionText,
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

                    val canFallback = autoFallbackEnabled && idx < queue.lastIndex
                    val isRateOrServerLimit = result.code == 429 || result.code == 503 || result.code == 500 || result.isTimeout
                    if (canFallback && isRateOrServerLimit) {
                        val nextModel = queue[idx + 1]
                        switches++
                        onModelSwitch(model, nextModel, "HTTP ${result.code}: ${result.message}")
                    } else if (!canFallback) {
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
        instruction: String,
        timeoutSeconds: Long
    ): ApiResult {
        val client = clientForTimeout(timeoutSeconds)
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$apiKey"

        val bodyJson = JSONObject().apply {
            put(
                "contents",
                JSONArray().put(
                    JSONObject().apply {
                        put(
                            "parts",
                            JSONArray().put(JSONObject().put("text", instruction))
                        )
                    }
                )
            )
            put(
                "generationConfig",
                JSONObject().apply {
                    put("temperature", 0.2)
                    put("maxOutputTokens", 8192)
                    put("responseMimeType", "application/json")
                }
            )
        }

        val request = Request.Builder()
            .url(url)
            .post(bodyJson.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()

        val start = System.currentTimeMillis()
        try {
            client.newCall(request).execute().use { response ->
                val latency = System.currentTimeMillis() - start
                val bodyStr = response.body?.string().orEmpty()

                if (!response.isSuccessful) {
                    val errorDetail = parseErrorMessage(bodyStr, response.code)
                    return ApiResult.Failure(
                        code = response.code,
                        message = errorDetail,
                        modelAttempted = model,
                        isTimeout = false
                    )
                }

                val content = extractTextFromGeminiResponse(bodyStr)
                if (content.isBlank()) {
                    return ApiResult.Failure(
                        code = 204,
                        message = "Gemini returned an empty text payload",
                        modelAttempted = model
                    )
                }

                return ApiResult.Success(
                    modelUsed = model,
                    content = content,
                    latencyMs = latency
                )
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (ste: SocketTimeoutException) {
            return ApiResult.Failure(
                code = 408,
                message = "Request timed out after ${timeoutSeconds}s: ${ste.message ?: "SocketTimeout"}",
                modelAttempted = model,
                isTimeout = true
            )
        } catch (iio: InterruptedIOException) {
            return ApiResult.Failure(
                code = 408,
                message = "Request interrupted / timed out: ${iio.message}",
                modelAttempted = model,
                isTimeout = true
            )
        } catch (ioe: IOException) {
            return ApiResult.Failure(
                code = 0,
                message = ioe.message ?: "Network I/O error",
                modelAttempted = model
            )
        } catch (e: Exception) {
            return ApiResult.Failure(
                code = -1,
                message = e.message ?: "Unexpected error",
                modelAttempted = model
            )
        }
    }

    private fun parseErrorMessage(body: String, code: Int): String {
        return try {
            val json = JSONObject(body)
            val err = json.optJSONObject("error")
            err?.optString("message")?.takeIf { it.isNotBlank() } ?: "HTTP $code error"
        } catch (_: Exception) {
            if (body.isNotBlank()) body.take(200) else "HTTP $code error"
        }
    }

    private fun extractTextFromGeminiResponse(body: String): String {
        return try {
            val root = JSONObject(body)
            val candidates = root.optJSONArray("candidates") ?: return ""
            if (candidates.length() == 0) return ""
            val first = candidates.getJSONObject(0)
            val content = first.optJSONObject("content") ?: return ""
            val parts = content.optJSONArray("parts") ?: return ""
            val sb = StringBuilder()
            for (i in 0 until parts.length()) {
                val part = parts.getJSONObject(i)
                sb.append(part.optString("text", ""))
            }
            sb.toString()
        } catch (_: Exception) {
            ""
        }
    }

    private fun buildArchitectPrompt(
        mode: BuildMode,
        repoName: String,
        prompt: String,
        config: WorkspaceBuildConfig
    ): String {
        val toolchain = MinecraftJavaMapper.resolveToolchain(config.minecraftVersion)
        val signingDirective = ProjectTemplateGenerator.buildSigningPromptDirective(mode, repoName, config)
        return """
            You are MinxForge AI Engine in Vortex Studio.
            Create a PRODUCTION-READY, FULLY COMPILABLE project repository in JSON format.
            
            PROJECT SPECIFICATIONS:
            - Name: $repoName
            - Target Mode: ${mode.label} (${mode.targetTag})
            - User Prompt: $prompt
            - Minecraft Version: ${config.minecraftVersion} (Java ${toolchain.javaVersion}, Gradle ${toolchain.gradleVersion})
            - Plugin Platform: ${config.pluginPlatform.label}
            - Mod Loader: ${config.modLoader.label}
            - Script Runtime: ${config.scriptRuntime.label}
            - Godot Preset: ${config.godotPreset.label}
            - Godot Graphics Tier: ${config.godotGraphicsTier.label}
            
            SIGNING & CI REQUIREMENTS:
            $signingDirective
            
            OUTPUT FORMAT REQUIREMENTS:
            Return ONLY a valid JSON object matching this schema, no extra markdown or backticks:
            {
              "summary": "Concise architectural summary of files created",
              "files": [
                {
                  "path": "relative/path/to/file",
                  "content": "complete valid file content without truncations"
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
        return """
            You are MinxForge AI Engine in Vortex Studio Auto-Fix Mode.
            Analyze and repair the build failure for repository: $repoName (${mode.label}).
            
            ORIGINAL PROMPT:
            $originalPrompt
            
            ERROR LOG / FAILURE DIAGNOSTIC:
            $errorContext
            
            MANDATORY CI DIRECTIVE:
            $signingDirective
            
            OUTPUT FORMAT REQUIREMENTS:
            Return ONLY a valid JSON object matching this schema, no extra text:
            {
              "summary": "Summary of fixes applied",
              "files": [
                {
                  "path": "relative/path/to/fixed/file",
                  "content": "complete repaired file content"
                }
              ]
            }
        """.trimIndent()
    }

    companion object {
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
