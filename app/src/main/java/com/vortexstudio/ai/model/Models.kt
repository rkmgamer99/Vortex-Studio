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
        starterPrompt = "Build a 3D Open-World Survival game in Godot 4 featuring procedural heightmap terrain, dynamic day/night cycle, gatherable trees/rocks using procedural meshes, inventory & crafting bar, health/stamina/hunger HUD, offline roaming AI bots, and mobile virtual joystick + action touch controls."
    ),
    ACTION(
        label = "Action",
        starterPrompt = "Build a 3D Third-Person Action combat game in Godot 4 with procedural arena geometry, responsive dash/melee/ranged attacks, wave-based offline enemy AI bots with state machines, hit particles, combo counter HUD, and mobile touch joystick + attack/dodge buttons."
    ),
    ARCADE_2D(
        label = "2D Arcade",
        starterPrompt = "Build a fast-paced 2D Arcade shooter/platformer game in Godot 4 with procedural vector/polygon sprites, progressive enemy AI waves, collectible power-ups, particle explosions, high-score persistence, and crisp mobile touch D-pad + fire controls."
    )
}

enum class GodotGraphicsTier(
    val label: String,
    val shortLabel: String,
    val description: String,
    val renderScale: String,
    val rendererMethod: String
) {
    LOW(
        label = "Low (Low-End Phones)",
        shortLabel = "Low",
        description = "0.75x scale • Mobile GLES3 • Lightweight shaders",
        renderScale = "0.75",
        rendererMethod = "gl_compatibility"
    ),
    MEDIUM(
        label = "Medium (Balanced)",
        shortLabel = "Medium",
        description = "1.0x scale • Mobile Renderer • Soft shadows",
        renderScale = "1.0",
        rendererMethod = "mobile"
    ),
    HIGH(
        label = "High (Flagship)",
        shortLabel = "High",
        description = "1.0x scale • MSAA 2x • Full realism pipeline",
        renderScale = "1.0",
        rendererMethod = "mobile"
    )
}

enum class GodotRealismPreset(val label: String) {
    PBR_MATERIALS("PBR Materials"),
    SOFT_SHADOWS("Soft Shadows"),
    HDRI("HDRI"),
    PLANAR_REFLECTIONS("Planar Reflections"),
    VOLUMETRIC_FOG("Volumetric Fog"),
    PARTICLES("Particles"),
    COLOR_GRADING("Color Grading")
}

