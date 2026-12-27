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
    val targetTag: String
) {
    PLUGIN(
        label = "Plugin",
        shortLabel = "Plugin",
        placeholderHint = "Describe commands, permissions, events, and Paper/Spigot version...",
        targetTag = "Paper 1.21"
    ),
    MOD(
        label = "Mod",
        shortLabel = "Mod",
        placeholderHint = "Describe blocks, items, mixins, loader (Fabric/Forge), and gameplay...",
        targetTag = "Fabric / NeoForge"
    ),
    APP_GAME(
        label = "App / Game",
        shortLabel = "App / Game",
        placeholderHint = "Describe screens, mechanics, controls, visual style, and features...",
        targetTag = "Android APK"
    ),
    SCRIPT(
        label = "Script",
        shortLabel = "Script",
        placeholderHint = "Describe automation flow, inputs, outputs, runtime, and triggers...",
        targetTag = "Python / JS / Sh"
    ),
    MY_EDITION(
        label = "My Edition",
        shortLabel = "My Edition",
        placeholderHint = "Describe your custom preset, architecture rules, and build target...",
        targetTag = "Custom Blueprint"
    )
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
    FAST("30s Fast", 30L),
    BALANCED("60s Bal", 60L),
    DEEP("120s Deep", 120L)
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
    val lastModel: String = "gemini-2.5-flash"
)

@Immutable
data class LogEntry(
    val id: Long,
    val timestamp: String,
    val level: LogLevel,
    val message: String,
    val projectId: String? = null
)

object VortexDefaults {
    val availableModels = listOf(
        "gemini-2.5-flash",
        "gemini-2.0-flash",
        "gemini-1.5-flash",
        "gemini-1.5-pro"
    )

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
