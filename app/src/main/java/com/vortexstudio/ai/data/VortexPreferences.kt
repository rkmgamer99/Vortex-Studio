package com.vortexstudio.ai.data

import android.content.Context
import android.content.SharedPreferences
import com.vortexstudio.ai.model.BuildMode
import com.vortexstudio.ai.model.BuildStatus
import com.vortexstudio.ai.model.GodotGamePreset
import com.vortexstudio.ai.model.GodotGraphicsTier
import com.vortexstudio.ai.model.GodotRealismPreset
import com.vortexstudio.ai.model.GradientThemeConfig
import com.vortexstudio.ai.model.ModLoader
import com.vortexstudio.ai.model.PluginPlatform
import com.vortexstudio.ai.model.ScriptRuntime
import com.vortexstudio.ai.model.TimeoutMode
import com.vortexstudio.ai.model.VortexDefaults
import com.vortexstudio.ai.model.VortexProject
import com.vortexstudio.ai.model.WorkspaceBuildConfig
import org.json.JSONArray
import org.json.JSONObject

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
        val stored = prefs.getString(KEY_ACTIVE_MODEL, VortexDefaults.availableModels.first())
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
            val sanitized = VortexDefaults.sanitizeModelOrder(parsed)
            if (sanitized != parsed) {
                setModelPriorityOrder(sanitized)
            }
            sanitized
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

    fun setGradientTheme(primaryHex: String, secondaryHex: String) {
        val p = if (VortexDefaults.isValidHex(primaryHex)) VortexDefaults.normalizeHex(primaryHex) else "#00D4FF"
        val s = if (VortexDefaults.isValidHex(secondaryHex)) VortexDefaults.normalizeHex(secondaryHex) else "#9D4EDD"
        prefs.edit()
            .putString(KEY_PRIMARY_HEX, p)
            .putString(KEY_SECONDARY_HEX, s)
            .apply()
    }

    fun saveWorkspaceConfig(config: WorkspaceBuildConfig) {
        val json = JSONObject().apply {
            put("pluginPlatform", config.pluginPlatform.name)
            put("modLoader", config.modLoader.name)
            put("minecraftVersion", config.minecraftVersion)
            put("scriptRuntime", config.scriptRuntime.name)
            put("godotPreset", config.godotPreset.name)
            put("godotGraphicsTier", config.godotGraphicsTier.name)
            val arr = JSONArray()
            config.godotRealismPresets.forEach { arr.put(it.name) }
            put("godotRealismPresets", arr)
        }
        prefs.edit().putString(KEY_WORKSPACE_CONFIG, json.toString()).apply()
    }

    fun loadWorkspaceConfig(): WorkspaceBuildConfig {
        val raw = prefs.getString(KEY_WORKSPACE_CONFIG, null) ?: return WorkspaceBuildConfig()
        return try {
            val json = JSONObject(raw)
            val realismSet = mutableSetOf<GodotRealismPreset>()
            val arr = json.optJSONArray("godotRealismPresets")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val pName = arr.optString(i)
                    GodotRealismPreset.entries.firstOrNull { it.name == pName }?.let { realismSet.add(it) }
                }
            }
            WorkspaceBuildConfig(
                pluginPlatform = PluginPlatform.entries.firstOrNull { it.name == json.optString("pluginPlatform") } ?: PluginPlatform.PAPER,
                modLoader = ModLoader.entries.firstOrNull { it.name == json.optString("modLoader") } ?: ModLoader.FABRIC,
                minecraftVersion = json.optString("minecraftVersion", "1.21.4"),
                scriptRuntime = ScriptRuntime.entries.firstOrNull { it.name == json.optString("scriptRuntime") } ?: ScriptRuntime.PYTHON,
                godotPreset = GodotGamePreset.entries.firstOrNull { it.name == json.optString("godotPreset") } ?: GodotGamePreset.CAR_RACING,
                godotGraphicsTier = GodotGraphicsTier.entries.firstOrNull { it.name == json.optString("godotGraphicsTier") } ?: GodotGraphicsTier.MOBILE_GL_COMPATIBLE,
                godotRealismPresets = if (realismSet.isNotEmpty()) realismSet else WorkspaceBuildConfig().godotRealismPresets
            )
        } catch (_: Exception) {
            WorkspaceBuildConfig()
        }
    }

    fun saveProjects(projects: List<VortexProject>) {
        val arr = JSONArray()
        projects.forEach {
            val obj = JSONObject().apply {
                put("id", it.id)
                put("repoName", it.repoName)
                put("prompt", it.prompt)
                put("mode", it.mode.name)
                put("status", it.status.name)
                put("createdAt", it.createdAt)
                put("filesCount", it.filesCount)
                put("githubUrl", it.githubUrl)
                put("runId", it.runId ?: -1L)
                put("releaseTag", it.releaseTag ?: "")
                put("apkDownloadedPath", it.apkDownloadedPath ?: "")
            }
            arr.put(obj)
        }
        prefs.edit().putString(KEY_PROJECTS, arr.toString()).apply()
    }

    fun loadProjects(): List<VortexProject> {
        val raw = prefs.getString(KEY_PROJECTS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val runIdRaw = obj.optLong("runId", -1L)
                    add(
                        VortexProject(
                            id = obj.getString("id"),
                            repoName = obj.getString("repoName"),
                            prompt = obj.getString("prompt"),
                            mode = BuildMode.fromPersistedName(obj.optString("mode")),
                            status = BuildStatus.entries.firstOrNull { it.name == obj.optString("status") } ?: BuildStatus.IDLE,
                            createdAt = obj.getLong("createdAt"),
                            filesCount = obj.optInt("filesCount", 0),
                            githubUrl = obj.optString("githubUrl", ""),
                            runId = if (runIdRaw > 0L) runIdRaw else null,
                            releaseTag = obj.optString("releaseTag").takeIf { it.isNotBlank() },
                            apkDownloadedPath = obj.optString("apkDownloadedPath").takeIf { it.isNotBlank() }
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    companion object {
        private const val PREFS_NAME = "vortex_studio_preferences"
        private const val KEY_GEMINI_API = "gemini_api_key"
        private const val KEY_GITHUB_TOKEN = "github_pat_token"
        private const val KEY_GITHUB_OWNER = "github_owner_username"
        private const val KEY_ACTIVE_MODEL = "active_gemini_model"
        private const val KEY_MODEL_PRIORITY_ORDER = "model_priority_order_json"
        private const val KEY_FALLBACK_ENABLED = "fallback_enabled"
        private const val KEY_AUTO_FIX_ENABLED = "auto_fix_enabled"
        private const val KEY_SFX_ENABLED = "sfx_audio_enabled"
        private const val KEY_TIMEOUT_MODE = "timeout_mode_setting"
        private const val KEY_PRIMARY_HEX = "primary_accent_hex"
        private const val KEY_SECONDARY_HEX = "secondary_accent_hex"
        private const val KEY_WORKSPACE_CONFIG = "workspace_config_json"
        private const val KEY_PROJECTS = "vortex_projects_json"
    }
}
