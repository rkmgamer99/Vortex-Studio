package com.vortexstudio.ai.data

import android.content.Context
import android.content.SharedPreferences
import com.vortexstudio.ai.model.BuildMode
import com.vortexstudio.ai.model.BuildStatus
import com.vortexstudio.ai.model.GradientThemeConfig
import com.vortexstudio.ai.model.TimeoutMode
import com.vortexstudio.ai.model.VortexDefaults
import com.vortexstudio.ai.model.VortexProject
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

class VortexPreferences(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getGeminiApiKey(): String = prefs.getString(KEY_GEMINI_API, "").orEmpty()

    fun setGeminiApiKey(key: String) {
        prefs.edit().putString(KEY_GEMINI_API, key.trim()).apply()
    }

    fun getGitHubToken(): String = prefs.getString(KEY_GITHUB_TOKEN, "").orEmpty()

    fun setGitHubToken(token: String) {
        prefs.edit().putString(KEY_GITHUB_TOKEN, token.trim()).apply()
    }

    fun getActiveModel(): String =
        prefs.getString(KEY_ACTIVE_MODEL, VortexDefaults.availableModels.first())
            ?: VortexDefaults.availableModels.first()

    fun setActiveModel(model: String) {
        prefs.edit().putString(KEY_ACTIVE_MODEL, model).apply()
    }

    fun getFallbackModel(): String =
        prefs.getString(KEY_FALLBACK_MODEL, "gemini-2.0-flash") ?: "gemini-2.0-flash"

    fun setFallbackModel(model: String) {
        prefs.edit().putString(KEY_FALLBACK_MODEL, model).apply()
    }

    fun isFallbackEnabled(): Boolean = prefs.getBoolean(KEY_FALLBACK_ENABLED, true)

    fun setFallbackEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_FALLBACK_ENABLED, enabled).apply()
    }

    fun getTimeoutMode(): TimeoutMode {
        val name = prefs.getString(KEY_TIMEOUT_MODE, TimeoutMode.BALANCED.name)
        return TimeoutMode.entries.firstOrNull { it.name == name } ?: TimeoutMode.BALANCED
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
        val initialized = prefs.getBoolean(KEY_PROJECTS_INITIALIZED, false)
        val raw = prefs.getString(KEY_PROJECTS_JSON, null)
        if (!initialized || raw.isNullOrBlank()) {
            val seeds = defaultSeedProjects()
            saveProjects(seeds)
            prefs.edit().putBoolean(KEY_PROJECTS_INITIALIZED, true).apply()
            return seeds
        }
        return try {
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val mode = BuildMode.entries.firstOrNull { it.name == obj.optString("mode") }
                        ?: BuildMode.APP_GAME
                    val status = BuildStatus.entries.firstOrNull { it.name == obj.optString("status") }
                        ?: BuildStatus.DRAFT
                    add(
                        VortexProject(
                            id = obj.optString("id", UUID.randomUUID().toString()),
                            repoName = obj.optString("repoName", "untitled-project"),
                            mode = mode,
                            prompt = obj.optString("prompt", ""),
                            status = status,
                            updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
                            lastSummary = obj.optString("lastSummary", ""),
                            lastError = obj.optString("lastError", ""),
                            lastModel = obj.optString("lastModel", "gemini-2.5-flash")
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
            val obj = JSONObject()
                .put("id", p.id)
                .put("repoName", p.repoName)
                .put("mode", p.mode.name)
                .put("prompt", p.prompt)
                .put("status", p.status.name)
                .put("updatedAt", p.updatedAt)
                .put("lastSummary", p.lastSummary)
                .put("lastError", p.lastError)
                .put("lastModel", p.lastModel)
            arr.put(obj)
        }
        prefs.edit()
            .putString(KEY_PROJECTS_JSON, arr.toString())
            .putBoolean(KEY_PROJECTS_INITIALIZED, true)
            .apply()
    }

    private fun defaultSeedProjects(): List<VortexProject> {
        val now = System.currentTimeMillis()
        return listOf(
            VortexProject(
                id = "seed-sky-enchants",
                repoName = "sky-enchants-plugin",
                mode = BuildMode.PLUGIN,
                prompt = "Paper 1.21 custom enchantments plugin with GUI anvil combiner, particle trails, and YAML cooldown balancing.",
                status = BuildStatus.READY,
                updatedAt = now - 3_600_000L * 4,
                lastSummary = "Blueprint verified for Paper 1.21 (Java 21). Zero API conflicts detected.",
                lastModel = "gemini-2.5-flash"
            ),
            VortexProject(
                id = "seed-neon-drift",
                repoName = "neon-drift-mobile",
                mode = BuildMode.APP_GAME,
                prompt = "Lightweight 60fps arcade drift game built with Jetpack Compose Canvas, touch steering, score combos, and low-end GPU optimization.",
                status = BuildStatus.DRAFT,
                updatedAt = now - 3_600_000L * 18,
                lastSummary = "Draft saved. Add your Gemini API key in Settings and launch a build plan.",
                lastModel = "gemini-2.5-flash"
            ),
            VortexProject(
                id = "seed-fabric-ore",
                repoName = "vortex-ore-vision",
                mode = BuildMode.MOD,
                prompt = "Fabric 1.21.1 client utility mod adding balanced ore scanner pulses, keybind toggle, and minimal HUD overlay.",
                status = BuildStatus.FAILED,
                updatedAt = now - 3_600_000L * 32,
                lastSummary = "Previous build stopped on missing API credentials.",
                lastError = "AUTH_MISSING: Configure Gemini API Key in Settings before running build generation.",
                lastModel = "gemini-2.0-flash"
            )
        )
    }

    companion object {
        private const val PREFS_NAME = "vortex_studio_secure_prefs"
        private const val KEY_GEMINI_API = "gemini_api_key"
        private const val KEY_GITHUB_TOKEN = "github_token"
        private const val KEY_ACTIVE_MODEL = "active_model"
        private const val KEY_FALLBACK_MODEL = "fallback_model"
        private const val KEY_FALLBACK_ENABLED = "fallback_enabled"
        private const val KEY_TIMEOUT_MODE = "timeout_mode"
        private const val KEY_PRIMARY_HEX = "gradient_primary_hex"
        private const val KEY_SECONDARY_HEX = "gradient_secondary_hex"
        private const val KEY_PROJECTS_JSON = "projects_json"
        private const val KEY_PROJECTS_INITIALIZED = "projects_initialized"
    }
}
