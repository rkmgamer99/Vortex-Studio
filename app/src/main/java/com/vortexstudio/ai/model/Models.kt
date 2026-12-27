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
    const val STANDARD_TIMEOUT_SECONDS = 600L
    const val LAUNCHER_TIMEOUT_SECONDS = 1800L

    val availableModels: List<String> = listOf(
        "gemini-4-helium",
        "gemini-3.8-flash",
        "gemini-3.5-flash-lite",
        "gemini-2.5-pro",
        "gemini-4-hydrogen",
        "gemini-4-neon"
    )

    val fallbackTriggerCodes: Set<Int> = setOf(404, 408, 429, 500, 502, 503, 504)

    val gradientPresets: List<GradientPreset> = listOf(
        GradientPreset("Cyber Cyan", "#00D4FF", "#9D4EDD"),
        GradientPreset("Neon Mint", "#00F5A0", "#00D9F5"),
        GradientPreset("Solar Flare", "#FF8A00", "#E52E71"),
        GradientPreset("Hyper Violet", "#7F5AF0", "#2CB67D"),
        GradientPreset("Crimson Pulse", "#FF3D71", "#7000FF")
    )

    fun sanitizeModel(model: String?): String {
        val trimmed = model?.trim().orEmpty()
        return if (trimmed in availableModels) trimmed else availableModels.first()
    }

    fun sanitizeModelOrder(order: List<String>?): List<String> {
        if (order.isNullOrEmpty()) return availableModels
        val result = mutableListOf<String>()
        order.forEach { candidate ->
            val trimmed = candidate.trim()
            if (trimmed in availableModels && trimmed !in result) {
                result.add(trimmed)
            }
        }
        availableModels.forEach { model ->
            if (model !in result) {
                result.add(model)
            }
        }
        return result
    }

    fun buildFallbackOrder(
        startingModel: String,
        priorityOrder: List<String> = availableModels
    ): List<String> {
        val primary = sanitizeModel(startingModel)
        val sanitizedOrder = sanitizeModelOrder(priorityOrder)
        return listOf(primary) + sanitizedOrder.filter { it != primary }
    }

    fun isValidHex(hex: String): Boolean {
        val clean = hex.trim().removePrefix("#")
        return clean.length == 6 && clean.all { it.isDigit() || it.lowercaseChar() in 'a'..'f' }
    }

    fun normalizeHex(hex: String): String {
        val clean = hex.trim().removePrefix("#").uppercase()
        return if (isValidHex(clean)) "#$clean" else "#00D4FF"
    }
}
