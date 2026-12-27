package com.vortexstudio.ai.model

import androidx.compose.runtime.Immutable
import java.util.UUID

const val AI: String = "AI"
const val BUILD: String = "Build"
const val SYSTEM: String = "System"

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

enum class JavaRuntime(val versionNumber: String, val label: String) {
    JAVA_17("17", "Java 17 (LTS)"),
    JAVA_21("21", "Java 21 (LTS)"),
    JAVA_25("25", "Java 25 (EA/LTS)")
}

enum class GodotGraphicsTier(val label: String) {
    COMPATIBILITY("Compatibility (OpenGL / Mobile)"),
    MOBILE("Mobile (Vulkan)"),
    FORWARD_PLUS("Forward+ (Desktop / High-End)")
}

enum class GodotGamePreset(val label: String) {
    THREE_D_ACTION("3D Action / Exploration"),
    TWO_D_PLATFORMER("2D Platformer / Pixel"),
    TOP_DOWN_RPG("Top-Down RPG / Arena"),
    SURVIVAL_CRAFT("Voxel Survival Craft")
}

enum class GodotRealismPreset(val label: String) {
    STYLIZED_LOW_POLY("Stylized Low Poly"),
    CELL_SHADED("Cel-Shaded / Anime"),
    HIGH_REALISM("High Realism PBR"),
    RETRO_PIXEL("Retro Pixel 3D")
}

enum class BuildStatus {
    IDLE,
    BUILDING,
    PUSHING,
    WORKFLOW_WAITING,
    WORKFLOW_RUNNING,
    SUCCESS,
    FAILED
}

enum class LogLevel {
    INFO,
    WARNING,
    ERROR,
    SUCCESS
}

enum class LogFilter(val label: String) {
    ALL("All"),
    AI("AI"),
    BUILD("Build"),
    SYSTEM("System"),
    ERROR("Errors")
}

enum class TimeoutMode(val label: String, val seconds: Long) {
    STANDARD("Standard (10m)", 600L),
    EXTENDED("Extended (20m)", 1200L),
    MAXIMUM("Maximum (30m)", 1800L)
}

@Immutable
data class LogEntry(
    val id: Long = 0L,
    val timestamp: String = "",
    val message: String = "",
    val level: LogLevel = LogLevel.INFO,
    val projectId: String? = null,
    val tag: String = "System"
)

@Immutable
data class GradientThemeConfig(
    val primaryHex: String = "#00D2FF",
    val secondaryHex: String = "#7928CA",
    val name: String = "Cyber Vortex"
)

@Immutable
data class CredentialTestResult(
    val ok: Boolean,
    val message: String,
    val latencyMs: Long = 0L,
    val timestamp: Long = System.currentTimeMillis()
)

@Immutable
data class WorkspaceBuildConfig(
    val pluginPlatform: PluginPlatform = PluginPlatform.PAPER,
    val modLoader: ModLoader = ModLoader.FABRIC,
    val scriptRuntime: ScriptRuntime = ScriptRuntime.PYTHON,
    val selectedJavaRuntime: JavaRuntime = JavaRuntime.JAVA_21,
    val minecraftVersion: String = "1.21.1",
    val universalMode: Boolean = true,
    val godotGraphicsTier: GodotGraphicsTier = GodotGraphicsTier.COMPATIBILITY,
    val godotGamePreset: GodotGamePreset = GodotGamePreset.THREE_D_ACTION,
    val godotRealismPreset: GodotRealismPreset = GodotRealismPreset.STYLIZED_LOW_POLY
)

@Immutable
data class VortexProject(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "",
    val mode: BuildMode = BuildMode.ANDROID_APP,
    val prompt: String = "",
    val status: BuildStatus = BuildStatus.IDLE,
    val workspaceConfig: WorkspaceBuildConfig = WorkspaceBuildConfig(),
    val repoFullName: String = "",
    val releaseTag: String = "",
    val apkCachedPath: String? = null,
    val completedFilePath: String? = null,
    val htmlUrl: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val lastError: String? = null
)

