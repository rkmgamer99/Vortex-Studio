package com.vortexstudio.ai.model

import androidx.compose.runtime.Immutable

enum class VortexTab(val label: String) {
    BUILD("Build"),
    PROJECTS("Projects"),
    LIVE("Live"),
    SETTINGS("Settings")
}

enum class WorkspaceGroup(
    val label: String,
    val subtitle: String
) {
    MINECRAFT_PLUGIN("MC Plugin", "Paper / Spigot / Purpur"),
    MINECRAFT_MOD("MC Mod", "Fabric / Forge / NeoForge"),
    APP_GAME("App / 3D Game", "Android App or Godot 4"),
    SCRIPT_AUTOMATION("Script / Auto", "Python / Shell / JS"),
    MY_EDITION("My Edition", "Custom MC Java Launcher")
}

enum class BuildMode(
    val label: String,
    val shortLabel: String,
    val placeholderHint: String,
    val targetTag: String,
    val timeoutSeconds: Long,
    val requiresPersistentKeystore: Boolean = false,
    val workspaceGroup: WorkspaceGroup
) {
    PLUGIN(
        label = "Minecraft Plugin",
        shortLabel = "MC Plugin",
        placeholderHint = "Describe commands, permissions, events, GUIs, and Paper/Spigot/Purpur mechanics...",
        targetTag = "Paper / Spigot / Purpur",
        timeoutSeconds = 600L,
        workspaceGroup = WorkspaceGroup.MINECRAFT_PLUGIN
    ),
    MOD(
        label = "Minecraft Mod",
        shortLabel = "MC Mod",
        placeholderHint = "Describe blocks, items, entities, mixins, modloader hooks, and gameplay...",
        targetTag = "Fabric / Forge / NeoForge",
        timeoutSeconds = 600L,
        workspaceGroup = WorkspaceGroup.MINECRAFT_MOD
    ),
    ANDROID_APP(
        label = "Android App",
        shortLabel = "Android App",
        placeholderHint = "Describe screens, Jetpack Compose UI, permissions, storage, and APK features...",
        targetTag = "Android APK",
        timeoutSeconds = 600L,
        requiresPersistentKeystore = true,
        workspaceGroup = WorkspaceGroup.APP_GAME
    ),
    GODOT_GAME(
        label = "Godot 4 3D Game",
        shortLabel = "Godot 4",
        placeholderHint = "Describe 3D/2D gameplay, procedural meshes, mobile touch controls, offline AI bots, and visuals...",
        targetTag = "Godot 4 APK",
        timeoutSeconds = 600L,
        requiresPersistentKeystore = true,
        workspaceGroup = WorkspaceGroup.APP_GAME
    ),
    SCRIPT(
        label = "Script / Automation",
        shortLabel = "Script",
        placeholderHint = "Describe automation workflow, CLI arguments, inputs/outputs, and runtime behavior...",
        targetTag = "Python / Shell / JS",
        timeoutSeconds = 600L,
        workspaceGroup = WorkspaceGroup.SCRIPT_AUTOMATION
    ),
    MY_EDITION(
        label = "My Edition",
        shortLabel = "My Edition",
        placeholderHint = "Describe your custom Minecraft Java launcher UI, modpack/profile hooks, and runtime features...",
        targetTag = "Launcher APK",
        timeoutSeconds = 1800L,
        requiresPersistentKeystore = true,
        workspaceGroup = WorkspaceGroup.MY_EDITION
    );

    val timeoutLabel: String
        get() = if (timeoutSeconds >= 1800L) "30 min (1800s)" else "10 min (600s)"

    val timeoutShortLabel: String
        get() = if (timeoutSeconds >= 1800L) "30m" else "10m"

    companion object {
        fun fromPersistedName(name: String?): BuildMode {
            if (name == "APP_GAME") return ANDROID_APP
            return entries.firstOrNull { it.name == name } ?: ANDROID_APP
        }
    }
}

enum class PluginPlatform(val label: String, val apiSlug: String) {
    PAPER("Paper", "io.papermc.paper:paper-api"),
    SPIGOT("Spigot", "org.spigotmc:spigot-api"),
    PURPUR("Purpur", "org.purpurmc.purpur:purpur-api")
}

