package com.vortexstudio.ai.data

import android.content.Context
import android.content.SharedPreferences
import com.vortexstudio.ai.model.BuildMode
import com.vortexstudio.ai.model.BuildStatus
import com.vortexstudio.ai.model.GodotGamePreset
import com.vortexstudio.ai.model.GodotGraphicsTier
import com.vortexstudio.ai.model.GodotRealismPreset
import com.vortexstudio.ai.model.GradientThemeConfig
import com.vortexstudio.ai.model.MinecraftJavaMapper
import com.vortexstudio.ai.model.ModLoader
import com.vortexstudio.ai.model.PluginPlatform
import com.vortexstudio.ai.model.ScriptRuntime
import com.vortexstudio.ai.model.TimeoutMode
import com.vortexstudio.ai.model.VortexDefaults
import com.vortexstudio.ai.model.VortexProject
import com.vortexstudio.ai.model.WorkspaceBuildConfig
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

class VortexPreferences(context: Context) {

    private val prefs: SharedPreferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getGeminiApiKey(): String = prefs.getString(KEY_GEMINI_API, "").orEmpty()

    fun setGeminiApiKey(key: String) {
        prefs.edit().putString(KEY_GEMINI_API, key.trim()).apply()
    }

    fun getGitHubToken(): String = prefs.getString(KEY_GITHUB_TOKEN, "").orEmpty()

    fun setGitHubToken(token: String) {
        prefs.edit().putString(KEY_GITHUB_TOKEN, token.trim()).apply()
    }

    fun getGitHubOwner(): String = prefs.getString(KEY_GITHUB_OWNER, "").orEmpty()

    fun setGitHubOwner(owner: String) {
        prefs.edit().putString(KEY_GITHUB_OWNER, owner.trim().removePrefix("@")).apply()
    }

    fun getActiveModel(): String {
        val stored = prefs.getString(KEY_ACTIVE_MODEL, getModelPriorityOrder().first())
        val sanitized = VortexDefaults.sanitizeModel(stored)
        if (sanitized != stored) {
            setActiveModel(sanitized)
        }
        return sanitized
    }

    fun setActiveModel(model: String) {
        prefs.edit().putString(KEY_ACTIVE_MODEL, VortexDefaults.sanitizeModel(model)).apply()
    }