@Immutable
data class ApkDownloadState(
    val isDownloading: Boolean = false,
    val projectId: String? = null,
    val fileName: String = "",
    val bytesDownloaded: Long = 0L,
    val totalBytes: Long = 0L,
    val attempt: Int = 1,
    val maxAttempts: Int = 4,
    val isResuming: Boolean = false,
    val completedFilePath: String? = null,
    val statusMessage: String = "",
    val error: String? = null
) {
    val progress: Float
        get() = if (totalBytes > 0L) (bytesDownloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
}

@Immutable
data class ModelSpec(
    val id: String,
    val name: String,
    val provider: String,
    val description: String = "",
    val contextWindow: String = "128k",
    val isDefault: Boolean = false
)

data class ToolchainSpec(
    val javaVersion: String,
    val bytecodeTarget: String,
    val gradleVersion: String
)

object MinecraftJavaMapper {
    fun resolveToolchain(
        minecraftVersion: String,
        javaRuntime: JavaRuntime,
        universalMode: Boolean
    ): ToolchainSpec {
        val jv = when (javaRuntime) {
            JavaRuntime.JAVA_17 -> "17"
            JavaRuntime.JAVA_21 -> "21"
            JavaRuntime.JAVA_25 -> "25"
        }
        val target = if (universalMode) "17" else jv
        val gv = if (jv == "25") "8.12" else "8.9"
        return ToolchainSpec(javaVersion = jv, bytecodeTarget = target, gradleVersion = gv)
    }
}

object VortexDefaults {
    const val DEFAULT_MODEL = "anthropic/claude-3.7-sonnet"
    const val STANDARD_TIMEOUT_SECONDS = 600L
    const val LAUNCHER_TIMEOUT_SECONDS = 1800L

    val availableModels: List<String> = listOf(
        "anthropic/claude-3.7-sonnet",
        "google/gemini-2.5-pro",
        "deepseek/deepseek-chat",
        "openai/gpt-4o",
        "qwen/qwen-2.5-coder-32b-instruct"
    )

    fun sanitizeModel(model: String?): String {
        val candidate = model?.trim().orEmpty()
        return if (candidate in availableModels) candidate else DEFAULT_MODEL
    }

    fun sanitizeModelOrder(order: List<String>): List<String> {
        val valid = order.filter { it in availableModels }.distinct()
        val missing = availableModels.filter { it !in valid }
        return valid + missing
    }

    fun resolveOpenRouterApiModelId(logicalModel: String): String {
        return logicalModel
    }

    fun getModelSpec(modelId: String): ModelSpec {
        return when {
            modelId.contains("sonnet", ignoreCase = true) -> ModelSpec(
                id = modelId,
                name = "Claude 3.7 Sonnet",
                provider = "Anthropic",
                description = "Hybrid reasoning & ultra-precise code synthesis",
                contextWindow = "200k",
                isDefault = true
            )
            modelId.contains("gemini", ignoreCase = true) -> ModelSpec(
                id = modelId,
                name = "Gemini 2.5 Pro",
                provider = "Google",
                description = "Massive context window & complex system architecture",
                contextWindow = "1M"
            )
            modelId.contains("deepseek", ignoreCase = true) -> ModelSpec(
                id = modelId,
                name = "DeepSeek V3",
                provider = "DeepSeek",
                description = "High efficiency, state-of-the-art open weights coding",
                contextWindow = "64k"
            )
            modelId.contains("gpt-4o", ignoreCase = true) -> ModelSpec(
                id = modelId,
                name = "GPT-4o",
                provider = "OpenAI",
                description = "Omni flagship model for fast creative generation",
                contextWindow = "128k"
            )
            modelId.contains("qwen", ignoreCase = true) -> ModelSpec(
                id = modelId,
                name = "Qwen 2.5 Coder 32B",
                provider = "Alibaba",
                description = "Specialized coding LLM with deep syntax awareness",
                contextWindow = "32k"
            )
            else -> ModelSpec(
                id = modelId,
                name = modelId.substringAfterLast("/"),
                provider = modelId.substringBefore("/", "AI"),
                description = "Cloud AI Model",
                contextWindow = "128k"
            )
        }
    }
}

fun getModelSpec(modelId: String): ModelSpec = VortexDefaults.getModelSpec(modelId)
