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
        starterPrompt = "Build a 3D Open-World Survival game in Godot 4 featuring procedural heightmap terrain, dynamic daylight sun cycle with ambient lighting, resource harvesting (wood/stone), craftable campfire and shelter, inventory HUD, hunger/health meters, and offline wildlife AI with wandering and flee states."
    ),
    TOP_DOWN_SHOOTER(
        label = "Top-Down Shooter",
        starterPrompt = "Build an intense 3D Top-Down Cyberpunk Arena Shooter in Godot 4 with dual virtual touch joysticks (move & aim), procedural horde wave spawner, 4 weapon tiers (plasma rifle, shotgun, laser beam, grenade launcher), destructible cover, bullet impact particles, and particle glow."
    ),
    FPS_HORROR(
        label = "FPS Horror",
        starterPrompt = "Build an atmospheric 3D First-Person Horror Exploration game in Godot 4 set inside an abandoned underground research facility with flickering volumetric lights, battery-powered flashlight mechanics, procedural creaking and footsteps SFX, stealth hiding lockers, and an offline stalker monster AI that hunts sound."
    ),
    PLATFORMER_3D(
        label = "3D Platformer",
        starterPrompt = "Build a vibrant 3D Precision Platformer in Godot 4 with fluid CharacterBody3D controls: double-jump, wall-slide, ledge climb, air-dash, collectible vortex crystals, moving floating platforms, bouncy jump pads, checkpoint beacons, and an animated speedrun stopwatch HUD."
    )
}

enum class GodotGraphicsTier(
    val label: String,
    val renderer: String,
    val description: String
) {
    PERFORMANCE("Performance", "gl_compatibility", "Smooth 60fps on low-end Android (OpenGL ES 3.0 / Compatibility)"),
    BALANCED("Balanced", "mobile", "Modern mobile lighting & post-processing (Vulkan Mobile)"),
    ULTRA_REALISTIC("Ultra Realistic", "forward_plus", "Godot 4 Forward+ with dynamic shadows, SDFGI, and glow on high-end devices")
}

enum class GodotRealismPreset(
    val label: String,
    val featureKey: String
) {
    PHYSICAL_SKY("Physical Sky / Sun Cycle", "sky"),
    OFFLINE_AI_BOTS("Offline AI Bots (NavigationServer3D)", "ai"),
    SCREEN_SPACE_REFLECTIONS("Screen-Space Reflections (SSR)", "ssr"),
    GLOW_BLOOM("Glow & ACES Tonemap", "glow"),
    DYNAMIC_SHADOWS("Cascaded Soft Shadows", "shadows"),
    TOUCH_JOYSTICKS("Dual Touch Joysticks", "controls")
}

enum class TimeoutMode(
    val label: String,
    val seconds: Long
) {
    STANDARD("Standard (600s / 10m)", 600L),
    EXTENDED_LAUNCHER("Extended Launcher (1800s / 30m)", 1800L)
}

data class MinecraftToolchain(
    val javaVersion: String,
    val gradleVersion: String,
    val compatibilityNote: String
)

object MinecraftJavaMapper {
    fun resolveToolchain(mcVersion: String): MinecraftToolchain {
        val minor = mcVersion.split(".").getOrNull(1)?.toIntOrNull() ?: 21
        return when {
            minor >= 20 -> MinecraftToolchain("21", "8.9", "Java 21 required for MC 1.20.5+")
            minor >= 18 -> MinecraftToolchain("17", "8.5", "Java 17 standard for MC 1.18 - 1.20.4")
            minor == 17 -> MinecraftToolchain("16", "7.3", "Java 16 standard for MC 1.17")
            else -> MinecraftToolchain("8", "6.9", "Java 8 legacy for MC 1.8 - 1.16.5")
        }
    }

    val supportedMinecraftVersions = listOf(
        "1.21.4", "1.21.1", "1.20.4", "1.20.1", "1.19.4", "1.18.2", "1.16.5", "1.12.2", "1.8.8"
    )
}

@Immutable
data class WorkspaceBuildConfig(
    val pluginPlatform: PluginPlatform = PluginPlatform.PAPER,
    val modLoader: ModLoader = ModLoader.FABRIC,
    val minecraftVersion: String = "1.21.1",
    val scriptRuntime: ScriptRuntime = ScriptRuntime.PYTHON,
    val godotPreset: GodotGamePreset = GodotGamePreset.CAR_RACING,
    val godotGraphicsTier: GodotGraphicsTier = GodotGraphicsTier.BALANCED,
    val godotRealismFeatures: Set<GodotRealismPreset> = setOf(
        GodotRealismPreset.PHYSICAL_SKY,
        GodotRealismPreset.OFFLINE_AI_BOTS,
        GodotRealismPreset.GLOW_BLOOM,
        GodotRealismPreset.TOUCH_JOYSTICKS
    )
)

