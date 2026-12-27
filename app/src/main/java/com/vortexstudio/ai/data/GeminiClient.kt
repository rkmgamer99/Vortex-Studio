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

                    val canSwitch = autoFallbackEnabled && idx < queue.lastIndex && shouldFallback(result.code, result.isTimeout)
                    if (canSwitch) {
                        val nextModel = queue[idx + 1]
                        switches++
                        onModelSwitch(model, nextModel, "HTTP ${result.code}: ${result.message}")
                    } else {
                        return@withContext lastFailure
                    }
                }
            }
        }

        lastFailure
    }

    private fun shouldFallback(code: Int, isTimeout: Boolean): Boolean {
        if (isTimeout) return true
        return code in listOf(404, 408, 429, 500, 502, 503, 504)
    }

    private fun executeGenerateRequest(
        apiKey: String,
        model: String,
        promptText: String,
        timeoutSeconds: Long
    ): ApiResult {
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$apiKey"
        val bodyJson = JSONObject().apply {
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
                    put("temperature", 0.25)
                    put("maxOutputTokens", 32768)
                }
            )
        }

        val request = Request.Builder()
            .url(url)
            .post(bodyJson.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()

        val client = clientForTimeout(timeoutSeconds)
        val start = System.currentTimeMillis()
        return try {
            client.newCall(request).execute().use { response ->
                val latency = System.currentTimeMillis() - start
                val bodyStr = response.body?.string().orEmpty()
                if (response.isSuccessful) {
                    val root = JSONObject(bodyStr)
                    val candidates = root.optJSONArray("candidates")
                    val text = candidates
                        ?.optJSONObject(0)
                        ?.optJSONObject("content")
                        ?.optJSONArray("parts")
                        ?.let { parts ->
                            buildString {
                                for (i in 0 until parts.length()) {
                                    val p = parts.optJSONObject(i)?.optString("text").orEmpty()
                                    if (p.isNotEmpty()) append(p)
                                }
                            }
                        }.orEmpty()

                    if (text.isBlank()) {
                        ApiResult.Failure(
                            code = 502,
                            message = "Model $model returned an empty response.",
                            modelAttempted = model
                        )
                    } else {
                        ApiResult.Success(
                            modelUsed = model,
                            content = text,
                            latencyMs = latency
                        )
                    }
                } else {
                    val errorMsg = try {
                        JSONObject(bodyStr).optJSONObject("error")?.optString("message")
                            ?.takeIf { it.isNotBlank() } ?: "HTTP ${response.code}"
                    } catch (_: Exception) {
                        "HTTP ${response.code}"
                    }
                    ApiResult.Failure(
                        code = response.code,
                        message = errorMsg,
                        modelAttempted = model
                    )
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (ste: SocketTimeoutException) {
            ApiResult.Failure(
                code = 408,
                message = "Timed out after ${timeoutSeconds}s waiting for $model",
                modelAttempted = model,
                isTimeout = true
            )
        } catch (iio: InterruptedIOException) {
            ApiResult.Failure(
                code = 408,
                message = iio.message ?: "Request interrupted/timed out for $model",
                modelAttempted = model,
                isTimeout = true
            )
        } catch (io: IOException) {
            ApiResult.Failure(
                code = 0,
                message = io.message ?: "Network I/O error calling $model",
                modelAttempted = model
            )
        } catch (e: Exception) {
            ApiResult.Failure(
                code = 0,
                message = e.message ?: "Unexpected error calling $model",
                modelAttempted = model
            )
        }
    }

    private fun buildTargetSection(mode: BuildMode, config: WorkspaceBuildConfig): String {
        val toolchain = MinecraftJavaMapper.resolveToolchain(
            minecraftVersion = config.minecraftVersion,
            javaRuntime = config.selectedJavaRuntime,
            universalMode = config.universalMode
        )
        return when (mode) {
            BuildMode.PLUGIN -> if (config.universalMode) {
                "Target: Minecraft Plugin (${config.pluginPlatform.label}) | UNIVERSAL MODE (All Versions 1.16.5 – 26.x) | CI JDK ${toolchain.javaVersion} (--release ${toolchain.bytecodeTarget}) | Gradle ${toolchain.gradleVersion}"
            } else {
                "Target: Minecraft Plugin (${config.pluginPlatform.label}) | MC ${config.minecraftVersion} | ${toolchain.javaRuntime.label} | Gradle ${toolchain.gradleVersion}"
            }
            BuildMode.MOD -> if (config.universalMode) {
                "Target: Minecraft Mod (${config.modLoader.label}) | UNIVERSAL MODE (All Versions 1.16.5 – 26.x) | CI JDK ${toolchain.javaVersion} (--release ${toolchain.bytecodeTarget}) | Gradle ${toolchain.gradleVersion}"
            } else {
                "Target: Minecraft Mod (${config.modLoader.label}) | MC ${config.minecraftVersion} | ${toolchain.javaRuntime.label} | Gradle ${toolchain.gradleVersion}"
            }
            BuildMode.GODOT_GAME -> {
                val realism = config.godotRealismPresets.joinToString(", ") { it.label }.ifBlank { "Standard" }
                "Target: Godot 4 3D Game | Preset: ${config.godotGamePreset.label} | Graphics: ${config.godotGraphicsTier.label} | FX: $realism"
            }
            BuildMode.SCRIPT -> "Target: Script Automation (${config.scriptRuntime.label})"
            BuildMode.ANDROID_APP -> "Target: Android App (Kotlin / Jetpack Compose)"
            BuildMode.MY_EDITION -> "Target: My Edition (Custom Minecraft Java Launcher APK)"
        }
    }

    private fun buildArchitectPrompt(
        mode: BuildMode,
        repoName: String,
        userPrompt: String,
        workspaceConfig: WorkspaceBuildConfig
    ): String {
        val signingAndCi = ProjectTemplateGenerator.buildSigningPromptDirective(mode, repoName, workspaceConfig)
        val targetLine = buildTargetSection(mode, workspaceConfig)
        return """
            You are Vortex Studio's senior principal software engineer.
            Generate a COMPLETE, production-ready, compilable repository named "$repoName".

            $targetLine

            USER REQUEST:
            $userPrompt

            $signingAndCi

            STRICT OUTPUT FORMAT:
            Return ONLY a valid JSON object matching this exact schema (no markdown commentary outside JSON):
            {
              "summary": "Concise summary of architecture and included files",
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
        userPrompt: String,
        errorContext: String,
        workspaceConfig: WorkspaceBuildConfig
    ): String {
        val signingAndCi = ProjectTemplateGenerator.buildSigningPromptDirective(mode, repoName, workspaceConfig)
        val targetLine = buildTargetSection(mode, workspaceConfig)
        return """
            You are Vortex Studio's automated build recovery engineer.
            Fix the failing build for repository "$repoName".

            $targetLine

            ORIGINAL PROJECT REQUEST:
            $userPrompt

            BUILD ERROR CONTEXT:
            $errorContext

            $signingAndCi

            Return the COMPLETE fixed files needed to make CI pass cleanly.
            STRICT OUTPUT FORMAT:
            Return ONLY a valid JSON object:
            {
              "summary": "Root cause and fix summary",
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
