package com.vortexstudio.ai.model

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import java.io.File
import java.util.UUID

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
            "1.21.10",
            "1.21.9",
            "1.21.8",
            "1.21.7",
            "1.21.6",
            "1.21.5",
            "1.21.4",
            "1.21.3",
            "1.21.2",
            "1.21.1",
            "1.21",
            "1.20.6",
            "1.20.5"
        )
    ),
    JAVA_25(
        version = "25",
        label = "Java 25",
        gradleVersion = "8.11.1",
        rangeLabel = "26.1 – 26.3",
        minecraftVersions = listOf(
            "26.3",
            "26.2",
            "26.1.2",
            "26.1"
        )
    );

    companion object {
        fun fromVersion(version: String?): JavaRuntime {
            return entries.firstOrNull { it.version == version || it.name.equals(version, ignoreCase = true) } ?: JAVA_21
        }
    }
}

enum class GodotGamePreset(val label: String, val description: String) {
    FPS_ARENA("FPS Arena", "First-person combat arena with offline AI bots, raycast weapon system, hit markers, dynamic crosshairs, and respawn logic"),
    THIRD_PERSON_ADVENTURE("3D Action RPG", "Third-person over-the-shoulder adventure with procedural terrain, lock-on camera, combat roll, and combo attacks"),
    RACING_DRIFT("3D Racer", "Arcade vehicle drift simulation with suspension physics, tire skid particles, boost trails, and checkpoint timers"),
    SURVIVAL_SANDBOX("Voxel Sandbox", "Voxel survival sandbox with chunk generation, block destruction/placement, day/night lighting, and inventory grid"),
    PLATFORMER_3D("3D Platformer", "Precision 3D platformer with double jump, wall slide, ledge climb, moving hazard platforms, and collectible coins"),
    ENDLESS_RUNNER("3D Cyber Runner", "High-speed endless cyber runner with lane switching, sliding, dynamic speed scaling, and obstacle spawning")
}

enum class GodotGraphicsTier(val label: String, val renderer: String) {
    MOBILE_OPTIMIZED("Mobile Fast", "gl_compatibility"),
    HIGH_FIDELITY("Mobile Ultra", "mobile")
}

enum class GodotRealismPreset(val label: String, val description: String) {
    STYLIZED_NEON("Cyberpunk Neon", "High-contrast neon emissive shaders, bloom, scanlines, and glow materials"),
    MINIMAL_LOWPOLY("Minimal Flat", "Clean faceted low-poly meshes, flat shading, soft ambient occlusion, and vibrant colors"),
    ENHANCED_REALISM("Physically Based", "PBR materials with roughness/metallic maps, directional shadow cascades, and environment skybox")
}

data class ToolchainConfig(
    val javaVersion: String,
    val bytecodeTarget: String,
    val gradleVersion: String
)

object MinecraftJavaMapper {
    fun findRuntimeForMinecraftVersion(mcVer: String): JavaRuntime {
        return JavaRuntime.entries.firstOrNull { it.minecraftVersions.contains(mcVer) } ?: JavaRuntime.JAVA_21
    }

    fun resolveToolchain(
        minecraftVersion: String,
        javaRuntime: JavaRuntime,
        universalMode: Boolean
    ): ToolchainConfig {
        if (universalMode) {
            return ToolchainConfig(
                javaVersion = "17",
                bytecodeTarget = "17",
                gradleVersion = "8.8"
            )
        }
        val effectiveRuntime = if (javaRuntime.minecraftVersions.contains(minecraftVersion)) {
            javaRuntime
        } else {
            findRuntimeForMinecraftVersion(minecraftVersion)
        }
        return ToolchainConfig(
            javaVersion = effectiveRuntime.version,
            bytecodeTarget = effectiveRuntime.version,
            gradleVersion = effectiveRuntime.gradleVersion
        )
    }

    val allMinecraftVersions: List<String> = JavaRuntime.entries.flatMap { it.minecraftVersions }
}

