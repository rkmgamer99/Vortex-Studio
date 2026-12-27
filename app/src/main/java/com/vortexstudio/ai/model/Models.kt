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
        gradleVersion = "9.1.0",
        rangeLabel = "26.1 – 26.3",
        minecraftVersions = listOf(
            "26.3",
            "26.2",
            "26.1.2",
            "26.1"
        )
    );

    companion object {
        fun fromPersistedName(name: String?): JavaRuntime? {
            if (name.isNullOrBlank()) return null
            return entries.firstOrNull { it.name == name || it.version == name }
        }
    }
}

@Immutable
data class MinecraftToolchain(
    val javaVersion: String,
    val gradleVersion: String,
    val compatibilityNote: String,
    val javaRuntime: JavaRuntime,
    val isUniversal: Boolean = false,
    val bytecodeTarget: String = javaVersion
)

object MinecraftJavaMapper {
    val javaRuntimes: List<JavaRuntime> = JavaRuntime.entries

    val supportedVersions: List<String> = JavaRuntime.entries.flatMap { it.minecraftVersions }

    fun versionsForJava(runtime: JavaRuntime): List<String> = runtime.minecraftVersions

    fun javaRuntimeForVersion(version: String): JavaRuntime {
        val clean = version.trim()
        return JavaRuntime.entries.firstOrNull { clean in it.minecraftVersions }
            ?: when {
                clean.startsWith("26.") -> JavaRuntime.JAVA_25
                clean.startsWith("1.21") || clean == "1.20.6" || clean == "1.20.5" -> JavaRuntime.JAVA_21
                else -> JavaRuntime.JAVA_17
            }
    }

    fun coerceVersionForJava(runtime: JavaRuntime, candidateVersion: String): String {
        val clean = candidateVersion.trim()
        return if (clean in runtime.minecraftVersions) clean else runtime.minecraftVersions.first()
    }

    fun resolveToolchain(
        minecraftVersion: String,
        javaRuntime: JavaRuntime? = null,
        universalMode: Boolean = false
    ): MinecraftToolchain {
        if (universalMode) {
            return MinecraftToolchain(
                javaVersion = "21",
                gradleVersion = "8.10.2",
                compatibilityNote = "Universal Mode: multi-version compatible (1.16.5 – 26.x) with Java 17 bytecode baseline compiled on JDK 21",
                javaRuntime = JavaRuntime.JAVA_21,
                isUniversal = true,
                bytecodeTarget = "17"
            )
        }
        val runtime = javaRuntime ?: javaRuntimeForVersion(minecraftVersion)
        val resolvedVersion = coerceVersionForJava(runtime, minecraftVersion)
        return MinecraftToolchain(
            javaVersion = runtime.version,
            gradleVersion = runtime.gradleVersion,
            compatibilityNote = "${runtime.label} + Gradle ${runtime.gradleVersion} for Minecraft $resolvedVersion",
            javaRuntime = runtime,
            isUniversal = false,
            bytecodeTarget = runtime.version
        )
    }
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
        starterPrompt = "Build a 3D Open-World Survival game in Godot 4 featuring procedural heightmap terrain, stylized pine trees and rocks, day/night sun cycle, player stamina/hunger/health HUD, resource gathering with inventory slots, campfire crafting, and mobile virtual joystick + action buttons."
    ),
    FPS_ARENA(
        label = "FPS Arena",
        starterPrompt = "Build a fast-paced 3D FPS Arena game in Godot 4 with procedural sci-fi cover layout, smooth dual-stick mobile touch camera and movement controls, raycast blaster with muzzle flash and recoil, wave-based offline enemy bots, wave/score/health HUD, and hit markers."
    ),
    PLATFORMER_3D(
        label = "3D Platformer",
        starterPrompt = "Build a colorful 3D Platformer in Godot 4 with coyote time, double jump, moving floating islands, collectible energy gems, checkpoint beacons, rotating hazards, mobile touch joystick + jump button, and stage timer HUD."
    )
}

enum class GodotGraphicsTier(
    val label: String,
    val detail: String
) {
    MOBILE_LOW("Mobile Low", "60 FPS safe • baked lighting"),
    BALANCED("Balanced", "Crisp PBR • dynamic sun"),
    ULTRA("Ultra", "HDR • shadows • post-FX")
}

enum class GodotRealismPreset(val label: String) {
    DYNAMIC_LIGHTING("Dynamic Lighting"),
    PBR_MATERIALS("PBR Materials"),
    VOLUMETRIC_FOG("Fog / Atmosphere"),
    SOFT_SHADOWS("Soft Shadows"),
    POST_PROCESSING("Bloom / ACES"),
    PARTICLE_FX("Particle FX")
}

enum class TimeoutMode(
    val label: String,
    val shortLabel: String,
    val seconds: Long
) {
    STANDARD("Standard (10m)", "10m", 600L),
    EXTENDED("Extended (20m)", "20m", 1200L),
    LAUNCHER("Launcher (30m)", "30m", 1800L)
}

@Immutable
data class GradientThemeConfig(
    val primaryHex: String = "#00D4FF",
    val secondaryHex: String = "#9D4EDD"
)

@Immutable
data class ThemePreset(
    val name: String,
    val primaryHex: String,
    val secondaryHex: String
)

