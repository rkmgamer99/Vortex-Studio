package com.vortexstudio.ai.data

import android.content.Context
import android.content.SharedPreferences
import com.vortexstudio.ai.model.BuildMode
import com.vortexstudio.ai.model.BuildStatus
import com.vortexstudio.ai.model.GodotGamePreset
import com.vortexstudio.ai.model.GodotGraphicsTier
import com.vortexstudio.ai.model.GodotRealismPreset
import com.vortexstudio.ai.model.GradientThemeConfig
import com.vortexstudio.ai.model.JavaRuntime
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

class VortexPreferences(context: Context) {

    private val prefs: SharedPreferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getOpenRouterApiKey(): String = prefs.getString(KEY_OPENROUTER_API, "").orEmpty().trim()

    fun setOpenRouterApiKey(key: String): Boolean {
        return prefs.edit().putString(KEY_OPENROUTER_API, key.trim()).commit()
    }

    fun getGitHubToken(): String = prefs.getString(KEY_GITHUB_TOKEN, "").orEmpty().trim()

    fun setGitHubToken(token: String): Boolean {
        return prefs.edit().putString(KEY_GITHUB_TOKEN, token.trim()).commit()
    }

    fun getGitHubOwner(): String = prefs.getString(KEY_GITHUB_OWNER, "").orEmpty().trim().removePrefix("@")

    fun setGitHubOwner(owner: String): Boolean {
        return prefs.edit().putString(KEY_GITHUB_OWNER, owner.trim().removePrefix("@")).commit()
    }

    fun saveCredentials(openRouterKey: String, githubToken: String, githubOwner: String): Boolean {
        return prefs.edit()
            .putString(KEY_OPENROUTER_API, openRouterKey.trim())
            .putString(KEY_GITHUB_TOKEN, githubToken.trim())
            .putString(KEY_GITHUB_OWNER, githubOwner.trim().removePrefix("@"))
            .commit()
    }