enum class ModLoader(val label: String) {
    FABRIC("Fabric"),
    FORGE("Forge"),
    NEOFORGE("NeoForge")
}

enum class ScriptRuntime(val label: String, val fileExt: String) {
    PYTHON("Python", "py"),
    SHELL("Shell", "sh"),
    JAVASCRIPT("JavaScript", "js")
}

enum class JavaRuntime(
    val version: String,
    val label: String,
    val gradleVersion: String,
    val rangeLabel: String,
    val minecraftVersions: List<String>
) {
    JAVA_17(
        version = "17",
        label = "Java 17",
        gradleVersion = "8.8",
        rangeLabel = "1.16.5 – 1.20.4",
        minecraftVersions = listOf(
            "1.20.4",
            "1.20.1",
            "1.19.4",
            "1.18.2",
            "1.17.1",
            "1.16.5"
        )
    ),
    JAVA_21(
        version = "21",
        label = "Java 21",
        gradleVersion = "8.10.2",
        rangeLabel = "1.20.5 – 1.21.11",
        minecraftVersions = listOf(
            "1.21.11",
            "1.21.8",
            "1.21.4",
            "1.21.1",
            "1.20.6",
            "1.20.5"
        )
    ),
    JAVA_25(
        version = "25",
        label = "Java 25",
        gradleVersion = "8.14",
        rangeLabel = "26.x / Snapshots",
        minecraftVersions = listOf(
            "26.1",
            "26.0"
        )
    )
}

@Immutable
data class ToolchainSpec(
    val minecraftVersion: String,
    val javaRuntime: JavaRuntime,
    val javaVersion: String,
    val bytecodeTarget: String,
    val gradleVersion: String,
    val universalMode: Boolean
)

object MinecraftJavaMapper {
    val allMinecraftVersions: List<String> = JavaRuntime.entries.flatMap { it.minecraftVersions }

    fun javaRuntimeForVersion(mcVersion: String): JavaRuntime {
        val clean = mcVersion.trim()
        return when {
            clean.startsWith("26.") -> JavaRuntime.JAVA_25
            clean.startsWith("1.21") || clean == "1.20.6" || clean == "1.20.5" -> JavaRuntime.JAVA_21
            else -> JavaRuntime.JAVA_17
        }
    }

    fun resolveToolchain(
        minecraftVersion: String,
        javaRuntime: JavaRuntime? = null,
        universalMode: Boolean = false
    ): ToolchainSpec {
        val resolvedRuntime = javaRuntime ?: javaRuntimeForVersion(minecraftVersion)
        val bytecodeTarget = if (universalMode) "17" else resolvedRuntime.version
        val gradleVer = if (universalMode) "8.10.2" else resolvedRuntime.gradleVersion
        return ToolchainSpec(
            minecraftVersion = minecraftVersion.ifBlank { "1.21.4" },
            javaRuntime = resolvedRuntime,
            javaVersion = resolvedRuntime.version,
            bytecodeTarget = bytecodeTarget,
            gradleVersion = gradleVer,
            universalMode = universalMode
        )
    }
}

enum class GodotGamePreset(val label: String, val subtitle: String) {
    ACTION_3D("3D Action Arena", "Procedural arena + touch combat"),
    RACING_3D("3D Drift Racer", "Tracks + boost physics + AI cars"),
    SURVIVAL_3D("3D Survival Island", "Day/night + crafting + terrain"),
    PLATFORMER_3D("3D Obby Platformer", "Checkpoints + mobile controls"),
    CUSTOM("Custom 3D / 2D", "Prompt-driven game design")
}

enum class GodotGraphicsTier(val label: String, val subtitle: String) {
    PERFORMANCE("Performance", "High FPS on budget phones"),
    BALANCED("Balanced", "Shadows + crisp lighting"),
    ULTRA("Ultra", "PBR textures + volumetric feel")
}

enum class GodotRealismPreset(val label: String) {
    STYLIZED("Stylized"),
    SEMI_REALISTIC("Semi-Realistic"),
    PHOTOREAL("Photorealistic"),
    VOXEL("Voxel / Blocky")
}