@Immutable
data class JavaToolchainSpec(
    val javaVersion: Int,
    val gradleVersion: String,
    val label: String,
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
        "1.17.1",
        "1.16.5"
    )

    fun resolveToolchain(mcVersion: String): JavaToolchainSpec {
        val cleaned = mcVersion.trim().removePrefix("v")
        val parts = cleaned.split(".").mapNotNull { it.toIntOrNull() }
        val major = parts.getOrElse(0) { 1 }
        val minor = parts.getOrElse(1) { 21 }
        val patch = parts.getOrElse(2) { 0 }

        return when {
            major > 1 || minor >= 21 || (minor == 20 && patch >= 5) -> JavaToolchainSpec(
                javaVersion = 21,
                gradleVersion = "8.10.2",
                label = "Java 21 • Gradle 8.10.2",
                compatibilityNote = "Required by MC 1.20.5+ / 1.21.x+"
            )
            minor in 18..20 -> JavaToolchainSpec(
                javaVersion = 17,
                gradleVersion = "8.5",
                label = "Java 17 • Gradle 8.5",
                compatibilityNote = "Standard for MC 1.18 – 1.20.4"
            )
            minor == 17 -> JavaToolchainSpec(
                javaVersion = 17,
                gradleVersion = "7.6.4",
                label = "Java 17 (Target 16) • Gradle 7.6.4",
                compatibilityNote = "Compatible with MC 1.17.x"
            )
            else -> JavaToolchainSpec(
                javaVersion = 11,
                gradleVersion = "7.6.4",
                label = "Java 11 • Gradle 7.6.4",
                compatibilityNote = "Legacy MC 1.16.5 and older"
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
    val godotGraphicsTier: GodotGraphicsTier = GodotGraphicsTier.MEDIUM,
    val godotRealismPresets: Set<GodotRealismPreset> = setOf(
        GodotRealismPreset.PBR_MATERIALS,
        GodotRealismPreset.SOFT_SHADOWS,
        GodotRealismPreset.HDRI,
        GodotRealismPreset.PARTICLES
    )
)

enum class BuildStatus(val label: String) {
    READY("READY"),
    BUILDING("BUILDING"),
    FAILED("FAILED"),
    DRAFT("DRAFT"),
    NEEDS_KEY("KEY REQUIRED")
}

enum class LogLevel(val tag: String) {
    INFO("INFO"),
    API("API"),
    OK("OK"),
    WARN("WARN"),
    ERR("ERR"),
    BUILD("BUILD")
}

enum class LogFilter(val label: String, val level: LogLevel?) {
    ALL("ALL", null),
    INFO("INFO", LogLevel.INFO),
    API("API", LogLevel.API),
    OK("OK", LogLevel.OK),
    WARN("WARN", LogLevel.WARN),
    ERR("ERR", LogLevel.ERR),
    BUILD("BUILD", LogLevel.BUILD)
}

enum class TimeoutMode(val label: String, val seconds: Long) {
    STANDARD("10m Std", 600L),
    LAUNCHER("30m Lnch", 1800L)
}

@Immutable
data class GradientThemeConfig(
    val primaryHex: String = "#00D4FF",
    val secondaryHex: String = "#9D4EDD"
)

@Immutable
data class GradientPreset(
    val name: String,
    val primaryHex: String,
    val secondaryHex: String
)

@Immutable
data class VortexProject(
    val id: String,
    val repoName: String,
    val mode: BuildMode,
    val prompt: String,
    val status: BuildStatus,
    val updatedAt: Long,
    val lastSummary: String = "",
    val lastError: String = "",
    val lastModel: String = VortexDefaults.availableModels.first(),
    val githubOwner: String = "",
    val apkLocalPath: String = ""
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
data class ApkDownloadState(
    val isVisible: Boolean = false,
    val isDownloading: Boolean = false,
    val projectId: String? = null,
    val repoFullName: String = "",
    val fileName: String = "",
    val progress: Float = 0f,
    val bytesDownloaded: Long = 0L,
    val totalBytes: Long = -1L,
    val attempt: Int = 0,
    val maxAttempts: Int = 4,
    val statusMessage: String = "",
    val completedFilePath: String? = null,
    val errorMessage: String? = null,
    val isResuming: Boolean = false
)

object VortexDefaults {
    const val STANDARD_TIMEOUT_SECONDS = 600L
    const val LAUNCHER_TIMEOUT_SECONDS = 1800L

    val availableModels: List<String> = listOf(
        "gemini-2.5-flash",
        "gemini-2.5-pro",
        "gemini-2.0-flash",
        "gemini-2.0-flash-lite"
    )

    val gradientPresets: List<GradientPreset> = listOf(
        GradientPreset("Cyber Cyan", "#00D4FF", "#9D4EDD"),
        GradientPreset("Emerald Matrix", "#10B981", "#06B6D4"),
        GradientPreset("Solar Ember", "#F59E0B", "#EF4444"),
        GradientPreset("Neon Rose", "#EC4899", "#8B5CF6"),
        GradientPreset("Arctic Cobalt", "#38BDF8", "#3B82F6")
    )

    fun sanitizeModel(candidate: String?): String {
        val trimmed = candidate?.trim().orEmpty()
        return if (trimmed in availableModels) trimmed else availableModels.first()
    }

    fun sanitizeModelOrder(order: List<String>): List<String> {
        val valid = order.mapNotNull { m ->
            val t = m.trim()
            if (t in availableModels) t else null
        }.distinct()
        val missing = availableModels.filter { it !in valid }
        return (valid + missing).ifEmpty { availableModels }
    }

    fun buildFallbackOrder(startingModel: String, priorityOrder: List<String>): List<String> {
        val sanitizedStart = sanitizeModel(startingModel)
        val sanitizedOrder = sanitizeModelOrder(priorityOrder)
        return listOf(sanitizedStart) + sanitizedOrder.filter { it != sanitizedStart }
    }

    fun isValidHex(hex: String): Boolean {
        return Regex("^#?[0-9A-Fa-f]{6}$").matches(hex.trim())
    }

    fun normalizeHex(hex: String): String {
        val clean = hex.trim().removePrefix("#")
        return if (Regex("^[0-9A-Fa-f]{6}$").matches(clean)) {
            "#${clean.uppercase()}"
        } else {
            "#00D4FF"
        }
    }
}