enum class BuildStatus {
    IDLE,
    GENERATING,
    PUSHING_GITHUB,
    TRIGGERING_WORKFLOW,
    BUILDING_REMOTE,
    COMPLETED,
    FAILED
}

data class VortexProject(
    val id: String,
    val name: String,
    val mode: BuildMode,
    val targetTag: String,
    val prompt: String,
    val lastUpdated: Long,
    val status: BuildStatus = BuildStatus.IDLE,
    val statusDetail: String = "Ready",
    val repoUrl: String? = null,
    val releaseTag: String? = null,
    val apkDownloadUrl: String? = null,
    val apkFileName: String? = null,
    val apkFileSizeBytes: Long = 0L,
    val localApkPath: String? = null,
    val lastError: String? = null,
    val runId: Long? = null,
    val workspaceConfig: WorkspaceBuildConfig = WorkspaceBuildConfig()
)

enum class LogLevel {
    OK, INFO, API, WARN, ERR, BUILD
}

enum class LogFilter(val label: String, val level: LogLevel?) {
    ALL("All Logs", null),
    OK("Success", LogLevel.OK),
    INFO("Info", LogLevel.INFO),
    API("AI Engine", LogLevel.API),
    WARN("Warnings", LogLevel.WARN),
    ERR("Errors", LogLevel.ERR),
    BUILD("Build CI", LogLevel.BUILD)
}

data class LogEntry(
    val id: Long,
    val timestamp: String,
    val level: LogLevel,
    val message: String,
    val projectId: String? = null,
    val modelUsed: String? = null,
    val timeoutSeconds: Long? = null
)

@Immutable
data class GradientThemeConfig(
    val primaryHex: String = "#00D4FF",
    val secondaryHex: String = "#9D4EDD"
)

data class ApkDownloadState(
    val projectId: String? = null,
    val fileName: String = "",
    val bytesDownloaded: Long = 0L,
    val totalBytes: Long = -1L,
    val attempt: Int = 1,
    val maxAttempts: Int = 4,
    val isDownloading: Boolean = false,
    val isResuming: Boolean = false,
    val isPaused: Boolean = false,
    val statusMessage: String = "",
    val error: String? = null,
    val completedFile: java.io.File? = null
) {
    val progressFloat: Float
        get() = if (totalBytes > 0) {
            (bytesDownloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
        } else 0f
}

@Immutable
data class CredentialTestResult(
    val success: Boolean,
    val message: String,
    val latencyMs: Long = 0L
)

object VortexDefaults {
    const val STANDARD_TIMEOUT_SECONDS: Long = 600L
    const val LAUNCHER_TIMEOUT_SECONDS: Long = 1800L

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

    val presetThemes = listOf(
        PresetTheme("Cyber Cyan", "#00D4FF", "#9D4EDD"),
        PresetTheme("Emerald Matrix", "#00FF87", "#60EFFF"),
        PresetTheme("Solar Ember", "#FF512F", "#F09819"),
        PresetTheme("Neon Rose", "#FF007F", "#7928CA"),
        PresetTheme("Void Purple", "#8A2387", "#E94057")
    )

    val quickHexSwatches = listOf(
        "#00D4FF", "#9D4EDD", "#00FF87", "#60EFFF",
        "#FF512F", "#F09819", "#FF007F", "#7928CA",
        "#38EF7D", "#11998E", "#F77737", "#8A2387"
    )

    fun sanitizeModel(model: String?): String {
        if (model == null) return availableModels.first()
        val trimmed = model.trim()
        return if (trimmed in availableModels) trimmed else availableModels.first()
    }

    fun sanitizeModelOrder(order: List<String>): List<String> {
        val valid = order.map { it.trim() }.filter { it in availableModels }.distinct()
        val missing = availableModels.filterNot { it in valid }
        return valid + missing
    }

    fun buildFallbackOrder(startingModel: String, configuredOrder: List<String>): List<String> {
        val valid = sanitizeModelOrder(configuredOrder)
        val start = sanitizeModel(startingModel)
        val index = valid.indexOf(start)
        if (index <= 0) return valid
        val head = valid[index]
        val remaining = valid.filter { it != head }
        return listOf(head) + remaining
    }

    fun isValidHex(hex: String?): Boolean {
        if (hex.isNullOrBlank()) return false
        val clean = hex.trim().removePrefix("#")
        if (clean.length != 6 && clean.length != 8) return false
        return clean.all { it.isDigit() || it in 'a'..'f' || it in 'A'..'F' }
    }

    fun normalizeHex(hex: String): String {
        val clean = hex.trim().removePrefix("#").uppercase()
        return "#$clean"
    }
}

data class PresetTheme(
    val name: String,
    val primaryHex: String,
    val secondaryHex: String
)
