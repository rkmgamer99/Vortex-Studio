package com.vortexstudio.ai.model

import androidx.compose.runtime.Immutable

enum class VortexTab(val label: String) {
    BUILD("Build"),
    PROJECTS("Projects"),
    LIVE("Live"),
    SETTINGS("Settings")
}

enum class BuildMode(
    val label: String,
    val shortLabel: String,
    val placeholderHint: String,
    val targetTag: String,
    val timeoutSeconds: Long,
    val requiresPersistentKeystore: Boolean = false
) {
    PLUGIN(
        label = "Plugin",
        shortLabel = "Plugin",
        placeholderHint = "Describe commands, permissions, events, and Paper/Spigot version...",
        targetTag = "Paper 1.21",
        timeoutSeconds = 600L
    ),
    MOD(
        label = "Mod",
        shortLabel = "Mod",
        placeholderHint = "Describe blocks, items, mixins, loader (Fabric/Forge), and gameplay...",
        targetTag = "Fabric / NeoForge",
        timeoutSeconds = 600L
    ),
    ANDROID_APP(
        label = "Android App",
        shortLabel = "Android App",
        placeholderHint = "Describe screens, Jetpack Compose UI, permissions, and APK features...",
        targetTag = "Android APK",
        timeoutSeconds = 600L,
        requiresPersistentKeystore = true
    ),
    GODOT_GAME(
        label = "Godot 4 Game",
        shortLabel = "Godot 4",
        placeholderHint = "Describe scenes, GDScript mechanics, controls, audio, and export target...",
        targetTag = "Godot 4 APK",
        timeoutSeconds = 600L,
        requiresPersistentKeystore = true
    ),
    SCRIPT(
        label = "Script",
        shortLabel = "Script",
        placeholderHint = "Describe automation flow, inputs, outputs, runtime, and triggers...",
        targetTag = "Python / JS / Sh",
        timeoutSeconds = 600L
    ),
    MY_EDITION(
        label = "My Edition",
        shortLabel = "My Edition",
        placeholderHint = "Describe your custom launcher edition, runtime hooks, mods, and UI...",
        targetTag = "Launcher Mode",
        timeoutSeconds = 1800L,
        requiresPersistentKeystore = true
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
    val availableModels = listOf(
        "gemini-4-helium",
        "gemini-3.8-flash",
        "gemini-4-hydrogen",
        "gemini-3.5-flash-lite",
        "gemini-4-neon",
        "gemini-3.1-pro-preview",
        "gemini-2.5-flash",
        "gemini-2.5-pro",
        "gemini-2.0-flash"
    )

    const val STANDARD_TIMEOUT_SECONDS = 600L
    const val LAUNCHER_TIMEOUT_SECONDS = 1800L

    val fallbackTriggerCodes = setOf(429, 503, 409)

    fun sanitizeModel(model: String?): String {
        return if (model != null && availableModels.contains(model)) {
            model
        } else {
            availableModels.first()
        }
    }

    fun buildFallbackOrder(selectedModel: String): List<String> {
        val start = sanitizeModel(selectedModel)
        return listOf(start) + availableModels.filterNot { it == start }
    }

    fun timeoutSecondsForMode(mode: BuildMode): Long {
        return if (mode == BuildMode.MY_EDITION) LAUNCHER_TIMEOUT_SECONDS else STANDARD_TIMEOUT_SECONDS
    }

    val gradientPresets = listOf(
        GradientPreset("Cyber Vortex", "#00D4FF", "#9D4EDD"),
        GradientPreset("Neon Emerald", "#00F5A0", "#00D9F5"),
        GradientPreset("Solar Flare", "#FF7A18", "#FF3CAC"),
        GradientPreset("Plasma Pulse", "#FF4D94", "#5B6CFF"),
        GradientPreset("Arctic Prism", "#38BDF8", "#6366F1"),
        GradientPreset("Crimson Nova", "#FF4B5C", "#FFB830")
    )

    fun parseHexColorOrDefault(hex: String, fallback: Long): Long {
        val cleaned = hex.trim().removePrefix("#")
        if (cleaned.length != 6) return fallback
        return try {
            (0xFF000000L or cleaned.toLong(16))
        } catch (_: NumberFormatException) {
            fallback
        }
    }

    fun isValidHex(hex: String): Boolean {
        val cleaned = hex.trim().removePrefix("#")
        if (cleaned.length != 6) return false
        return cleaned.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }
    }

    fun normalizeHex(hex: String): String {
        val cleaned = hex.trim().removePrefix("#").uppercase()
        return "#$cleaned"
    }
}
