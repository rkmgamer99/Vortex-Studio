package com.vortexstudio.ai.data

import android.content.Context
import android.content.SharedPreferences
import com.vortexstudio.ai.model.BuildMode
import com.vortexstudio.ai.model.GodotGamePreset
import com.vortexstudio.ai.model.GodotGraphicsTier
import com.vortexstudio.ai.model.GodotRealismPreset
import com.vortexstudio.ai.model.GradientThemeConfig
import com.vortexstudio.ai.model.JavaRuntime
import com.vortexstudio.ai.model.ModLoader
import com.vortexstudio.ai.model.PluginPlatform
import com.vortexstudio.ai.model.ScriptRuntime
import com.vortexstudio.ai.model.TimeoutMode
import com.vortexstudio.ai.model.VortexDefaults
import com.vortexstudio.ai.model.WorkspaceBuildConfig
import org.json.JSONArray
import org.json.JSONObject

class VortexPreferences(context: Context) {

    companion object {
        private const val PREFS_NAME = "vortex_studio_preferences"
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
        private const val KEY_GRADIENT_PRIMARY = "gradient_primary"
        private const val KEY_GRADIENT_SECONDARY = "gradient_secondary"
        private const val KEY_GRADIENT_NAME = "gradient_name"
        private const val KEY_WORKSPACE_CONFIG = "workspace_config"
    }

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

    fun getSelectedMode(): BuildMode {
        val name = prefs.getString(KEY_SELECTED_MODE, BuildMode.ANDROID_APP.name)
        return BuildMode.fromPersistedName(name)
    }

    fun setSelectedMode(mode: BuildMode) {
        prefs.edit().putString(KEY_SELECTED_MODE, mode.name).apply()
    }

    fun getTimeoutMode(): TimeoutMode {
        val name = prefs.getString(KEY_TIMEOUT_MODE, TimeoutMode.STANDARD.name)
        return TimeoutMode.entries.firstOrNull { it.name == name } ?: TimeoutMode.STANDARD
    }

    fun setTimeoutMode(mode: TimeoutMode) {
        prefs.edit().putString(KEY_TIMEOUT_MODE, mode.name).apply()
    }

    fun getGradientTheme(): GradientThemeConfig {
        return GradientThemeConfig(
            primaryHex = prefs.getString(KEY_GRADIENT_PRIMARY, "#00D2FF").orEmpty().ifBlank { "#00D2FF" },
            secondaryHex = prefs.getString(KEY_GRADIENT_SECONDARY, "#7928CA").orEmpty().ifBlank { "#7928CA" },
            name = prefs.getString(KEY_GRADIENT_NAME, "Cyber Vortex").orEmpty().ifBlank { "Cyber Vortex" }
        )
    }

    fun setGradientTheme(theme: GradientThemeConfig) {
        prefs.edit()
            .putString(KEY_GRADIENT_PRIMARY, theme.primaryHex)
            .putString(KEY_GRADIENT_SECONDARY, theme.secondaryHex)
            .putString(KEY_GRADIENT_NAME, theme.name)
            .apply()
    }

    fun getWorkspaceConfig(): WorkspaceBuildConfig {
        val raw = prefs.getString(KEY_WORKSPACE_CONFIG, null) ?: return WorkspaceBuildConfig()
        return try {
            val json = JSONObject(raw)
            WorkspaceBuildConfig(
                pluginPlatform = PluginPlatform.entries.firstOrNull { it.name == json.optString("pluginPlatform") } ?: PluginPlatform.PAPER,
                modLoader = ModLoader.entries.firstOrNull { it.name == json.optString("modLoader") } ?: ModLoader.FABRIC,
                scriptRuntime = ScriptRuntime.entries.firstOrNull { it.name == json.optString("scriptRuntime") } ?: ScriptRuntime.PYTHON,
                selectedJavaRuntime = JavaRuntime.entries.firstOrNull { it.name == json.optString("selectedJavaRuntime") } ?: JavaRuntime.JAVA_21,
                minecraftVersion = json.optString("minecraftVersion", "1.21.1"),
                universalMode = json.optBoolean("universalMode", true),
                godotGraphicsTier = GodotGraphicsTier.entries.firstOrNull { it.name == json.optString("godotGraphicsTier") } ?: GodotGraphicsTier.COMPATIBILITY,
                godotGamePreset = GodotGamePreset.entries.firstOrNull { it.name == json.optString("godotGamePreset") } ?: GodotGamePreset.THREE_D_ACTION,
                godotRealismPreset = GodotRealismPreset.entries.firstOrNull { it.name == json.optString("godotRealismPreset") } ?: GodotRealismPreset.STYLIZED_LOW_POLY
            )
        } catch (_: Exception) {
            WorkspaceBuildConfig()
        }
    }

    fun setWorkspaceConfig(config: WorkspaceBuildConfig) {
        try {
            val json = JSONObject().apply {
                put("pluginPlatform", config.pluginPlatform.name)
                put("modLoader", config.modLoader.name)
                put("scriptRuntime", config.scriptRuntime.name)
                put("selectedJavaRuntime", config.selectedJavaRuntime.name)
                put("minecraftVersion", config.minecraftVersion)
                put("universalMode", config.universalMode)
                put("godotGraphicsTier", config.godotGraphicsTier.name)
                put("godotGamePreset", config.godotGamePreset.name)
                put("godotRealismPreset", config.godotRealismPreset.name)
            }
            prefs.edit().putString(KEY_WORKSPACE_CONFIG, json.toString()).apply()
        } catch (_: Exception) {
        }
    }
}
