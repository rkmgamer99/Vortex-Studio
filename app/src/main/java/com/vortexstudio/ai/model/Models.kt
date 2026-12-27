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
            "1.21.5",
            "1.21.4",
            "1.21.1",
            "1.20.6"
        )
    ),
    JAVA_25(
        version = "25",
        label = "Java 25",
        gradleVersion = "8.14",
        rangeLabel = "26.1+",
        minecraftVersions = listOf(
            "26.2",
            "26.1.2",
            "26.1"
        )
    );

    companion object {
        fun fromVersion(raw: String?): JavaRuntime {
            return entries.firstOrNull { it.version == raw || it.name == raw } ?: JAVA_21
        }
    }
}

@Immutable
data class ResolvedToolchain(
    val javaRuntime: JavaRuntime,
    val javaVersion: String,
    val bytecodeTarget: String,
    val gradleVersion: String,
    val minecraftVersion: String,
    val universalMode: Boolean
)

object MinecraftJavaMapper {
    val allMinecraftVersions: List<String> = JavaRuntime.entries.flatMap { it.minecraftVersions }

    fun javaForMinecraftVersion(mcVersion: String): JavaRuntime {
        val clean = mcVersion.trim()
        return when {
            clean.startsWith("26.") -> JavaRuntime.JAVA_25
            clean.startsWith("1.21") || clean.startsWith("1.20.5") || clean.startsWith("1.20.6") -> JavaRuntime.JAVA_21
            else -> JavaRuntime.JAVA_17
        }
    }

    fun versionsForJava(runtime: JavaRuntime): List<String> = runtime.minecraftVersions

    fun resolveToolchain(
        minecraftVersion: String,
        javaRuntime: JavaRuntime,
        universalMode: Boolean
    ): ResolvedToolchain {
        return if (universalMode) {
            ResolvedToolchain(
                javaRuntime = JavaRuntime.JAVA_17,
                javaVersion = "17",
                bytecodeTarget = "17",
                gradleVersion = "8.10.2",
                minecraftVersion = "1.16.5-26.x",
                universalMode = true
            )
        } else {
            val matched = javaForMinecraftVersion(minecraftVersion)
            val resolved = if (javaRuntime == matched) javaRuntime else matched
            ResolvedToolchain(
                javaRuntime = resolved,
                javaVersion = resolved.version,
                bytecodeTarget = resolved.version,
                gradleVersion = resolved.gradleVersion,
                minecraftVersion = minecraftVersion.ifBlank { resolved.minecraftVersions.first() },
                universalMode = false
            )
        }
    }
}

enum class GodotGamePreset(val label: String, val subtitle: String) {
    FPS_ARENA("FPS Arena", "3D shooter with bots"),
    RACING_DRIFT("Racing Drift", "Arcade track & physics"),
    SURVIVAL_CRAFT("Survival", "Open world gather & craft"),
    PLATFORMER_3D("3D Platformer", "Obstacle stages & coins"),
    RPG_QUEST("Action RPG", "Dungeons & loot system"),
    TOWER_DEFENSE("Tower Defense", "Waves & upgrades")
}

enum class GodotGraphicsTier(val label: String, val subtitle: String) {
    MOBILE_COMPAT("Mobile", "60 FPS Compat"),
    BALANCED_PBR("Balanced", "Dynamic Lights"),
    ULTRA_CINEMATIC("Ultra", "HDR + Shadows")
}

enum class GodotRealismPreset(val label: String) {
    PBR_MATERIALS("PBR Materials"),
    REALTIME_SHADOWS("Realtime Shadows"),
    VOLUMETRIC_FOG("Volumetric Fog"),
    PARTICLE_FX("Particle FX"),
    SPATIAL_AUDIO("Spatial Audio"),
    OFFLINE_BOTS("AI Bots")
}

@Immutable
data class WorkspaceBuildConfig(
    val pluginPlatform: PluginPlatform = PluginPlatform.PAPER,
    val modLoader: ModLoader = ModLoader.FABRIC,
    val selectedJavaRuntime: JavaRuntime = JavaRuntime.JAVA_21,
    val minecraftVersion: String = "1.21.4",
    val universalMode: Boolean = false,
    val scriptRuntime: ScriptRuntime = ScriptRuntime.PYTHON,
    val godotPreset: GodotGamePreset = GodotGamePreset.FPS_ARENA,
    val godotGraphicsTier: GodotGraphicsTier = GodotGraphicsTier.BALANCED_PBR,
    val godotRealismPresets: Set<GodotRealismPreset> = setOf(
        GodotRealismPreset.PBR_MATERIALS,
        GodotRealismPreset.REALTIME_SHADOWS,
        GodotRealismPreset.PARTICLE_FX
    )
)

