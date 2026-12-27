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
        val safePrimary = if (VortexDefaults.isValidHex(primaryHex)) VortexDefaults.normalizeHex(primaryHex) else "#00D4FF"
        val safeSecondary = if (VortexDefaults.isValidHex(secondaryHex)) VortexDefaults.normalizeHex(secondaryHex) else "#9D4EDD"
        prefs.edit()
            .putString(KEY_PRIMARY_HEX, safePrimary)
            .putString(KEY_SECONDARY_HEX, safeSecondary)
            .apply()
    }

    fun loadWorkspaceConfig(): WorkspaceBuildConfig {
        val raw = prefs.getString(KEY_WORKSPACE_CONFIG, null)
        if (raw.isNullOrBlank()) return WorkspaceBuildConfig()
        return try {
            val obj = JSONObject(raw)
            val platformName = obj.optString("pluginPlatform", PluginPlatform.PAPER.name)
            val loaderName = obj.optString("modLoader", ModLoader.FABRIC.name)
            val storedVersion = obj.optString("minecraftVersion", "1.21.4").trim()
            val storedJava = JavaRuntime.fromPersistedName(obj.optString("selectedJavaRuntime", ""))
            val resolvedJava = storedJava ?: MinecraftJavaMapper.javaRuntimeForVersion(storedVersion)
            val coercedVersion = MinecraftJavaMapper.coerceVersionForJava(resolvedJava, storedVersion)
            val universalMode = obj.optBoolean("universalMode", false)
            val runtimeName = obj.optString("scriptRuntime", ScriptRuntime.PYTHON.name)
            val presetName = obj.optString("godotGamePreset", GodotGamePreset.CAR_RACING.name)
            val tierName = obj.optString("godotGraphicsTier", GodotGraphicsTier.BALANCED.name)

            val realismSet = mutableSetOf<GodotRealismPreset>()
            val realismArr = obj.optJSONArray("godotRealismPresets")
            if (realismArr != null) {
                for (i in 0 until realismArr.length()) {
                    val entryName = realismArr.optString(i)
                    GodotRealismPreset.entries.firstOrNull { it.name == entryName }?.let { realismSet.add(it) }
                }
            } else {
                realismSet.add(GodotRealismPreset.DYNAMIC_LIGHTING)
                realismSet.add(GodotRealismPreset.PBR_MATERIALS)
                realismSet.add(GodotRealismPreset.SOFT_SHADOWS)
            }

            WorkspaceBuildConfig(
                pluginPlatform = PluginPlatform.entries.firstOrNull { it.name == platformName } ?: PluginPlatform.PAPER,
                modLoader = ModLoader.entries.firstOrNull { it.name == loaderName } ?: ModLoader.FABRIC,
                selectedJavaRuntime = resolvedJava,
                minecraftVersion = coercedVersion,
                universalMode = universalMode,
                scriptRuntime = ScriptRuntime.entries.firstOrNull { it.name == runtimeName } ?: ScriptRuntime.PYTHON,
                godotGamePreset = GodotGamePreset.entries.firstOrNull { it.name == presetName } ?: GodotGamePreset.CAR_RACING,
                godotGraphicsTier = GodotGraphicsTier.entries.firstOrNull { it.name == tierName } ?: GodotGraphicsTier.BALANCED,
                godotRealismPresets = realismSet
            )
        } catch (_: Exception) {
            WorkspaceBuildConfig()
        }
    }

    fun saveWorkspaceConfig(config: WorkspaceBuildConfig) {
        val realismArr = JSONArray()
        config.godotRealismPresets.forEach { realismArr.put(it.name) }

        val obj = JSONObject().apply {
            put("pluginPlatform", config.pluginPlatform.name)
            put("modLoader", config.modLoader.name)
            put("selectedJavaRuntime", config.selectedJavaRuntime.name)
            put("minecraftVersion", config.minecraftVersion)
            put("universalMode", config.universalMode)
            put("scriptRuntime", config.scriptRuntime.name)
            put("godotGamePreset", config.godotGamePreset.name)
            put("godotGraphicsTier", config.godotGraphicsTier.name)
            put("godotRealismPresets", realismArr)
        }
        prefs.edit().putString(KEY_WORKSPACE_CONFIG, obj.toString()).apply()
    }

    fun loadProjects(): List<VortexProject> {
        val raw = prefs.getString(KEY_PROJECTS, null)
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val mode = BuildMode.fromPersistedName(obj.optString("mode"))
                    val status = BuildStatus.entries.firstOrNull { it.name == obj.optString("status") } ?: BuildStatus.QUEUED
                    val runId = if (obj.has("workflowRunId") && !obj.isNull("workflowRunId")) {
                        obj.optLong("workflowRunId").takeIf { it > 0L }
                    } else null

                    add(
                        VortexProject(
                            id = obj.optString("id"),
                            name = obj.optString("name"),
                            repoName = obj.optString("repoName"),
                            repoFullName = obj.optString("repoFullName"),
                            mode = mode,
                            prompt = obj.optString("prompt"),
                            status = status,
                            createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                            updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
                            modelUsed = obj.optString("modelUsed"),
                            targetSummary = obj.optString("targetSummary"),
                            htmlUrl = obj.optString("htmlUrl"),
                            workflowRunId = runId,
                            workflowUrl = obj.optString("workflowUrl"),
                            releaseTag = obj.optString("releaseTag"),
                            errorSummary = obj.optString("errorSummary"),
                            filesCommitted = obj.optInt("filesCommitted", 0),
                            fallbackSwitches = obj.optInt("fallbackSwitches", 0)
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
                put("repoFullName", project.repoFullName)
                put("mode", project.mode.name)
                put("prompt", project.prompt)
                put("status", project.status.name)
                put("createdAt", project.createdAt)
                put("updatedAt", project.updatedAt)
                put("modelUsed", project.modelUsed)
                put("targetSummary", project.targetSummary)
                put("htmlUrl", project.htmlUrl)
                if (project.workflowRunId != null) {
                    put("workflowRunId", project.workflowRunId)
                } else {
                    put("workflowRunId", JSONObject.NULL)
                }
                put("workflowUrl", project.workflowUrl)
                put("releaseTag", project.releaseTag)
                put("errorSummary", project.errorSummary)
                put("filesCommitted", project.filesCommitted)
                put("fallbackSwitches", project.fallbackSwitches)
            }
            arr.put(obj)
        }
        prefs.edit().putString(KEY_PROJECTS, arr.toString()).apply()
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
        private const val KEY_PRIMARY_HEX = "gradient_primary_hex"
        private const val KEY_SECONDARY_HEX = "gradient_secondary_hex"
        private const val KEY_WORKSPACE_CONFIG = "workspace_build_config"
        private const val KEY_PROJECTS = "vortex_projects"
    }
}