    fun getActiveModel(): String {
        val stored = prefs.getString(KEY_ACTIVE_MODEL, VortexDefaults.DEFAULT_MODEL)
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

    fun resetModelPriorityOrder(): List<String> {
        setModelPriorityOrder(VortexDefaults.availableModels)
        return VortexDefaults.availableModels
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

    fun getSelectedMode(): BuildMode {
        return BuildMode.fromPersistedName(prefs.getString(KEY_SELECTED_MODE, BuildMode.ANDROID_APP.name))
    }

    fun setSelectedMode(mode: BuildMode) {
        prefs.edit().putString(KEY_SELECTED_MODE, mode.name).apply()
    }

    fun getGradientTheme(): GradientThemeConfig {
        val presetId = prefs.getString(KEY_THEME_PRESET_ID, null)
        return GradientThemeConfig.presets.firstOrNull { it.presetId == presetId }
            ?: GradientThemeConfig()
    }

    fun setGradientTheme(config: GradientThemeConfig) {
        prefs.edit().putString(KEY_THEME_PRESET_ID, config.presetId).apply()
    }

    fun getWorkspaceConfig(): WorkspaceBuildConfig {
        val raw = prefs.getString(KEY_WORKSPACE_CONFIG, null) ?: return WorkspaceBuildConfig()
        return try {
            val obj = JSONObject(raw)
            val mcVersion = obj.optString("minecraftVersion", "1.21.4").ifBlank { "1.21.4" }
            val javaName = obj.optString("selectedJavaRuntime", MinecraftJavaMapper.javaRuntimeForVersion(mcVersion).name)
            WorkspaceBuildConfig(
                pluginPlatform = PluginPlatform.entries.firstOrNull { it.name == obj.optString("pluginPlatform") } ?: PluginPlatform.PAPER,
                modLoader = ModLoader.entries.firstOrNull { it.name == obj.optString("modLoader") } ?: ModLoader.FABRIC,
                scriptRuntime = ScriptRuntime.entries.firstOrNull { it.name == obj.optString("scriptRuntime") } ?: ScriptRuntime.PYTHON,
                minecraftVersion = mcVersion,
                selectedJavaRuntime = JavaRuntime.entries.firstOrNull { it.name == javaName } ?: MinecraftJavaMapper.javaRuntimeForVersion(mcVersion),
                universalMode = obj.optBoolean("universalMode", false),
                godotGamePreset = GodotGamePreset.entries.firstOrNull { it.name == obj.optString("godotGamePreset") } ?: GodotGamePreset.ACTION_3D,
                godotGraphicsTier = GodotGraphicsTier.entries.firstOrNull { it.name == obj.optString("godotGraphicsTier") } ?: GodotGraphicsTier.BALANCED,
                godotRealismPreset = GodotRealismPreset.entries.firstOrNull { it.name == obj.optString("godotRealismPreset") } ?: GodotRealismPreset.STYLIZED
            )
        } catch (_: Exception) {
            WorkspaceBuildConfig()
        }
    }

    fun setWorkspaceConfig(config: WorkspaceBuildConfig) {
        val obj = JSONObject().apply {
            put("pluginPlatform", config.pluginPlatform.name)
            put("modLoader", config.modLoader.name)
            put("scriptRuntime", config.scriptRuntime.name)
            put("minecraftVersion", config.minecraftVersion)
            put("selectedJavaRuntime", config.selectedJavaRuntime.name)
            put("universalMode", config.universalMode)
            put("godotGamePreset", config.godotGamePreset.name)
            put("godotGraphicsTier", config.godotGraphicsTier.name)
            put("godotRealismPreset", config.godotRealismPreset.name)
        }
        prefs.edit().putString(KEY_WORKSPACE_CONFIG, obj.toString()).apply()
    }

    fun getProjects(): List<VortexProject> {
        val raw = prefs.getString(KEY_PROJECTS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    add(
                        VortexProject(
                            id = obj.optString("id"),
                            name = obj.optString("name"),
                            repoName = obj.optString("repoName"),
                            repoFullName = obj.optString("repoFullName"),
                            mode = BuildMode.fromPersistedName(obj.optString("mode")),
                            prompt = obj.optString("prompt"),
                            status = BuildStatus.entries.firstOrNull { it.name == obj.optString("status") } ?: BuildStatus.IDLE,
                            modelUsed = VortexDefaults.sanitizeModel(obj.optString("modelUsed")),
                            lastCommitUrl = obj.optString("lastCommitUrl"),
                            lastWorkflowUrl = obj.optString("lastWorkflowUrl"),
                            lastWorkflowRunId = obj.optLong("lastWorkflowRunId", 0L),
                            summary = obj.optString("summary"),
                            errorMessage = obj.optString("errorMessage"),
                            filesCount = obj.optInt("filesCount", 0),
                            updatedAt = obj.optString("updatedAt"),
                            apkCachedPath = obj.optString("apkCachedPath"),
                            releaseTag = obj.optString("releaseTag")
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
        projects.forEach { p ->
            arr.put(
                JSONObject().apply {
                    put("id", p.id)
                    put("name", p.name)
                    put("repoName", p.repoName)
                    put("repoFullName", p.repoFullName)
                    put("mode", p.mode.name)
                    put("prompt", p.prompt)
                    put("status", p.status.name)
                    put("modelUsed", VortexDefaults.sanitizeModel(p.modelUsed))
                    put("lastCommitUrl", p.lastCommitUrl)
                    put("lastWorkflowUrl", p.lastWorkflowUrl)
                    put("lastWorkflowRunId", p.lastWorkflowRunId)
                    put("summary", p.summary)
                    put("errorMessage", p.errorMessage)
                    put("filesCount", p.filesCount)
                    put("updatedAt", p.updatedAt)
                    put("apkCachedPath", p.apkCachedPath)
                    put("releaseTag", p.releaseTag)
                }
            )
        }
        prefs.edit().putString(KEY_PROJECTS, arr.toString()).apply()
    }

    companion object {
        private const val PREFS_NAME = "vortex_studio_prefs"
        private const val KEY_OPENROUTER_API = "openrouter_api_key"
        private const val KEY_GITHUB_TOKEN = "github_token"
        private const val KEY_GITHUB_OWNER = "github_owner"
        private const val KEY_ACTIVE_MODEL = "active_model"
        private const val KEY_MODEL_PRIORITY_ORDER = "model_priority_order"
        private const val KEY_FALLBACK_ENABLED = "fallback_enabled"
        private const val KEY_AUTO_FIX_ENABLED = "auto_fix_enabled"
        private const val KEY_SFX_ENABLED = "sfx_enabled"
        private const val KEY_TIMEOUT_MODE = "timeout_mode"
        private const val KEY_SELECTED_MODE = "selected_mode"
        private const val KEY_THEME_PRESET_ID = "theme_preset_id"
        private const val KEY_WORKSPACE_CONFIG = "workspace_config"
        private const val KEY_PROJECTS = "vortex_projects"
    }
}
