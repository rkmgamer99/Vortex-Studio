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
        starterPrompt = "Build a 3D Open-World Survival game in Godot 4 featuring procedural heightmap terrain, resource gathering (wood/stone/berries), crafting bar, day-night lighting cycle, health/hunger/stamina HUD, and mobile virtual joystick + action buttons."
    ),
    ARENA_SHOOTER(
        label = "Arena Shooter",
        starterPrompt = "Build a fast-paced 3D Arena Shooter in Godot 4 with third-person/first-person toggle, wave-based offline AI enemy bots, recoil + hitscan particles, score/ammo HUD, and smooth touch look + fire controls."
    ),
    PLATFORMER_3D(
        label = "3D Platformer",
        starterPrompt = "Build a stylized 3D Platformer in Godot 4 with double jump, coyote time, moving platforms, collectible glowing cores, checkpoint respawn, and crisp mobile touch d-pad/jump controls."
    )
}

enum class GodotGraphicsTier(
    val label: String,
    val subtitle: String,
    val renderScale: Float
) {
    PERFORMANCE("Performance", "60 FPS Mobile", 0.85f),
    BALANCED("Balanced", "Sharp & Smooth", 1.0f),
    ULTRA_REALISM("Ultra Realism", "High Fidelity PBR", 1.15f)
}

enum class GodotRealismPreset(val label: String, val description: String) {
    PBR_MATERIALS("PBR Materials", "Normal, roughness & metallic maps"),
    DYNAMIC_SHADOWS("Dynamic Shadows", "PCF soft directional shadows"),
    SSR_WATER("Reflective Water", "Animated Fresnel shader waves"),
    VOLUMETRIC_FOG("Atmosphere Fog", "Distance depth & sky haze"),
    BLOOM_TONEMAP("ACES Glow", "Filmic tonemap & subtle bloom"),
    PARTICLE_FX("Particle FX", "Dust, sparks & drift trails")
}

@Immutable
data class MinecraftToolchainInfo(
    val javaVersion: String,
    val gradleVersion: String,
    val compatibilityNote: String
)

object MinecraftJavaMapper {
    val supportedVersions: List<String> = listOf(
        "1.21.4",
        "1.21.1",
        "1.20.6",
        "1.20.4",
        "1.20.1",
        "1.19.4",
        "1.18.2",
        "1.16.5"
    )

    fun resolveToolchain(mcVersion: String): MinecraftToolchainInfo {
        val clean = mcVersion.trim()
        val minor = clean.split(".").getOrNull(1)?.toIntOrNull() ?: 21
        val patch = clean.split(".").getOrNull(2)?.toIntOrNull() ?: 0
        return when {
            minor >= 21 || (minor == 20 && patch >= 5) -> MinecraftToolchainInfo(
                javaVersion = "21",
                gradleVersion = "8.9",
                compatibilityNote = "MC $clean requires Java 21 LTS"
            )
            minor in 18..20 -> MinecraftToolchainInfo(
                javaVersion = "17",
                gradleVersion = "8.8",
                compatibilityNote = "MC $clean requires Java 17 LTS"
            )
            else -> MinecraftToolchainInfo(
                javaVersion = "8",
                gradleVersion = "7.6",
                compatibilityNote = "Legacy MC $clean uses Java 8"
            )
        }
    }
}

@Immutable
data class WorkspaceBuildConfig(
    val pluginPlatform: PluginPlatform = PluginPlatform.PAPER,
    val modLoader: ModLoader = ModLoader.FABRIC,
    val minecraftVersion: String = "1.21.4",
    val scriptRuntime: ScriptRuntime = ScriptRuntime.PYTHON,
    val godotPreset: GodotGamePreset = GodotGamePreset.CAR_RACING,
    val godotGraphicsTier: GodotGraphicsTier = GodotGraphicsTier.BALANCED,
    val godotRealismPresets: Set<GodotRealismPreset> = setOf(
        GodotRealismPreset.PBR_MATERIALS,
        GodotRealismPreset.DYNAMIC_SHADOWS,
        GodotRealismPreset.BLOOM_TONEMAP
    )
)

enum class BuildStatus(val label: String) {
    QUEUED("Queued"),
    GENERATING("Generating"),
    PUSHING("Pushing"),
    BUILDING("Building"),
    SUCCESS("Success"),
    FAILED("Failed")
}

