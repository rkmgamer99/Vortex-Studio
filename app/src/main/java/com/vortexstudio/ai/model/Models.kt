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

enum class GodotGamePreset(
    val label: String,
    val starterPrompt: String
) {
    CAR_RACING(
        label = "Car Racing",
        starterPrompt = "Build a complete 3D Car Racing game in Godot 4 with VehicleBody3D arcade-sim drift physics, procedural asphalt track with curbs and barriers, 3 offline AI racer bots following track waypoints, lap timer, speedometer HUD, and responsive mobile touch steering/throttle/brake buttons."
    ),
    OPEN_WORLD_SURVIVAL(
        label = "Open-World Survival",
        starterPrompt = "Build a 3D Open-World Survival game in Godot 4 featuring procedural heightmap terrain chunks, inventory management, resource gathering, health/hunger HUD bars, day/night lighting cycle, and on-screen dual virtual joysticks."
    ),
    SCI_FI_FPS(
        label = "Sci-Fi FPS",
        starterPrompt = "Build a high-octane 3D Sci-Fi FPS arena in Godot 4 with laser blaster projectile mechanics, particle sparks, procedural maze corridors, wave-based patrolling enemy drones, score counter, and mobile touch shoot/jump/crouch buttons."
    ),
    ENDLESS_RUNNER(
        label = "Endless Runner",
        starterPrompt = "Build an endless 3D Runner in Godot 4 with dynamic curving tile spawner, coin pick-ups with magnet power-ups, obstacle dodges, high score tracker, swipe gesture controls, and smooth cartoon shaders."
    ),
    VOXEL_SANDBOX(
        label = "Voxel Sandbox",
        starterPrompt = "Build an interactive 3D Voxel Sandbox in Godot 4 with custom procedural chunk generation, block placement and breaking rays, crosshair UI, day/night directional sky, and virtual movement sticks."
    )
}

enum class GodotGraphicsTier(val label: String, val rendererName: String, val description: String) {
    MOBILE_GL_COMPATIBLE("GL Compatible", "gl_compatibility", "Fastest 60 FPS on any Android device"),
    MOBILE_VULKAN("Mobile Vulkan", "mobile", "Balanced SDFGI, clustered lighting, and modern shadows"),
    FORWARD_PLUS_ULTRA("Forward+ High", "forward_plus", "High-end desktop/flagship shaders, SSR, and volumetric fog")
}

enum class GodotRealismPreset(val label: String, val description: String) {
    OFFLINE_AI_BOTS("Offline AI Bots", "NavigationAgent3D offline state-machine patrol and chase AI"),
    PROCEDURAL_TERRAIN("Procedural Terrain", "Dynamic FastNoiseLite heightmaps and surface biomes"),
    REALISTIC_LIGHTING("Physical Sky / Sun", "Atmospheric scattering, directional shadows, and SSAO"),
    PBR_MATERIALS("PBR Shaders", "Roughness, metallic, normal bump maps, and particle emitters"),
    ARCADE_PHYSICS("Custom Physics", "Tuned rigid body inertia, drifting curves, and raycast suspension")
}

enum class BuildStatus {
    IDLE,
    BUILDING,
    SUCCESS,
    FAILED
}

enum class LogLevel {
    INFO,
    BUILD,
    API,
    SUCCESS,
    WARN,
    ERROR
}

enum class LogFilter(val label: String, val level: LogLevel?) {
    ALL("All", null),
    INFO("Info", LogLevel.INFO),
    BUILD("Build", LogLevel.BUILD),
    API("AI/API", LogLevel.API),
    SUCCESS("Success", LogLevel.SUCCESS),
    WARNING("Warning", LogLevel.WARN),
    ERROR("Error", LogLevel.ERROR)
}

enum class TimeoutMode(val label: String, val multiplier: Float) {
    STANDARD("Standard (1.0x)", 1.0f),
    EXTENDED("Extended (1.5x)", 1.5f),
    RELAXED("Relaxed (2.0x)", 2.0f)
}

@Immutable
data class GradientThemeConfig(
    val primaryHex: String = "#00D4FF",
    val secondaryHex: String = "#9D4EDD"
)

@Immutable
data class PresetTheme(
    val name: String,
    val primaryHex: String,
    val secondaryHex: String
)

@Immutable
data class WorkspaceBuildConfig(
    val pluginPlatform: PluginPlatform = PluginPlatform.PAPER,
    val modLoader: ModLoader = ModLoader.FABRIC,
    val minecraftVersion: String = "1.21.4",
    val scriptRuntime: ScriptRuntime = ScriptRuntime.PYTHON,
    val godotPreset: GodotGamePreset = GodotGamePreset.CAR_RACING,
    val godotGraphicsTier: GodotGraphicsTier = GodotGraphicsTier.MOBILE_GL_COMPATIBLE,
    val godotRealismPresets: Set<GodotRealismPreset> = setOf(
        GodotRealismPreset.OFFLINE_AI_BOTS,
        GodotRealismPreset.PROCEDURAL_TERRAIN
    )
)