enum class TimeoutMode(
    val label: String,
    val shortLabel: String,
    val seconds: Long,
    val description: String
) {
    STANDARD(
        label = "Standard (10 min)",
        shortLabel = "10m",
        seconds = 600L,
        description = "Balanced timeout for apps, plugins, mods, and scripts"
    ),
    EXTENDED(
        label = "Extended (30 min)",
        shortLabel = "30m",
        seconds = 1800L,
        description = "Deep synthesis window for large multi-screen builds"
    )
}

@Immutable
data class GradientThemeConfig(
    val primaryHex: String = VortexDefaults.DEFAULT_LEFT_HEX,
    val secondaryHex: String = VortexDefaults.DEFAULT_RIGHT_HEX
)

@Immutable
data class GradientPreset(
    val name: String,
    val primaryHex: String,
    val secondaryHex: String
)

enum class BuildStatus(val label: String) {
    IDLE("Idle"),
    PLANNING("Planning"),
    GENERATING("Generating"),
    PUSHING("Pushing"),
    BUILDING("Building"),
    AUTO_FIXING("Auto-Fixing"),
    SUCCESS("Success"),
    FAILED("Failed")
}

@Immutable
data class VortexProject(
    val id: String,
    val name: String,
    val mode: BuildMode,
    val prompt: String,
    val repoOwner: String = "",
    val repoFullName: String = "",
    val repoUrl: String = "",
    val workflowUrl: String = "",
    val status: BuildStatus = BuildStatus.IDLE,
    val lastModelUsed: String = VortexDefaults.DEFAULT_MODEL,
    val filesCount: Int = 0,
    val lastError: String = "",
    val updatedAtMs: Long = System.currentTimeMillis(),
    val workspaceConfig: WorkspaceBuildConfig = WorkspaceBuildConfig(),
    val generatedSummary: String = ""
)

enum class LogLevel(val tag: String) {
    OK("OK"),
    INFO("INFO"),
    API("API"),
    WARN("WARN"),
    ERR("ERR"),
    BUILD("BUILD")
}

enum class LogFilter(val label: String) {
    ALL("All"),
    BUILD("Build"),
    API("API"),
    WARN("Warn"),
    ERR("Error")
}

@Immutable
data class LogEntry(
    val id: Long,
    val timestamp: String,
    val level: LogLevel,
    val message: String,
    val projectId: String? = null,
    val model: String? = null
)

@Immutable
data class CredentialTestResult(
    val ok: Boolean,
    val statusCode: Int,
    val message: String,
    val latencyMs: Long
)

@Immutable
data class ApkDownloadState(
    val isDownloading: Boolean = false,
    val repoName: String = "",
    val fileName: String = "",
    val bytesDownloaded: Long = 0L,
    val totalBytes: Long = -1L,
    val statusMessage: String = "",
    val downloadedFilePath: String? = null,
    val releaseTag: String = "",
    val error: String? = null
)

object VortexDefaults {
    const val DEFAULT_MODEL: String = "gemini-4-helium"
    const val STANDARD_TIMEOUT_SECONDS: Long = 600L
    const val LAUNCHER_TIMEOUT_SECONDS: Long = 1800L

    const val DEFAULT_LEFT_HEX: String = "#00D4FF"
    const val DEFAULT_RIGHT_HEX: String = "#9D4EDD"

    val availableModels: List<String> = listOf(
        "gemini-4-helium",
        "gemini-4-hydrogen",
        "gemini-3.8-flash",
        "gemini-3.5-pro",
        "gemini-2.5-pro",
        "gemini-2.5-flash"
    )