enum class TimeoutMode(
    val label: String,
    val shortLabel: String,
    val standardSeconds: Long,
    val launcherSeconds: Long
) {
    FAST("Fast", "3m", 180L, 600L),
    STANDARD("Standard", "10m", 600L, 1800L),
    EXTENDED("Extended", "20m", 1200L, 1800L)
}

enum class BuildStatus(val label: String) {
    IDLE("Idle"),
    QUEUED("Queued"),
    GENERATING("Generating"),
    PUSHING("Pushing"),
    BUILDING("Building"),
    FIXING("Auto-Fixing"),
    SUCCESS("Ready"),
    FAILED("Failed");

    val isActive: Boolean
        get() = this == QUEUED || this == GENERATING || this == PUSHING || this == BUILDING || this == FIXING
}

enum class LogLevel(val tag: String) {
    INFO("INFO"),
    AI("AI"),
    GIT("GIT"),
    BUILD("BUILD"),
    SUCCESS("OK"),
    WARN("WARN"),
    ERROR("ERR")
}

enum class LogFilter(val label: String) {
    ALL("All"),
    AI("AI"),
    BUILD("Build"),
    INFO("Info"),
    WARN("Warn"),
    ERROR("Error")
}

@Immutable
data class LogEntry(
    val id: Long,
    val timestamp: String,
    val level: LogLevel,
    val message: String,
    val tag: String = level.tag,
    val projectId: String? = null
)

@Immutable
data class CredentialTestResult(
    val ok: Boolean,
    val statusCode: Int,
    val message: String,
    val latencyMs: Long,
    val timestamp: String = ""
)

@Immutable
data class WorkspaceBuildConfig(
    val pluginPlatform: PluginPlatform = PluginPlatform.PAPER,
    val modLoader: ModLoader = ModLoader.FABRIC,
    val scriptRuntime: ScriptRuntime = ScriptRuntime.PYTHON,
    val minecraftVersion: String = "1.21.4",
    val selectedJavaRuntime: JavaRuntime = JavaRuntime.JAVA_21,
    val universalMode: Boolean = false,
    val godotGamePreset: GodotGamePreset = GodotGamePreset.ACTION_3D,
    val godotGraphicsTier: GodotGraphicsTier = GodotGraphicsTier.BALANCED,
    val godotRealismPreset: GodotRealismPreset = GodotRealismPreset.STYLIZED
)

@Immutable
data class GradientThemeConfig(
    val presetId: String = "cyber_vortex",
    val label: String = "Cyber Vortex",
    val primaryHex: Long = 0xFF00E5FFL,
    val secondaryHex: Long = 0xFF7C4DFFL
) {
    companion object {
        val presets: List<GradientThemeConfig> = listOf(
            GradientThemeConfig("cyber_vortex", "Cyber Vortex", 0xFF00E5FFL, 0xFF7C4DFFL),
            GradientThemeConfig("aurora_emerald", "Aurora", 0xFF00E676L, 0xFF00B0FFL),
            GradientThemeConfig("solar_flare", "Solar Flare", 0xFFFF9100L, 0xFFFF3D71L),
            GradientThemeConfig("neon_orchid", "Neon Orchid", 0xFFEA80FCL, 0xFF536DFEL)
        )
    }
}

@Immutable
data class VortexProject(
    val id: String,
    val name: String,
    val repoName: String,
    val repoFullName: String = "",
    val mode: BuildMode,
    val prompt: String,
    val status: BuildStatus = BuildStatus.IDLE,
    val modelUsed: String = VortexDefaults.DEFAULT_MODEL,
    val lastCommitUrl: String = "",
    val lastWorkflowUrl: String = "",
    val lastWorkflowRunId: Long = 0L,
    val summary: String = "",
    val errorMessage: String = "",
    val filesCount: Int = 0,
    val updatedAt: String = "",
    val workspaceConfig: WorkspaceBuildConfig = WorkspaceBuildConfig(),
    val apkCachedPath: String = "",
    val releaseTag: String = ""
)