@Immutable
data class WorkspaceBuildConfig(
    val pluginPlatform: PluginPlatform = PluginPlatform.PAPER,
    val modLoader: ModLoader = ModLoader.FABRIC,
    val selectedJavaRuntime: JavaRuntime = JavaRuntime.JAVA_21,
    val minecraftVersion: String = "1.21.4",
    val universalMode: Boolean = false,
    val scriptRuntime: ScriptRuntime = ScriptRuntime.PYTHON,
    val godotGamePreset: GodotGamePreset = GodotGamePreset.CAR_RACING,
    val godotGraphicsTier: GodotGraphicsTier = GodotGraphicsTier.BALANCED,
    val godotRealismPresets: Set<GodotRealismPreset> = setOf(
        GodotRealismPreset.DYNAMIC_LIGHTING,
        GodotRealismPreset.PBR_MATERIALS,
        GodotRealismPreset.SOFT_SHADOWS
    )
)

enum class BuildStatus(val label: String) {
    QUEUED("Queued"),
    GENERATING("Generating"),
    PUSHING("Pushing"),
    BUILDING("CI Building"),
    SUCCESS("Success"),
    FAILED("Failed")
}

@Immutable
data class VortexProject(
    val id: String,
    val name: String,
    val repoName: String,
    val repoFullName: String = "",
    val mode: BuildMode,
    val prompt: String,
    val status: BuildStatus = BuildStatus.QUEUED,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val modelUsed: String = "",
    val targetSummary: String = "",
    val htmlUrl: String = "",
    val workflowRunId: Long? = null,
    val workflowUrl: String = "",
    val releaseTag: String = "",
    val errorSummary: String = "",
    val filesCommitted: Int = 0,
    val fallbackSwitches: Int = 0
)

enum class LogLevel(val badge: String) {
    OK("OK"),
    INFO("INFO"),
    API("API"),
    WARN("WARN"),
    ERR("ERR"),
    BUILD("BUILD")
}

enum class LogFilter(val label: String, val level: LogLevel?) {
    ALL("All", null),
    OK("OK", LogLevel.OK),
    INFO("Info", LogLevel.INFO),
    API("API", LogLevel.API),
    WARN("Warn", LogLevel.WARN),
    ERR("Err", LogLevel.ERR),
    BUILD("Build", LogLevel.BUILD)
}

@Immutable
data class LogEntry(
    val id: Long,
    val timestamp: String,
    val level: LogLevel,
    val tag: String,
    val message: String,
    val projectId: String? = null
)

@Immutable
data class CredentialTestResult(
    val ok: Boolean,
    val statusCode: Int,
    val message: String,
    val latencyMs: Long,
    val githubLogin: String? = null,
    val testedAtMs: Long = System.currentTimeMillis()
)

@Immutable
data class ApkDownloadState(
    val isDownloading: Boolean = false,
    val projectId: String? = null,
    val repoName: String = "",
    val fileName: String = "",
    val bytesDownloaded: Long = 0L,
    val totalBytes: Long = -1L,
    val attempt: Int = 1,
    val maxAttempts: Int = 4,
    val isResuming: Boolean = false,
    val statusMessage: String = "",
    val errorMessage: String? = null,
    val completedFile: String? = null,
    val releaseTag: String? = null
)

object VortexDefaults {
    const val STANDARD_TIMEOUT_SECONDS = 600L
    const val LAUNCHER_TIMEOUT_SECONDS = 1800L

    val availableModels: List<String> = listOf(
        "gemini-2.5-flash",
        "gemini-2.5-pro",
        "gemini-2.0-flash",
        "gemini-2.0-flash-lite",
        "gemini-1.5-pro",
        "gemini-1.5-flash"
    )

    val themePresets: List<ThemePreset> = listOf(
        ThemePreset("Cyber Cyan", "#00D4FF", "#9D4EDD"),
        ThemePreset("Emerald Matrix", "#10B981", "#06B6D4"),
        ThemePreset("Solar Flare", "#F97316", "#EC4899"),
        ThemePreset("Plasma Violet", "#8B5CF6", "#3B82F6"),
        ThemePreset("Crimson Pulse", "#EF4444", "#F59E0B"),
        ThemePreset("Arctic Ice", "#38BDF8", "#818CF8")
    )

    fun sanitizeModel(candidate: String?): String {
        val clean = candidate?.trim().orEmpty()
        return if (clean in availableModels) clean else availableModels.first()
    }

    fun sanitizeModelOrder(order: List<String>): List<String> {
        val valid = order.map { it.trim() }.filter { it in availableModels }.distinct().toMutableList()
        availableModels.forEach { model ->
            if (model !in valid) valid.add(model)
        }
        return valid
    }

    fun buildFallbackOrder(startingModel: String, priorityOrder: List<String>): List<String> {
        val start = sanitizeModel(startingModel)
        val cleanOrder = sanitizeModelOrder(priorityOrder)
        return listOf(start) + cleanOrder.filter { it != start }
    }

    fun isValidHex(raw: String): Boolean {
        val clean = raw.trim().removePrefix("#")
        return clean.matches(Regex("^[0-9A-Fa-f]{6}$|^[0-9A-Fa-f]{8}$"))
    }

    fun normalizeHex(raw: String): String {
        val clean = raw.trim().removePrefix("#").uppercase()
        return "#$clean"
    }
}
