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
                    val shouldSwitch = autoFallbackEnabled &&
                        !isAuthFailure &&
                        idx < queue.lastIndex &&
                        isFallbackTrigger(result)

                    if (shouldSwitch) {
                        val nextModel = queue[idx + 1]
                        switches++
                        onModelSwitch(model, nextModel, reason)
                    } else if (!autoFallbackEnabled || isAuthFailure) {
                        break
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
            put("contents", JSONArray().apply {
                put(JSONObject().apply {
                    put("role", "user")
                    put("parts", JSONArray().apply {
                        put(JSONObject().apply {
                            put("text", instructionText)
                        })
                    })
                })
            })
            put("generationConfig", JSONObject().apply {
                put("temperature", 0.25)
                put("responseMimeType", "application/json")
            })
        }

        val body = payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
        val request = Request.Builder().url(url).post(body).build()

        return try {
            clientForTimeout(timeoutSeconds).newCall(request).execute().use { response ->
                val latency = System.currentTimeMillis() - start
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val errMsg = extractApiErrorMessage(raw).ifBlank { "HTTP ${response.code}" }
                    return ApiResult.Failure(response.code, errMsg, model)
                }
                val text = extractCandidateText(raw)
                if (text.isBlank()) {
                    return ApiResult.Failure(response.code, "Empty response from $model", model)
                }
                ApiResult.Success(modelUsed = model, content = text, latencyMs = latency)
            }
        } catch (e: SocketTimeoutException) {
            ApiResult.Failure(-1, "Timed out after ${timeoutSeconds}s", model, isTimeout = true)
        } catch (e: InterruptedIOException) {
            ApiResult.Failure(-1, "Request interrupted / timed out (${e.message ?: "timeout"})", model, isTimeout = true)
        } catch (e: IOException) {
            ApiResult.Failure(-1, e.message ?: "Network error", model)
        } catch (e: Exception) {
            ApiResult.Failure(-1, e.message ?: "Unexpected error", model)
        }
    }

    private fun isFallbackTrigger(failure: ApiResult.Failure): Boolean {
        if (failure.isTimeout) return true
        return failure.code in setOf(404, 408, 429, 500, 502, 503, 504, -1)
    }

    private fun formatFailureReason(failure: ApiResult.Failure, timeoutSeconds: Long): String {
        return if (failure.isTimeout) {
            "Timeout (${timeoutSeconds}s)"
        } else if (failure.code > 0) {
            "HTTP ${failure.code}: ${failure.message}"
        } else {
            failure.message
        }
    }

    private fun extractCandidateText(rawJson: String): String {
        return try {
            val root = JSONObject(rawJson)
            val candidates = root.optJSONArray("candidates") ?: return ""
            if (candidates.length() == 0) return ""
            val content = candidates.getJSONObject(0).optJSONObject("content") ?: return ""
            val parts = content.optJSONArray("parts") ?: return ""
            buildString {
                for (i in 0 until parts.length()) {
                    append(parts.getJSONObject(i).optString("text", ""))
                }
            }.trim()
        } catch (_: Exception) {
            ""
        }
    }

    private fun extractApiErrorMessage(rawJson: String): String {
        return try {
            val root = JSONObject(rawJson)
            root.optJSONObject("error")?.optString("message").orEmpty()
        } catch (_: Exception) {
            rawJson.take(180)
        }
    }

    private fun buildArchitectPrompt(
        mode: BuildMode,
        repoName: String,
        prompt: String,
        config: WorkspaceBuildConfig
    ): String {
        val signingDirective = ProjectTemplateGenerator.buildSigningPromptDirective(mode, repoName, config)
        val modeInstructions = buildModeInstructions(mode, repoName, config)

        return """
You are Vortex Studio Autonomous Software & Game Architect.
Generate a complete, compilable, production-ready repository for "$repoName".

WORKSPACE MODE: ${mode.label}
$modeInstructions

$signingDirective

USER SPECIFICATION:
$prompt

STRICT OUTPUT FORMAT:
Return ONLY a single valid JSON object (no markdown fences, no commentary) matching:
{
  "summary": "Concise summary of generated architecture and files",
  "files": [
    {
      "path": "relative/path/to/file",
      "content": "complete file content"
    }
  ]
}

REQUIREMENTS:
- Every file must be complete and compilable with zero TODOs or placeholders.
- Include .github/workflows/build.yml matching the target mode and toolchain.
        """.trimIndent()
    }

    private fun buildAutoFixPrompt(
        mode: BuildMode,
        repoName: String,
        prompt: String,
        errorContext: String,
        config: WorkspaceBuildConfig
    ): String {
        val modeInstructions = buildModeInstructions(mode, repoName, config)
        return """
You are Vortex Studio Autonomous Build Repair Engineer.
Fix all build/compile/export failures for repository "$repoName" in mode ${mode.label}.

$modeInstructions

ORIGINAL USER SPECIFICATION:
$prompt

FAILED BUILD / ERROR CONTEXT:
$errorContext

STRICT OUTPUT FORMAT:
Return ONLY a single valid JSON object (no markdown fences) matching:
{
  "summary": "Summary of fixes applied",
  "files": [
    {
      "path": "relative/path/to/file",
      "content": "complete repaired file content"
    }
  ]
}
        """.trimIndent()
    }

    private fun buildModeInstructions(
        mode: BuildMode,
        repoName: String,
        config: WorkspaceBuildConfig
    ): String {
        val toolchain = MinecraftJavaMapper.resolveToolchain(config.minecraftVersion)
        val pkgSuffix = ProjectTemplateGenerator.sanitizePackageSuffix(repoName)

        return when (mode) {
            BuildMode.PLUGIN -> """
                MINECRAFT PLUGIN SPECIFICATION:
                - Platform: ${config.pluginPlatform.label} (${config.pluginPlatform.apiSlug})
                - Target Minecraft Version: ${config.minecraftVersion}
                - Java & Gradle Toolchain: Java ${toolchain.javaVersion}, Gradle ${toolchain.gradleVersion} (${toolchain.compatibilityNote})
                - Include build.gradle.kts with JavaToolchainLanguageVersion.of(${toolchain.javaVersion}), settings.gradle.kts, src/main/resources/plugin.yml, src/main/resources/config.yml, and complete Java/Kotlin plugin classes (main plugin class, commands, tab completers, event listeners).
            """.trimIndent()

            BuildMode.MOD -> """
                MINECRAFT MOD SPECIFICATION:
                - Mod Loader: ${config.modLoader.label}
                - Target Minecraft Version: ${config.minecraftVersion}
                - Java & Gradle Toolchain: Java ${toolchain.javaVersion}, Gradle ${toolchain.gradleVersion} (${toolchain.compatibilityNote})
                - Include build.gradle (or build.gradle.kts), gradle.properties, settings.gradle, proper loader metadata (fabric.mod.json for Fabric, META-INF/mods.toml for Forge, or META-INF/neoforge.mods.toml for NeoForge), mod entrypoint, registries, blocks/items/events, and assets/lang JSON.
            """.trimIndent()

            BuildMode.ANDROID_APP -> """
                ANDROID APP SPECIFICATION:
                - Language/UI: Kotlin + Jetpack Compose Material 3 (compileSdk 35, minSdk 24, targetSdk 35).
                - Fixed applicationId: "com.vortexstudio.$pkgSuffix".
                - Include settings.gradle.kts, build.gradle.kts, app/build.gradle.kts, gradle.properties, AndroidManifest.xml, MainActivity.kt, theme/screens/ViewModel, and proguard-rules.pro.
            """.trimIndent()

            BuildMode.GODOT_GAME -> {
                val realismList = if (config.godotRealismPresets.isEmpty()) {
                    "Standard Mobile Lighting"
                } else {
                    config.godotRealismPresets.joinToString(", ") { it.label }
                }
                """
                GODOT 4.3 COMPLETE TEXT-BASED GAME PROJECT SPECIFICATION:
                - Game Preset: ${config.godotPreset.label}
                - Graphics Quality Tier: ${config.godotGraphicsTier.label} (${config.godotGraphicsTier.description})
                - Enabled Realism Presets: $realismList
                - Target Android Package: "com.vortexstudio.$pkgSuffix"
                - MANDATORY TEXT-BASED GODOT 4 FILES (zero external binary .glb/.png/.ogg files so it exports cleanly headlessly):
                  1) project.godot (config_version=5, Mobile/GLES3 settings matching ${config.godotGraphicsTier.shortLabel} tier, render scale ${config.godotGraphicsTier.renderScale}, input actions, autoloads).
                  2) .tscn scene files: main world scene (scenes/main.tscn), player/vehicle scene, offline AI bot scene, and CanvasLayer mobile HUD/controls scene.
                  3) .gd GDScript 2.0 files: player/vehicle controller, offline AI bot controller (waypoints/steering/state machine), procedural mesh & terrain/track builder (BoxMesh, CylinderMesh, SphereMesh, PlaneMesh, SurfaceTool, StandardMaterial3D, FastNoiseLite/NoiseTexture2D), and GraphicsManager.gd implementing ${config.godotGraphicsTier.shortLabel} tier toggles + enabled realism presets ($realismList: WorldEnvironment, Sky/HDRI procedural sky, Soft Shadows on DirectionalLight3D, Volumetric Fog, GPUParticles3D, Planar Reflection shader/subviewport if enabled, ACES/AgX Color Grading).
                  4) Mobile touch controls: on-screen TouchScreenButton / virtual joystick & action buttons scaled for portrait/landscape phones.
                  5) export_presets.cfg with [preset.0] named "Android" configured for headless APK export.
                """.trimIndent()
            }

            BuildMode.SCRIPT -> """
                SCRIPT & AUTOMATION SPECIFICATION:
                - Primary Runtime: ${config.scriptRuntime.label}
                - Include main entrypoint script, modular helper modules, dependency manifest (requirements.txt / package.json if applicable), automated verification tests, sample config, and README.md.
            """.trimIndent()

            BuildMode.MY_EDITION -> """
                MY EDITION (CUSTOM MINECRAFT JAVA LAUNCHER) SPECIFICATION:
                - Build a custom Minecraft Java Edition Android Launcher app in Kotlin + Jetpack Compose Material 3.
                - Target Minecraft Version Support: ${config.minecraftVersion} (Java ${toolchain.javaVersion} runtime profile).
                - Fixed applicationId: "com.vortexstudio.$pkgSuffix".
                - Include version/manifest manager, modpack & profile editor, Java runtime config screen, offline/Microsoft auth flow scaffolding, launch preflight checks, settings.gradle.kts, build.gradle.kts, app/build.gradle.kts, AndroidManifest.xml, and MainActivity.kt.
            """.trimIndent()
        }
    }
}