    val gradientPresets: List<GradientPreset> = listOf(
        GradientPreset(name = "Cyber Cyan", primaryHex = "#00D4FF", secondaryHex = "#9D4EDD"),
        GradientPreset(name = "Emerald Matrix", primaryHex = "#00F5A0", secondaryHex = "#00D9F5"),
        GradientPreset(name = "Solar Flare", primaryHex = "#FF6B00", secondaryHex = "#FF2E93"),
        GradientPreset(name = "Plasma Violet", primaryHex = "#A855F7", secondaryHex = "#EC4899"),
        GradientPreset(name = "Crimson Pulse", primaryHex = "#FF2A5F", secondaryHex = "#FF7B00"),
        GradientPreset(name = "Arctic Ice", primaryHex = "#38BDF8", secondaryHex = "#818CF8")
    )

    val swatchHexPalette: List<String> = listOf(
        "#00D4FF",
        "#00F5A0",
        "#38BDF8",
        "#818CF8",
        "#9D4EDD",
        "#A855F7",
        "#EC4899",
        "#FF2E93",
        "#FF2A5F",
        "#FF6B00",
        "#FACC15",
        "#FFFFFF"
    )

    private val HEX_REGEX = Regex("^#?[0-9A-Fa-f]{6}([0-9A-Fa-f]{2})?$")

    fun isValidHex(raw: String?): Boolean {
        if (raw.isNullOrBlank()) return false
        return HEX_REGEX.matches(raw.trim())
    }

    fun normalizeHex(raw: String?, fallback: String): String {
        val trimmed = raw?.trim().orEmpty()
        if (!isValidHex(trimmed)) return fallback
        val clean = trimmed.removePrefix("#").uppercase()
        return "#${if (clean.length == 8) clean.substring(2) else clean}"
    }

    fun sanitizeModel(raw: String?): String {
        val clean = raw?.trim().orEmpty()
        return if (clean in availableModels) clean else DEFAULT_MODEL
    }

    fun sanitizeModelOrder(order: List<String>): List<String> {
        val valid = order
            .map { it.trim() }
            .filter { it in availableModels }
            .distinct()
            .toMutableList()
        availableModels.forEach { model ->
            if (model !in valid) valid.add(model)
        }
        return valid
    }

    fun buildFallbackOrder(
        startingModel: String,
        priorityOrder: List<String> = availableModels
    ): List<String> {
        val start = sanitizeModel(startingModel)
        val ordered = sanitizeModelOrder(priorityOrder)
        return buildList(ordered.size) {
            add(start)
            ordered.forEach { model ->
                if (model != start) add(model)
            }
        }
    }

    fun modelBadge(model: String): String {
        return when (model) {
            "gemini-4-helium" -> "DEFAULT"
            "gemini-4-hydrogen" -> "TURBO"
            "gemini-3.8-flash" -> "FAST"
            "gemini-3.5-pro" -> "PRO"
            "gemini-2.5-pro" -> "STABLE PRO"
            "gemini-2.5-flash" -> "LITE"
            else -> "AI"
        }
    }

    fun starterPromptFor(mode: BuildMode, config: WorkspaceBuildConfig = WorkspaceBuildConfig()): String {
        return when (mode) {
            BuildMode.PLUGIN -> "Create a high-performance ${config.pluginPlatform.label} plugin with /vortex menu GUI, custom enchanted crates, economy rewards, permission nodes, and configurable YAML messages."
            BuildMode.MOD -> "Create a ${config.modLoader.label} mod for Minecraft ${config.minecraftVersion} adding neon crystal ore, craftable plasma tools, a teleportation beacon block, custom particle effects, and balanced survival recipes."
            BuildMode.ANDROID_APP -> "Build a sleek dark glassmorphism Android Jetpack Compose app featuring a habit & focus timer dashboard, streak analytics, local SharedPreferences persistence, smooth animations, and customizable accent themes."
            BuildMode.GODOT_GAME -> "Create a ${config.godotPreset.label} 3D mobile game in Godot 4 with responsive dual touch controls, ${config.godotGraphicsTier.label} graphics, procedural geometry, offline AI bots, scoring HUD, and instant restart loop."
            BuildMode.SCRIPT -> "Write a clean ${config.scriptRuntime.label} automation CLI tool with structured argument parsing, colorized progress logs, JSON report export, retry logic, and graceful error handling."
            BuildMode.MY_EDITION -> "Build a custom Minecraft Java Android launcher with profile manager, modpack switcher, runtime RAM slider, live console viewer, glassmorphic dark UI, and persistent account storage."
        }
    }
}
