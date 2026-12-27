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

    fun loadProjects(): List<VortexProject> {
        val raw = prefs.getString(KEY_PROJECTS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            val list = mutableListOf<VortexProject>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                list.add(deserializeProject(obj))
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveProjects(projects: List<VortexProject>) {
        val arr = JSONArray()
        projects.forEach { arr.put(serializeProject(it)) }
        prefs.edit().putString(KEY_PROJECTS, arr.toString()).apply()
    }

    fun loadWorkspaceConfig(): WorkspaceBuildConfig {
        val raw = prefs.getString(KEY_WORKSPACE_CONFIG, null) ?: return WorkspaceBuildConfig()
        return try {
            val obj = JSONObject(raw)
            val platformName = obj.optString("pluginPlatform", PluginPlatform.PAPER.name)
            val loaderName = obj.optString("modLoader", ModLoader.FABRIC.name)
            val mcVer = obj.optString("mcVersion", "1.21.1")
            val scriptName = obj.optString("scriptRuntime", ScriptRuntime.PYTHON.name)
            val godotPresetName = obj.optString("godotPreset", GodotGamePreset.CAR_RACING.name)
            val godotTierName = obj.optString("godotTier", GodotGraphicsTier.BALANCED.name)
            val realismArr = obj.optJSONArray("godotRealism")
            val realismSet = mutableSetOf<GodotRealismPreset>()
            if (realismArr != null) {
                for (i in 0 until realismArr.length()) {
                    val enumName = realismArr.optString(i)
                    GodotRealismPreset.entries.firstOrNull { it.name == enumName }?.let { realismSet.add(it) }
                }
            } else {
                realismSet.addAll(listOf(GodotRealismPreset.PHYSICAL_SKY, GodotRealismPreset.OFFLINE_AI_BOTS, GodotRealismPreset.GLOW_BLOOM, GodotRealismPreset.TOUCH_JOYSTICKS))
            }
            WorkspaceBuildConfig(
                pluginPlatform = PluginPlatform.entries.firstOrNull { it.name == platformName } ?: PluginPlatform.PAPER,
                modLoader = ModLoader.entries.firstOrNull { it.name == loaderName } ?: ModLoader.FABRIC,
                minecraftVersion = if (mcVer in MinecraftJavaMapper.supportedMinecraftVersions) mcVer else "1.21.1",
                scriptRuntime = ScriptRuntime.entries.firstOrNull { it.name == scriptName } ?: ScriptRuntime.PYTHON,
                godotPreset = GodotGamePreset.entries.firstOrNull { it.name == godotPresetName } ?: GodotGamePreset.CAR_RACING,
                godotGraphicsTier = GodotGraphicsTier.entries.firstOrNull { it.name == godotTierName } ?: GodotGraphicsTier.BALANCED,
                godotRealismFeatures = realismSet
            )
        } catch (_: Exception) {
            WorkspaceBuildConfig()
        }
    }

    fun saveWorkspaceConfig(config: WorkspaceBuildConfig) {
        val obj = JSONObject().apply {
            put("pluginPlatform", config.pluginPlatform.name)
            put("modLoader", config.modLoader.name)
            put("mcVersion", config.minecraftVersion)
            put("scriptRuntime", config.scriptRuntime.name)
            put("godotPreset", config.godotPreset.name)
            put("godotTier", config.godotGraphicsTier.name)
            val arr = JSONArray()
            config.godotRealismFeatures.forEach { arr.put(it.name) }
            put("godotRealism", arr)
        }
        prefs.edit().putString(KEY_WORKSPACE_CONFIG, obj.toString()).apply()
    }

    private fun serializeProject(p: VortexProject): JSONObject {
        return JSONObject().apply {
            put("id", p.id)
            put("name", p.name)
            put("mode", p.mode.name)
            put("targetTag", p.targetTag)
            put("prompt", p.prompt)
            put("lastUpdated", p.lastUpdated)
            put("status", p.status.name)
            put("statusDetail", p.statusDetail)
            put("repoUrl", p.repoUrl ?: "")
            put("releaseTag", p.releaseTag ?: "")
            put("apkDownloadUrl", p.apkDownloadUrl ?: "")
            put("apkFileName", p.apkFileName ?: "")
            put("apkFileSizeBytes", p.apkFileSizeBytes)
            put("localApkPath", p.localApkPath ?: "")
            put("lastError", p.lastError ?: "")
            put("runId", p.runId ?: -1L)
        }
    }

    private fun deserializeProject(obj: JSONObject): VortexProject {
        val modeName = obj.optString("mode", BuildMode.ANDROID_APP.name)
        val mode = BuildMode.fromPersistedName(modeName)
        val statusName = obj.optString("status", BuildStatus.IDLE.name)
        val status = BuildStatus.entries.firstOrNull { it.name == statusName } ?: BuildStatus.IDLE
        val runIdRaw = obj.optLong("runId", -1L)
        return VortexProject(
            id = obj.optString("id", UUID.randomUUID().toString()),
            name = obj.optString("name", "Untitled"),
            mode = mode,
            targetTag = obj.optString("targetTag", mode.targetTag),
            prompt = obj.optString("prompt", ""),
            lastUpdated = obj.optLong("lastUpdated", System.currentTimeMillis()),
            status = status,
            statusDetail = obj.optString("statusDetail", "Ready"),
            repoUrl = obj.optString("repoUrl").takeIf { !it.isNullOrBlank() },
            releaseTag = obj.optString("releaseTag").takeIf { !it.isNullOrBlank() },
            apkDownloadUrl = obj.optString("apkDownloadUrl").takeIf { !it.isNullOrBlank() },
            apkFileName = obj.optString("apkFileName").takeIf { !it.isNullOrBlank() },
            apkFileSizeBytes = obj.optLong("apkFileSizeBytes", 0L),
            localApkPath = obj.optString("localApkPath").takeIf { !it.isNullOrBlank() },
            lastError = obj.optString("lastError").takeIf { !it.isNullOrBlank() },
            runId = if (runIdRaw > 0) runIdRaw else null
        )
    }

    companion object {
        private const val PREFS_NAME = "vortex_studio_preferences"
        private const val KEY_GEMINI_API = "gemini_api_key"
        private const val KEY_GITHUB_TOKEN = "github_access_token"
        private const val KEY_GITHUB_OWNER = "github_repo_owner"
        private const val KEY_ACTIVE_MODEL = "active_gemini_model"
        private const val KEY_MODEL_PRIORITY_ORDER = "gemini_model_priority_order"
        private const val KEY_FALLBACK_ENABLED = "model_fallback_enabled"
        private const val KEY_AUTO_FIX_ENABLED = "auto_fix_enabled"
        private const val KEY_SFX_ENABLED = "sfx_haptics_enabled"
        private const val KEY_TIMEOUT_MODE = "timeout_mode"
        private const val KEY_PRIMARY_HEX = "gradient_primary_hex"
        private const val KEY_SECONDARY_HEX = "gradient_secondary_hex"
        private const val KEY_PROJECTS = "saved_projects_json"
        private const val KEY_WORKSPACE_CONFIG = "workspace_build_config_json"
    }
}
