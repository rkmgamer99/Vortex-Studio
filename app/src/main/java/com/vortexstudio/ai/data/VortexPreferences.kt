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

    fun getGeminiApiKey(): String = prefs.getString(KEY_GEMINI_API, "").orEmpty().trim()

    fun setGeminiApiKey(key: String): Boolean {
        return prefs.edit().putString(KEY_GEMINI_API, key.trim()).commit()
    }

    fun getGitHubToken(): String = prefs.getString(KEY_GITHUB_TOKEN, "").orEmpty().trim()

    fun setGitHubToken(token: String): Boolean {
        return prefs.edit().putString(KEY_GITHUB_TOKEN, token.trim()).commit()
    }

    fun getGitHubOwner(): String = prefs.getString(KEY_GITHUB_OWNER, "").orEmpty().trim().removePrefix("@")

    fun setGitHubOwner(owner: String): Boolean {
        return prefs.edit().putString(KEY_GITHUB_OWNER, owner.trim().removePrefix("@")).commit()
    }

    fun saveCredentials(geminiKey: String, githubToken: String, githubOwner: String): Boolean {
        return prefs.edit()
            .putString(KEY_GEMINI_API, geminiKey.trim())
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
        val left = VortexDefaults.normalizeHex(
            prefs.getString(KEY_GRADIENT_PRIMARY, VortexDefaults.DEFAULT_LEFT_HEX),
            VortexDefaults.DEFAULT_LEFT_HEX
        )
        val right = VortexDefaults.normalizeHex(
            prefs.getString(KEY_GRADIENT_SECONDARY, VortexDefaults.DEFAULT_RIGHT_HEX),
            VortexDefaults.DEFAULT_RIGHT_HEX
        )
        return GradientThemeConfig(primaryHex = left, secondaryHex = right)
    }

    fun setGradientTheme(primaryHex: String, secondaryHex: String): GradientThemeConfig {
        val left = VortexDefaults.normalizeHex(primaryHex, VortexDefaults.DEFAULT_LEFT_HEX)
        val right = VortexDefaults.normalizeHex(secondaryHex, VortexDefaults.DEFAULT_RIGHT_HEX)
        prefs.edit()
            .putString(KEY_GRADIENT_PRIMARY, left)
            .putString(KEY_GRADIENT_SECONDARY, right)
            .commit()
        return GradientThemeConfig(primaryHex = left, secondaryHex = right)
    }

    fun loadWorkspaceConfig(): WorkspaceBuildConfig {
        val raw = prefs.getString(KEY_WORKSPACE_CONFIG, null) ?: return WorkspaceBuildConfig()
        return try {
            parseWorkspaceConfig(JSONObject(raw))
        } catch (_: Exception) {
            WorkspaceBuildConfig()
        }
    }

    fun saveWorkspaceConfig(config: WorkspaceBuildConfig) {
        prefs.edit().putString(KEY_WORKSPACE_CONFIG, serializeWorkspaceConfig(config).toString()).apply()
    }

    fun loadProjects(): List<VortexProject> {
        val raw = prefs.getString(KEY_PROJECTS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val mode = BuildMode.fromPersistedName(obj.optString("mode"))
                    val statusName = obj.optString("status", BuildStatus.IDLE.name)
                    val status = BuildStatus.entries.firstOrNull { it.name == statusName } ?: BuildStatus.IDLE
                    val wsObj = obj.optJSONObject("workspaceConfig")
                    add(
                        VortexProject(
                            id = obj.optString("id"),
                            name = obj.optString("name"),
                            mode = mode,
                            prompt = obj.optString("prompt"),
                            repoOwner = obj.optString("repoOwner"),
                            repoFullName = obj.optString("repoFullName"),
                            repoUrl = obj.optString("repoUrl"),
                            workflowUrl = obj.optString("workflowUrl"),
                            status = status,
                            lastModelUsed = VortexDefaults.sanitizeModel(obj.optString("lastModelUsed")),
                            filesCount = obj.optInt("filesCount", 0),
                            lastError = obj.optString("lastError"),
                            updatedAtMs = obj.optLong("updatedAtMs", System.currentTimeMillis()),
                            workspaceConfig = if (wsObj != null) parseWorkspaceConfig(wsObj) else WorkspaceBuildConfig(),
                            generatedSummary = obj.optString("generatedSummary")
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
                    put("mode", p.mode.name)
                    put("prompt", p.prompt)
                    put("repoOwner", p.repoOwner)
                    put("repoFullName", p.repoFullName)
                    put("repoUrl", p.repoUrl)
                    put("workflowUrl", p.workflowUrl)
                    put("status", p.status.name)
                    put("lastModelUsed", VortexDefaults.sanitizeModel(p.lastModelUsed))
                    put("filesCount", p.filesCount)
                    put("lastError", p.lastError)
                    put("updatedAtMs", p.updatedAtMs)
                    put("workspaceConfig", serializeWorkspaceConfig(p.workspaceConfig))
                    put("generatedSummary", p.generatedSummary)
                }
            )
        }
        prefs.edit().putString(KEY_PROJECTS, arr.toString()).apply()
    }

    private fun serializeWorkspaceConfig(config: WorkspaceBuildConfig): JSONObject {
        return JSONObject().apply {
            put("pluginPlatform", config.pluginPlatform.name)
            put("modLoader", config.modLoader.name)
            put("selectedJavaRuntime", config.selectedJavaRuntime.version)
            put("minecraftVersion", config.minecraftVersion)
            put("universalMode", config.universalMode)
            put("scriptRuntime", config.scriptRuntime.name)
            put("godotPreset", config.godotPreset.name)
            put("godotGraphicsTier", config.godotGraphicsTier.name)
            val presetsArr = JSONArray()
            config.godotRealismPresets.forEach { presetsArr.put(it.name) }
            put("godotRealismPresets", presetsArr)
        }
    }

    private fun parseWorkspaceConfig(obj: JSONObject): WorkspaceBuildConfig {
        val pluginName = obj.optString("pluginPlatform", PluginPlatform.PAPER.name)
        val modName = obj.optString("modLoader", ModLoader.FABRIC.name)
        val javaRuntime = JavaRuntime.fromVersion(obj.optString("selectedJavaRuntime", JavaRuntime.JAVA_21.version))
        val mcVersion = obj.optString("minecraftVersion", javaRuntime.minecraftVersions.first())
            .ifBlank { MinecraftJavaMapper.versionsForJava(javaRuntime).first() }
        val universalMode = obj.optBoolean("universalMode", false)
        val scriptName = obj.optString("scriptRuntime", ScriptRuntime.PYTHON.name)
        val godotPresetName = obj.optString("godotPreset", GodotGamePreset.FPS_ARENA.name)
        val godotTierName = obj.optString("godotGraphicsTier", GodotGraphicsTier.BALANCED_PBR.name)
        val realismArr = obj.optJSONArray("godotRealismPresets")
        val realismSet = if (realismArr != null) {
            buildSet {
                for (i in 0 until realismArr.length()) {
                    val name = realismArr.optString(i)
                    GodotRealismPreset.entries.firstOrNull { it.name == name }?.let { add(it) }
                }
            }
        } else {
            setOf(GodotRealismPreset.PBR_MATERIALS, GodotRealismPreset.REALTIME_SHADOWS, GodotRealismPreset.PARTICLE_FX)
        }
        return WorkspaceBuildConfig(
            pluginPlatform = PluginPlatform.entries.firstOrNull { it.name == pluginName } ?: PluginPlatform.PAPER,
            modLoader = ModLoader.entries.firstOrNull { it.name == modName } ?: ModLoader.FABRIC,
            selectedJavaRuntime = javaRuntime,
            minecraftVersion = mcVersion,
            universalMode = universalMode,
            scriptRuntime = ScriptRuntime.entries.firstOrNull { it.name == scriptName } ?: ScriptRuntime.PYTHON,
            godotPreset = GodotGamePreset.entries.firstOrNull { it.name == godotPresetName } ?: GodotGamePreset.FPS_ARENA,
            godotGraphicsTier = GodotGraphicsTier.entries.firstOrNull { it.name == godotTierName } ?: GodotGraphicsTier.BALANCED_PBR,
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
        private const val KEY_FALLBACK_ENABLED = "fallback_enabled"
        private const val KEY_AUTO_FIX_ENABLED = "auto_fix_enabled"
        private const val KEY_SFX_ENABLED = "sfx_enabled"
        private const val KEY_TIMEOUT_MODE = "timeout_mode"
        private const val KEY_GRADIENT_PRIMARY = "gradient_primary_hex"
        private const val KEY_GRADIENT_SECONDARY = "gradient_secondary_hex"
        private const val KEY_WORKSPACE_CONFIG = "workspace_config"
        private const val KEY_PROJECTS = "saved_projects"
    }
}