@Immutable
data class VortexProject(
    val id: String,
    val name: String,
    val repoName: String,
    val fullRepoName: String = "",
    val mode: BuildMode = BuildMode.ANDROID_APP,
    val prompt: String = "",
    val status: BuildStatus = BuildStatus.QUEUED,
    val modelUsed: String = VortexDefaults.availableModels.first(),
    val summary: String = "",
    val filesCount: Int = 0,
    val githubUrl: String = "",
    val releaseTag: String = "",
    val workspaceConfig: WorkspaceBuildConfig = WorkspaceBuildConfig(),
    val updatedAt: Long = System.currentTimeMillis()
)

enum class LogLevel(val tag: String) {
    OK("OK"),
    INFO("INFO"),
    API("API"),
    BUILD("BUILD"),
    WARN("WARN"),
    ERR("ERR")
}

enum class LogFilter(val label: String, val level: LogLevel?) {
    ALL("All", null),
    OK("OK", LogLevel.OK),
    INFO("Info", LogLevel.INFO),
    API("API", LogLevel.API),
    BUILD("Build", LogLevel.BUILD),
    WARN("Warn", LogLevel.WARN),
    ERR("Error", LogLevel.ERR)
}

@Immutable
data class LogEntry(
    val id: Long,
    val timestamp: String,
    val level: LogLevel,
    val message: String,
    val projectId: String? = null
)

enum class TimeoutMode(
    val label: String,
    val seconds: Long,
    val shortLabel: String
) {
    STANDARD("Standard (10m)", 600L, "10m"),
    EXTENDED("Extended (20m)", 1200L, "20m"),
    MAX("Launcher Max (30m)", 1800L, "30m");

    fun next(): TimeoutMode {
        val list = entries
        return list[(ordinal + 1) % list.size]
    }
}

@Immutable
data class CredentialTestResult(
    val ok: Boolean,
    val statusCode: Int,
    val message: String,
    val latencyMs: Long,
    val detail: String = ""
)

@Immutable
data class ApkDownloadState(
    val activeProjectId: String? = null,
    val repoName: String = "",
    val fileName: String = "",
    val isDownloading: Boolean = false,
    val isPaused: Boolean = false,
    val isResuming: Boolean = false,
    val bytesDownloaded: Long = 0L,
    val totalBytes: Long = -1L,
    val attempt: Int = 1,
    val maxAttempts: Int = 4,
    val statusMessage: String = "",
    val errorMessage: String? = null,
    val downloadedFilePath: String? = null,
    val releaseTag: String = ""
)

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

object VortexDefaults {
    const val STANDARD_TIMEOUT_SECONDS: Long = 600L
    const val LAUNCHER_TIMEOUT_SECONDS: Long = 1800L

    private val hexRegex = Regex("^#?[0-9A-Fa-f]{6}$")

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
        PresetTheme("Emerald Matrix", "#00F5A0", "#00D9F5"),
        PresetTheme("Solar Ember", "#FF6B00", "#FFD600"),
        PresetTheme("Neon Rose", "#FF2E93", "#7928CA"),
        PresetTheme("Void Purple", "#9D4EDD", "#3A0CA3")
    )

    val swatchPalette: List<String> = listOf(
        "#00D4FF",
        "#00F5A0",
        "#00D9F5",
        "#3B82F6",
        "#9D4EDD",
        "#7928CA",
        "#3A0CA3",
        "#FF2E93",
        "#FF6B00",
        "#FFD600"
    )

    fun sanitizeModel(candidate: String?): String {
        val trimmed = candidate?.trim().orEmpty()
        return if (trimmed in availableModels) trimmed else availableModels.first()
    }

    fun sanitizeModelOrder(order: List<String>): List<String> {
        val validUnique = order.map { it.trim() }.filter { it in availableModels }.distinct()
        val missing = availableModels.filterNot { it in validUnique }
        return validUnique + missing
    }

    fun buildFallbackOrder(startingModel: String, priorityOrder: List<String>): List<String> {
        val sanitizedStart = sanitizeModel(startingModel)
        val ordered = sanitizeModelOrder(priorityOrder)
        return listOf(sanitizedStart) + ordered.filterNot { it == sanitizedStart }
    }

    fun isValidHex(input: String): Boolean {
        return hexRegex.matches(input.trim())
    }

    fun normalizeHex(input: String): String {
        val clean = input.trim().removePrefix("#").uppercase()
        return if (clean.length == 6 && hexRegex.matches(clean)) "#$clean" else "#00D4FF"
    }
}