@Immutable
data class WorkspaceBuildConfig(
    val pluginPlatform: PluginPlatform = PluginPlatform.PAPER,
    val modLoader: ModLoader = ModLoader.FABRIC,
    val scriptRuntime: ScriptRuntime = ScriptRuntime.PYTHON,
    val minecraftVersion: String = "1.21.4",
    val selectedJavaRuntime: JavaRuntime = JavaRuntime.JAVA_21,
    val universalMode: Boolean = false,
    val godotGamePreset: GodotGamePreset = GodotGamePreset.FPS_ARENA,
    val godotGraphicsTier: GodotGraphicsTier = GodotGraphicsTier.MOBILE_OPTIMIZED,
    val godotRealismPreset: GodotRealismPreset = GodotRealismPreset.STYLIZED_NEON
)

enum class TimeoutMode(val label: String, val seconds: Long) {
    STANDARD("Standard (10m)", 600L),
    LAUNCHER("Extended (30m)", 1800L)
}

enum class LogLevel {
    INFO,
    SUCCESS,
    WARNING,
    ERROR
}

enum class LogFilter(val label: String) {
    ALL("All"),
    INFO("Info"),
    WARNING("Warn"),
    ERROR("Errors")
}

data class LogEntry(
    val id: Long,
    val timestamp: String,
    val level: LogLevel,
    val message: String,
    val details: String? = null,
    val projectId: String? = null
)

data class CredentialTestResult(
    val isSuccess: Boolean,
    val message: String,
    val latencyMs: Long = 0L
)

enum class BuildStatus {
    IDLE,
    GENERATING_CODE,
    COMMITTING_GITHUB,
    QUEUED_IN_ACTIONS,
    ACTIONS_RUNNING,
    ACTIONS_SUCCESS,
    ACTIONS_FAILED,
    AUTO_FIXING
}

data class VortexProject(
    val id: String = UUID.randomUUID().toString(),
    val repoName: String,
    val prompt: String,
    val mode: BuildMode,
    val workspaceConfig: WorkspaceBuildConfig = WorkspaceBuildConfig(),
    val createdAt: Long = System.currentTimeMillis(),
    val lastBuiltAt: Long = System.currentTimeMillis(),
    val status: BuildStatus = BuildStatus.IDLE,
    val latestWorkflowRunId: Long? = null,
    val latestWorkflowRunUrl: String? = null,
    val latestCommitSha: String? = null,
    val latestApkUrl: String? = null,
    val failureReason: String? = null,
    val autoFixAttempt: Int = 0
)

data class ApkDownloadState(
    val isDownloading: Boolean = false,
    val isCompleted: Boolean = false,
    val progressPercent: Float = 0f,
    val statusText: String = "",
    val downloadedApkFile: File? = null,
    val errorMessage: String? = null,
    val activeRepoName: String? = null
)

data class GradientThemeConfig(
    val name: String = "Vortex Cyan",
    val primaryHex: Long = 0xFF00E5FF,
    val secondaryHex: Long = 0xFF7C4DFF
) {
    val primaryColor: Color get() = Color(primaryHex)
    val secondaryColor: Color get() = Color(secondaryHex)
}

object VortexDefaults {
    const val STANDARD_TIMEOUT_SECONDS = 600L
    const val LAUNCHER_TIMEOUT_SECONDS = 1800L
    const val DEFAULT_MODEL = "anthropic/claude-3.5-sonnet"

    val availableModels = listOf(
        "anthropic/claude-3.5-sonnet",
        "google/gemini-2.5-pro",
        "google/gemini-2.5-flash",
        "openai/gpt-4o",
        "deepseek/deepseek-chat"
    )

    fun sanitizeModel(model: String?): String {
        if (model.isNullOrBlank()) return DEFAULT_MODEL
        return if (availableModels.contains(model)) model else DEFAULT_MODEL
    }

    fun sanitizeModelOrder(order: List<String>): List<String> {
        val valid = order.filter { availableModels.contains(it) }.distinct()
        val missing = availableModels.filter { !valid.contains(it) }
        return valid + missing
    }

    fun buildFallbackOrder(startingModel: String, priorityOrder: List<String>): List<String> {
        val cleanStart = sanitizeModel(startingModel)
        val validPriority = sanitizeModelOrder(priorityOrder)
        return listOf(cleanStart) + validPriority.filter { it != cleanStart }
    }

    fun resolveOpenRouterApiModelId(model: String): String {
        return model
    }
}
