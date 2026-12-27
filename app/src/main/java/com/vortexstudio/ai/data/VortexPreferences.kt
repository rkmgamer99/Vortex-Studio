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

    fun setGradientTheme(config: GradientThemeConfig) {
        val primary = if (VortexDefaults.isValidHex(config.primaryHex)) {
            VortexDefaults.normalizeHex(config.primaryHex)
        } else {
            "#00D4FF"
        }
        val secondary = if (VortexDefaults.isValidHex(config.secondaryHex)) {
            VortexDefaults.normalizeHex(config.secondaryHex)
        } else {
            "#9D4EDD"
        }
        prefs.edit()
            .putString(KEY_PRIMARY_HEX, primary)
            .putString(KEY_SECONDARY_HEX, secondary)
            .apply()
    }

    fun loadWorkspaceConfig(): WorkspaceBuildConfig {
        val raw = prefs.getString(KEY_WORKSPACE_CONFIG, null)
        if (raw.isNullOrBlank()) return WorkspaceBuildConfig()
        return try {
            val obj = JSONObject(raw)
            parseWorkspaceConfig(obj)
        } catch (_: Exception) {
            WorkspaceBuildConfig()
        }
    }

    fun saveWorkspaceConfig(config: WorkspaceBuildConfig) {
        prefs.edit().putString(KEY_WORKSPACE_CONFIG, serializeWorkspaceConfig(config).toString()).apply()
    }

    fun loadProjects(): List<VortexProject> {
        val raw = prefs.getString(KEY_PROJECTS, null)
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val wsObj = obj.optJSONObject("workspaceConfig")
                    val mode = BuildMode.fromPersistedName(obj.optString("mode"))
                    val statusName = obj.optString("status", BuildStatus.QUEUED.name)
                    val status = BuildStatus.entries.firstOrNull { it.name == statusName } ?: BuildStatus.QUEUED
                    val id = obj.optString("id").ifBlank { UUID.randomUUID().toString() }
                    val name = obj.optString("name", obj.optString("repoName", "VortexProject"))
                    val repoName = obj.optString("repoName", name)
                    add(
                        VortexProject(
                            id = id,
                            name = name,
                            repoName = repoName,
                            fullRepoName = obj.optString("fullRepoName", ""),
                            mode = mode,
                            prompt = obj.optString("prompt", ""),
                            status = status,
                            modelUsed = VortexDefaults.sanitizeModel(obj.optString("modelUsed")),
                            summary = obj.optString("summary", ""),
                            filesCount = obj.optInt("filesCount", 0),
                            githubUrl = obj.optString("githubUrl", ""),
                            releaseTag = obj.optString("releaseTag", ""),
                            workspaceConfig = if (wsObj != null) parseWorkspaceConfig(wsObj) else WorkspaceBuildConfig(),
                            updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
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
            val obj = JSONObject().apply {
                put("id", project.id)
                put("name", project.name)
                put("repoName", project.repoName)
                put("fullRepoName", project.fullRepoName)
                put("mode", project.mode.name)
                put("prompt", project.prompt)
                put("status", project.status.name)
                put("modelUsed", VortexDefaults.sanitizeModel(project.modelUsed))
                put("summary", project.summary)
                put("filesCount", project.filesCount)
                put("githubUrl", project.githubUrl)
                put("releaseTag", project.releaseTag)
                put("workspaceConfig", serializeWorkspaceConfig(project.workspaceConfig))
                put("updatedAt", project.updatedAt)
            }
            arr.put(obj)
        }
        prefs.edit().putString(KEY_PROJECTS, arr.toString()).apply()
    }

    private fun serializeWorkspaceConfig(config: WorkspaceBuildConfig): JSONObject {
        val realismArr = JSONArray()
        config.godotRealismPresets.forEach { realismArr.put(it.name) }
        return JSONObject().apply {
            put("pluginPlatform", config.pluginPlatform.name)
            put("modLoader", config.modLoader.name)
            put("minecraftVersion", config.minecraftVersion)
            put("scriptRuntime", config.scriptRuntime.name)
            put("godotPreset", config.godotPreset.name)
            put("godotGraphicsTier", config.godotGraphicsTier.name)
            put("godotRealismPresets", realismArr)
        }
    }

    private fun parseWorkspaceConfig(obj: JSONObject): WorkspaceBuildConfig {
        val pluginName = obj.optString("pluginPlatform", PluginPlatform.PAPER.name)
        val pluginPlatform = PluginPlatform.entries.firstOrNull { it.name == pluginName } ?: PluginPlatform.PAPER

        val loaderName = obj.optString("modLoader", ModLoader.FABRIC.name)
        val modLoader = ModLoader.entries.firstOrNull { it.name == loaderName } ?: ModLoader.FABRIC

        val rawVersion = obj.optString("minecraftVersion", MinecraftJavaMapper.supportedVersions.first())
        val minecraftVersion = if (rawVersion.isNotBlank()) rawVersion else MinecraftJavaMapper.supportedVersions.first()

        val scriptName = obj.optString("scriptRuntime", ScriptRuntime.PYTHON.name)
        val scriptRuntime = ScriptRuntime.entries.firstOrNull { it.name == scriptName } ?: ScriptRuntime.PYTHON

        val presetName = obj.optString("godotPreset", GodotGamePreset.CAR_RACING.name)
        val godotPreset = GodotGamePreset.entries.firstOrNull { it.name == presetName } ?: GodotGamePreset.CAR_RACING

        val tierName = obj.optString("godotGraphicsTier", GodotGraphicsTier.BALANCED.name)
        val godotGraphicsTier = GodotGraphicsTier.entries.firstOrNull { it.name == tierName } ?: GodotGraphicsTier.BALANCED

        val realismArr = obj.optJSONArray("godotRealismPresets")
        val realismSet = if (realismArr != null) {
            buildSet {
                for (i in 0 until realismArr.length()) {
                    val name = realismArr.optString(i)
                    GodotRealismPreset.entries.firstOrNull { it.name == name }?.let { add(it) }
                }
            }
        } else {
            setOf(
                GodotRealismPreset.PBR_MATERIALS,
                GodotRealismPreset.DYNAMIC_SHADOWS,
                GodotRealismPreset.BLOOM_TONEMAP
            )
        }

        return WorkspaceBuildConfig(
            pluginPlatform = pluginPlatform,
            modLoader = modLoader,
            minecraftVersion = minecraftVersion,
            scriptRuntime = scriptRuntime,
            godotPreset = godotPreset,
            godotGraphicsTier = godotGraphicsTier,
            godotRealismPresets = realismSet
        )
    }

    companion object {
        private const val PREFS_NAME = "vortex_studio_prefs"
        private const val KEY_GEMINI_API = "gemini_api_key"
        private const val KEY_GITHUB_TOKEN = "github_token"
        private const val KEY_GITHUB_OWNER = "github_owner"
        private const val KEY_ACTIVE_MODEL = "active_model"
        private const val KEY_MODEL_PRIORITY_ORDER = "model_priority_order"
        private const val KEY_FALLBACK_ENABLED = "auto_fallback_enabled"
        private const val KEY_AUTO_FIX_ENABLED = "auto_fix_enabled"
        private const val KEY_SFX_ENABLED = "sfx_enabled"
        private const val KEY_TIMEOUT_MODE = "timeout_mode"
        private const val KEY_PRIMARY_HEX = "gradient_primary_hex"
        private const val KEY_SECONDARY_HEX = "gradient_secondary_hex"
        private const val KEY_WORKSPACE_CONFIG = "workspace_config"
        private const val KEY_PROJECTS = "projects_json"
    }
}