    fun getModelPriorityOrder(): List<String> {
        val raw = prefs.getString(KEY_MODEL_PRIORITY_ORDER, null)
        if (raw.isNullOrBlank()) return VortexDefaults.availableModels
        return try {
            val arr = JSONArray(raw)
            val parsed = buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    add(arr.optString(i))
                }
            }
            VortexDefaults.sanitizeModelOrder(parsed)
        } catch (_: Exception) {
            VortexDefaults.availableModels
        }
    }

    fun setModelPriorityOrder(order: List<String>) {
        val sanitized = VortexDefaults.sanitizeModelOrder(order)
        val arr = JSONArray()
        sanitized.forEach { arr.put(it) }
        prefs.edit().putString(KEY_MODEL_PRIORITY_ORDER, arr.toString()).apply()
    }

    fun isFallbackEnabled(): Boolean = prefs.getBoolean(KEY_FALLBACK_ENABLED, true)

    fun setFallbackEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_FALLBACK_ENABLED, enabled).apply()
    }

    fun isAutoFixEnabled(): Boolean = prefs.getBoolean(KEY_AUTO_FIX_ENABLED, true)

    fun setAutoFixEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_FIX_ENABLED, enabled).apply()
    }

    fun isSfxEnabled(): Boolean = prefs.getBoolean(KEY_SFX_ENABLED, true)

    fun setSfxEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SFX_ENABLED, enabled).apply()
    }

    fun getTimeoutMode(): TimeoutMode {
        val name = prefs.getString(KEY_TIMEOUT_MODE, TimeoutMode.STANDARD.name)
        return TimeoutMode.entries.firstOrNull { it.name == name } ?: TimeoutMode.STANDARD
    }

    fun setTimeoutMode(mode: TimeoutMode) {
        prefs.edit().putString(KEY_TIMEOUT_MODE, mode.name).apply()
    }

    fun getGradientTheme(): GradientThemeConfig {
        val primary = prefs.getString(KEY_PRIMARY_HEX, "#00D4FF") ?: "#00D4FF"
        val secondary = prefs.getString(KEY_SECONDARY_HEX, "#9D4EDD") ?: "#9D4EDD"
        return GradientThemeConfig(
            primaryHex = if (VortexDefaults.isValidHex(primary)) VortexDefaults.normalizeHex(primary) else "#00D4FF",
            secondaryHex = if (VortexDefaults.isValidHex(secondary)) VortexDefaults.normalizeHex(secondary) else "#9D4EDD"
        )
    }

    fun setGradientTheme(config: GradientThemeConfig) {
        prefs.edit()
            .putString(KEY_PRIMARY_HEX, VortexDefaults.normalizeHex(config.primaryHex))
            .putString(KEY_SECONDARY_HEX, VortexDefaults.normalizeHex(config.secondaryHex))
            .apply()
    }

    fun loadWorkspaceConfig(): WorkspaceBuildConfig {
        val raw = prefs.getString(KEY_WORKSPACE_CONFIG, null) ?: return WorkspaceBuildConfig()
        return try {
            val obj = JSONObject(raw)
            val platform = PluginPlatform.entries.firstOrNull { it.name == obj.optString("pluginPlatform") }
                ?: PluginPlatform.PAPER
            val loader = ModLoader.entries.firstOrNull { it.name == obj.optString("modLoader") }
                ?: ModLoader.FABRIC
            val mcVersion = obj.optString("minecraftVersion").takeIf {
                it in MinecraftJavaMapper.supportedVersions
            } ?: MinecraftJavaMapper.supportedVersions.first()
            val runtime = ScriptRuntime.entries.firstOrNull { it.name == obj.optString("scriptRuntime") }
                ?: ScriptRuntime.PYTHON
            val preset = GodotGamePreset.entries.firstOrNull { it.name == obj.optString("godotPreset") }
                ?: GodotGamePreset.CAR_RACING
            val tier = GodotGraphicsTier.entries.firstOrNull { it.name == obj.optString("godotGraphicsTier") }
                ?: GodotGraphicsTier.MEDIUM
            val realismArr = obj.optJSONArray("godotRealismPresets")
            val realism = if (realismArr != null) {
                buildSet {
                    for (i in 0 until realismArr.length()) {
                        GodotRealismPreset.entries.firstOrNull { it.name == realismArr.optString(i) }?.let { add(it) }
                    }
                }
            } else {
                WorkspaceBuildConfig().godotRealismPresets
            }
            WorkspaceBuildConfig(
                pluginPlatform = platform,
                modLoader = loader,
                minecraftVersion = mcVersion,
                scriptRuntime = runtime,
                godotPreset = preset,
                godotGraphicsTier = tier,
                godotRealismPresets = realism
            )
        } catch (_: Exception) {
            WorkspaceBuildConfig()
        }
    }

    fun saveWorkspaceConfig(config: WorkspaceBuildConfig) {
        val obj = JSONObject().apply {
            put("pluginPlatform", config.pluginPlatform.name)
            put("modLoader", config.modLoader.name)
            put("minecraftVersion", config.minecraftVersion)
            put("scriptRuntime", config.scriptRuntime.name)
            put("godotPreset", config.godotPreset.name)
            put("godotGraphicsTier", config.godotGraphicsTier.name)
            put("godotRealismPresets", JSONArray().apply {
                config.godotRealismPresets.forEach { put(it.name) }
            })
        }
        prefs.edit().putString(KEY_WORKSPACE_CONFIG, obj.toString()).apply()
    }

    fun loadProjects(): List<VortexProject> {
        val initialized = prefs.getBoolean(KEY_PROJECTS_INITIALIZED, false)
        val raw = prefs.getString(KEY_PROJECTS_JSON, null)
        if (!initialized || raw.isNullOrBlank()) {
            val defaults = defaultSeedProjects()
            saveProjects(defaults)
            return defaults
        }
        return try {
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    add(
                        VortexProject(
                            id = obj.optString("id", UUID.randomUUID().toString()),
                            repoName = obj.optString("repoName", "vortex-project"),
                            mode = BuildMode.fromPersistedName(obj.optString("mode")),
                            prompt = obj.optString("prompt"),
                            status = BuildStatus.entries.firstOrNull { it.name == obj.optString("status") }
                                ?: BuildStatus.DRAFT,
                            updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
                            lastSummary = obj.optString("lastSummary"),
                            lastError = obj.optString("lastError"),
                            lastModel = VortexDefaults.sanitizeModel(obj.optString("lastModel")),
                            githubOwner = obj.optString("githubOwner"),
                            apkLocalPath = obj.optString("apkLocalPath")
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveProjects(projects: List<VortexProject>) {
        val arr = JSONArray()
        projects.forEach { project ->
            arr.put(JSONObject().apply {
                put("id", project.id)
                put("repoName", project.repoName)
                put("mode", project.mode.name)
                put("prompt", project.prompt)
                put("status", project.status.name)
                put("updatedAt", project.updatedAt)
                put("lastSummary", project.lastSummary)
                put("lastError", project.lastError)
                put("lastModel", project.lastModel)
                put("githubOwner", project.githubOwner)
                put("apkLocalPath", project.apkLocalPath)
            })
        }
        prefs.edit()
            .putBoolean(KEY_PROJECTS_INITIALIZED, true)
            .putString(KEY_PROJECTS_JSON, arr.toString())
            .apply()
    }

    private fun defaultSeedProjects(): List<VortexProject> {
        val now = System.currentTimeMillis()
        return listOf(
            VortexProject(
                id = "seed-godot-racer",
                repoName = "NeonDrift3D",
                mode = BuildMode.GODOT_GAME,
                prompt = GodotGamePreset.CAR_RACING.starterPrompt,
                status = BuildStatus.DRAFT,
                updatedAt = now - 3_600_000L,
                lastSummary = "Godot 4.3 Car Racing template ready"
            ),
            VortexProject(
                id = "seed-paper-plugin",
                repoName = "VortexCorePlugin",
                mode = BuildMode.PLUGIN,
                prompt = "Paper 1.21.4 survival economy & /vortex GUI menu plugin with YAML persistence.",
                status = BuildStatus.DRAFT,
                updatedAt = now - 7_200_000L,
                lastSummary = "Paper 1.21.4 (Java 21) template ready"
            )
        )
    }

    companion object {
        private const val PREFS_NAME = "vortex_studio_prefs"
        private const val KEY_GEMINI_API = "gemini_api_key"
        private const val KEY_GITHUB_TOKEN = "github_token"
        private const val KEY_GITHUB_OWNER = "github_owner"
        private const val KEY_ACTIVE_MODEL = "active_model"
        private const val KEY_MODEL_PRIORITY_ORDER = "model_priority_order"
        private const val KEY_FALLBACK_ENABLED = "fallback_enabled"
        private const val KEY_AUTO_FIX_ENABLED = "auto_fix_enabled"
        private const val KEY_SFX_ENABLED = "sfx_enabled"
        private const val KEY_TIMEOUT_MODE = "timeout_mode"
        private const val KEY_PRIMARY_HEX = "primary_hex"
        private const val KEY_SECONDARY_HEX = "secondary_hex"
        private const val KEY_PROJECTS_INITIALIZED = "projects_initialized"
        private const val KEY_PROJECTS_JSON = "projects_json"
        private const val KEY_WORKSPACE_CONFIG = "workspace_config"
    }
}