@Immutable
data class VortexProject(
    val id: String,
    val repoName: String,
    val prompt: String,
    val mode: BuildMode,
    val status: BuildStatus,
    val createdAt: Long,
    val filesCount: Int = 0,
    val githubUrl: String = "",
    val runId: Long? = null,
    val releaseTag: String? = null,
    val apkDownloadedPath: String? = null,
    val workspaceConfig: WorkspaceBuildConfig = WorkspaceBuildConfig()
)

@Immutable
data class LogEntry(
    val id: Long,
    val timestamp: String,
    val level: LogLevel,
    val message: String,
    val projectId: String? = null
)

@Immutable
data class CredentialTestResult(
    val ok: Boolean,
    val message: String,
    val latencyMs: Long = 0L,
    val details: String = ""
)

@Immutable
data class ApkDownloadState(
    val isDownloading: Boolean = false,
    val currentRepo: String? = null,
    val bytesDownloaded: Long = 0L,
    val totalBytes: Long = -1L,
    val progressRatio: Float = 0f,
    val message: String = "",
    val isError: Boolean = false,
    val errorDetails: String? = null
)

object MinecraftJavaMapper {
    data class ToolchainInfo(
        val javaVersion: Int,
        val gradleVersion: String,
        val compatibilityNote: String
    )

    val supportedVersions = listOf(
        "1.21.4", "1.21.1", "1.21",
        "1.20.6", "1.20.4", "1.20.1",
        "1.19.4", "1.19.2",
        "1.18.2",
        "1.16.5",
        "1.12.2",
        "1.8.8"
    )

    fun resolveToolchain(version: String): ToolchainInfo {
        val v = version.trim()
        return when {
            v.startsWith("1.21") || v.startsWith("1.20.6") || v.startsWith("1.20.5") ->
                ToolchainInfo(21, "8.9", "Requires Java 21 LTS toolchain")
            v.startsWith("1.20") || v.startsWith("1.19") || v.startsWith("1.18") ->
                ToolchainInfo(17, "8.5", "Requires Java 17 LTS toolchain")
            v.startsWith("1.17") ->
                ToolchainInfo(16, "7.3", "Requires Java 16 toolchain")
            else ->
                ToolchainInfo(8, "6.9", "Legacy Minecraft Java 8 toolchain")
        }
    }
}

object VortexDefaults {
    val availableModels: List<String> = listOf(
        "gemini-4-neon",
        "gemini-4-hydrogen",
        "gemini-3.8-flash",
        "gemini-3.5-pro",
        "gemini-3.5-flash-lite",
        "gemini-4-helium",
        "gemini-3.1-pro-preview",
        "gemini-2.5-pro",
        "gemini-2.5-flash"
    )

    val presetThemes: List<PresetTheme> = listOf(
        PresetTheme("Cyber Cyan", "#00D4FF", "#9D4EDD"),
        PresetTheme("Emerald Matrix", "#10B981", "#06B6D4"),
        PresetTheme("Solar Ember", "#F59E0B", "#EF4444"),
        PresetTheme("Neon Rose", "#EC4899", "#8B5CF6"),
        PresetTheme("Void Purple", "#8B5CF6", "#3B82F6")
    )

    const val STANDARD_TIMEOUT_SECONDS = 600L
    const val LAUNCHER_TIMEOUT_SECONDS = 1800L

    fun isValidHex(hex: String?): Boolean {
        if (hex.isNullOrBlank()) return false
        val cleaned = hex.trim().removePrefix("#")
        return (cleaned.length == 6 || cleaned.length == 8) && cleaned.all { it.isDigit() || it in 'a'..'f' || it in 'A'..'F' }
    }

    fun normalizeHex(hex: String): String {
        val clean = hex.trim().removePrefix("#").uppercase()
        return "#$clean"
    }

    fun sanitizeModel(model: String?): String {
        if (model.isNullOrBlank()) return availableModels.first()
        val trimmed = model.trim()
        return if (trimmed in availableModels) trimmed else availableModels.first()
    }

    fun sanitizeModelOrder(order: List<String>): List<String> {
        val result = mutableListOf<String>()
        order.forEach { m ->
            val s = m.trim()
            if (s in availableModels && !result.contains(s)) {
                result.add(s)
            }
        }
        availableModels.forEach { m ->
            if (!result.contains(m)) {
                result.add(m)
            }
        }
        return result
    }

    fun buildFallbackOrder(startingModel: String, priorityList: List<String>): List<String> {
        val sanitizedStart = sanitizeModel(startingModel)
        val list = sanitizeModelOrder(priorityList)
        val ordered = mutableListOf(sanitizedStart)
        list.forEach { m ->
            if (m != sanitizedStart) ordered.add(m)
        }
        return ordered
    }
}