@Immutable
data class ApkDownloadState(
    val isDownloading: Boolean = false,
    val projectId: String? = null,
    val fileName: String = "",
    val bytesDownloaded: Long = 0L,
    val totalBytes: Long = -1L,
    val attempt: Int = 0,
    val maxAttempts: Int = 4,
    val isResuming: Boolean = false,
    val statusMessage: String = "",
    val errorMessage: String? = null,
    val completedFilePath: String? = null
) {
    val progressFraction: Float
        get() = if (totalBytes > 0L) (bytesDownloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
}

@Immutable
data class OpenRouterModelSpec(
    val id: String,
    val apiModelId: String,
    val displayName: String,
    val role: String,
    val tierTag: String,
    val isDefault: Boolean = false
)

object VortexDefaults {
    const val OPENROUTER_API_URL = "https://openrouter.ai/api/v1/chat/completions"
    const val OPENROUTER_HTTP_REFERER = "https://vortex.studio"
    const val OPENROUTER_X_TITLE = "Vortex Studio"

    const val DEFAULT_MODEL = "intellect-4"
    const val ROUTER_MODEL_KEY = "free-models-router"
    const val ROUTER_MODEL_API_ID = "openrouter/free"

    const val STANDARD_TIMEOUT_SECONDS = 600L
    const val LAUNCHER_TIMEOUT_SECONDS = 1800L

    val fallbackHttpCodes: Set<Int> = setOf(429, 503, 404, 408, 502, 504)

    val excludedModelTokens: List<String> = listOf(
        "voice", "audio", "embed", "tts", "stt", "whisper", "1.7b"
    )

    val openRouterModels: List<OpenRouterModelSpec> = listOf(
        OpenRouterModelSpec(
            id = "intellect-4",
            apiModelId = "intellect-4",
            displayName = "intellect-4",
            role = "Top Coding & Heavy Logic",
            tierTag = "DEFAULT",
            isDefault = true
        ),
        OpenRouterModelSpec(
            id = "nemotron-3-ultra",
            apiModelId = "nemotron-3-ultra",
            displayName = "nemotron-3-ultra",
            role = "Multi-file Projects & Architecture",
            tierTag = "ARCH"
        ),
        OpenRouterModelSpec(
            id = "gemma-4-31b",
            apiModelId = "gemma-4-31b",
            displayName = "gemma-4-31b",
            role = "Clean Kotlin/Java Syntax",
            tierTag = "SYNTAX"
        ),
        OpenRouterModelSpec(
            id = "glm-5.3",
            apiModelId = "glm-5.3",
            displayName = "glm-5.3",
            role = "Strong Coding Backup",
            tierTag = "BACKUP"
        ),
        OpenRouterModelSpec(
            id = "glm-latest",
            apiModelId = "glm-latest",
            displayName = "glm-latest",
            role = "Latest GLM Backup",
            tierTag = "BACKUP"
        ),
        OpenRouterModelSpec(
            id = "gemma-4-26b-a4b",
            apiModelId = "gemma-4-26b-a4b",
            displayName = "gemma-4-26b-a4b",
            role = "Fast & Lightweight Coding",
            tierTag = "FAST"
        ),
        OpenRouterModelSpec(
            id = "nemotron-3.5-super-vl",
            apiModelId = "nemotron-3.5-super-vl",
            displayName = "nemotron-3.5-super-vl",
            role = "Strong General Backup",
            tierTag = "GENERAL"
        ),
        OpenRouterModelSpec(
            id = "flint-latest",
            apiModelId = "flint-latest",
            displayName = "flint-latest",
            role = "General Backup",
            tierTag = "BACKUP"
        ),
        OpenRouterModelSpec(
            id = "flint-1.1",
            apiModelId = "flint-1.1",
            displayName = "flint-1.1",
            role = "Stable Backup",
            tierTag = "STABLE"
        ),
        OpenRouterModelSpec(
            id = "decider-latest",
            apiModelId = "decider-latest",
            displayName = "decider-latest",
            role = "Fast Decision / Backup",
            tierTag = "FAST"
        ),
        OpenRouterModelSpec(
            id = "decider-v1.3",
            apiModelId = "decider-v1.3",
            displayName = "decider-v1.3",
            role = "Backup",
            tierTag = "BACKUP"
        ),
        OpenRouterModelSpec(
            id = "decider-flash-v1.3",
            apiModelId = "decider-flash-v1.3",
            displayName = "decider-flash-v1.3",
            role = "Super Fast Backup",
            tierTag = "TURBO"
        ),
        OpenRouterModelSpec(
            id = "nemotron-3.5-lightning",
            apiModelId = "nemotron-3.5-lightning",
            displayName = "nemotron-3.5-lightning",
            role = "Ultra-Fast Quick Fixes",
            tierTag = "LIGHT"
        ),
        OpenRouterModelSpec(
            id = "toolcall",
            apiModelId = "toolcall",
            displayName = "toolcall",
            role = "Structured / Tool Backup",
            tierTag = "TOOL"
        ),
        OpenRouterModelSpec(
            id = "s2.1-pro-free",
            apiModelId = "s2.1-pro-free",
            displayName = "s2.1-pro-free",
            role = "Additional Backup",
            tierTag = "BACKUP"
        ),
        OpenRouterModelSpec(
            id = "s3-pro",
            apiModelId = "s3-pro",
            displayName = "s3-pro",
            role = "Additional Backup",
            tierTag = "BACKUP"
        ),
        OpenRouterModelSpec(
            id = "nemotron-3-nano-omni",
            apiModelId = "nemotron-3-nano-omni",
            displayName = "nemotron-3-nano-omni",
            role = "Lightweight Fast Backup",
            tierTag = "NANO"
        ),
        OpenRouterModelSpec(
            id = "lingdt-decision-fast-1.0",
            apiModelId = "lingdt-decision-fast-1.0",
            displayName = "lingdt-decision-fast-1.0",
            role = "Lightweight Backup",
            tierTag = "LIGHT"
        ),
        OpenRouterModelSpec(
            id = "free-models-router",
            apiModelId = ROUTER_MODEL_API_ID,
            displayName = "free-models-router",
            role = "FINAL Auto-Router Safety Backup",
            tierTag = "ROUTER"
        )
    )

    val availableModels: List<String> = openRouterModels.map { it.id }

    private val specById: Map<String, OpenRouterModelSpec> = openRouterModels.associateBy { it.id }
    private val specByApiId: Map<String, OpenRouterModelSpec> = openRouterModels.associateBy { it.apiModelId }

    fun isExcludedModel(model: String?): Boolean {
        val normalized = model?.trim()?.lowercase().orEmpty()
        if (normalized.isEmpty()) return true
        return excludedModelTokens.any { token -> normalized.contains(token) }
    }

    fun getModelSpec(model: String?): OpenRouterModelSpec {
        val clean = model?.trim().orEmpty()
        return specById[clean]
            ?: specByApiId[clean]
            ?: specById[DEFAULT_MODEL]!!
    }

    fun resolveOpenRouterApiModelId(model: String?): String {
        val spec = getModelSpec(model)
        return if (spec.id == ROUTER_MODEL_KEY) ROUTER_MODEL_API_ID else spec.apiModelId
    }

    fun sanitizeModel(model: String?): String {
        val clean = model?.trim().orEmpty()
        if (clean.isEmpty() || isExcludedModel(clean)) return DEFAULT_MODEL
        if (clean == ROUTER_MODEL_API_ID) return ROUTER_MODEL_KEY
        return if (specById.containsKey(clean)) clean else DEFAULT_MODEL
    }

    fun sanitizeModelOrder(order: List<String>?): List<String> {
        if (order.isNullOrEmpty()) return availableModels
        val result = LinkedHashSet<String>(availableModels.size)
        for (raw in order) {
            val clean = raw.trim()
            if (clean.isEmpty() || isExcludedModel(clean)) continue
            val mapped = if (clean == ROUTER_MODEL_API_ID) ROUTER_MODEL_KEY else clean
            if (specById.containsKey(mapped)) {
                result.add(mapped)
            }
        }
        for (defaultModel in availableModels) {
            result.add(defaultModel)
        }
        return result.toList()
    }

    fun buildFallbackOrder(
        startingModel: String,
        priorityOrder: List<String> = availableModels
    ): List<String> {
        val sanitizedOrder = sanitizeModelOrder(priorityOrder)
        val start = sanitizeModel(startingModel)
        val queue = LinkedHashSet<String>(sanitizedOrder.size)
        queue.add(start)
        for (candidate in sanitizedOrder) {
            if (!isExcludedModel(candidate)) {
                queue.add(candidate)
            }
        }
        return queue.toList()
    }
}
