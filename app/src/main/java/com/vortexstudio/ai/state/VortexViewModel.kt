package com.vortexstudio.ai.state

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vortexstudio.ai.audio.SfxType
import com.vortexstudio.ai.audio.SoundEffectsManager
import com.vortexstudio.ai.data.ApiResult
import com.vortexstudio.ai.data.ApkDownloadResult
import com.vortexstudio.ai.data.ApkDownloader
import com.vortexstudio.ai.data.NetworkClient
import com.vortexstudio.ai.data.VortexPreferences
import com.vortexstudio.ai.model.ApkDownloadState
import com.vortexstudio.ai.model.BuildMode
import com.vortexstudio.ai.model.BuildStatus
import com.vortexstudio.ai.model.CredentialTestResult
import com.vortexstudio.ai.model.GodotGamePreset
import com.vortexstudio.ai.model.GodotGraphicsTier
import com.vortexstudio.ai.model.GodotRealismPreset
import com.vortexstudio.ai.model.GradientThemeConfig
import com.vortexstudio.ai.model.JavaRuntime
import com.vortexstudio.ai.model.LogEntry
import com.vortexstudio.ai.model.LogFilter
import com.vortexstudio.ai.model.LogLevel
import com.vortexstudio.ai.model.MinecraftJavaMapper
import com.vortexstudio.ai.model.ModLoader
import com.vortexstudio.ai.model.PluginPlatform
import com.vortexstudio.ai.model.ScriptRuntime
import com.vortexstudio.ai.model.TimeoutMode
import com.vortexstudio.ai.model.VortexDefaults
import com.vortexstudio.ai.model.VortexProject
import com.vortexstudio.ai.model.VortexTab
import com.vortexstudio.ai.model.WorkspaceBuildConfig
import com.vortexstudio.ai.model.WorkspaceGroup
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong

data class VortexUiState(
    val selectedTab: VortexTab = VortexTab.BUILD,
    val selectedMode: BuildMode = BuildMode.ANDROID_APP,
    val workspaceConfig: WorkspaceBuildConfig = WorkspaceBuildConfig(),
    val repoNameInput: String = "",
    val promptInput: String = "",
    val editingProjectId: String? = null,
    val isBuilding: Boolean = false,
    val isTestingGemini: Boolean = false,
    val isTestingGitHub: Boolean = false,
    val geminiTestResult: CredentialTestResult? = null,
    val githubTestResult: CredentialTestResult? = null,
    val isDiagnosing: Boolean = false,
    val projects: List<VortexProject> = emptyList(),
    val logs: List<LogEntry> = emptyList(),
    val activeLogFilter: LogFilter = LogFilter.ALL,
    val activeProjectLogFilterId: String? = null,
    val activeModel: String = VortexDefaults.availableModels.first(),
    val modelPriorityOrder: List<String> = VortexDefaults.availableModels,
    val fallbackEnabled: Boolean = true,
    val autoFixEnabled: Boolean = true,
    val sfxEnabled: Boolean = true,
    val timeoutMode: TimeoutMode = TimeoutMode.STANDARD,
    val geminiApiKey: String = "",
    val githubToken: String = "",
    val githubOwner: String = "",
    val gradientTheme: GradientThemeConfig = GradientThemeConfig(),
    val statusBanner: String? = null,
    val buildSuccessBadge: String? = null,
    val apkDownloadState: ApkDownloadState = ApkDownloadState()
)

class VortexViewModel(
    private val appContext: Context,
    private val prefs: VortexPreferences,
    private val sfx: SoundEffectsManager
) : ViewModel() {

    private val networkClient = NetworkClient()
    private val apkDownloader = ApkDownloader(appContext)
    private val logIdSeq = AtomicLong(1L)
    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.US)
    private var downloadJob: Job? = null

    private val _uiState = MutableStateFlow(
        VortexUiState(
            projects = prefs.loadProjects(),
            workspaceConfig = prefs.loadWorkspaceConfig(),
            activeModel = prefs.getActiveModel(),
            modelPriorityOrder = prefs.getModelPriorityOrder(),
            fallbackEnabled = prefs.isFallbackEnabled(),
            autoFixEnabled = prefs.isAutoFixEnabled(),
            sfxEnabled = prefs.isSfxEnabled(),
            timeoutMode = prefs.getTimeoutMode(),
            geminiApiKey = prefs.getGeminiApiKey(),
            githubToken = prefs.getGitHubToken(),
            githubOwner = prefs.getGitHubOwner(),
            gradientTheme = prefs.getGradientTheme()
        )
    )
    val uiState: StateFlow<VortexUiState> = _uiState.asStateFlow()

    init {
        sfx.play(SfxType.APP_LAUNCH)
        addLog(LogLevel.INFO, "BOOT", "Vortex Studio initialized • Model: ${_uiState.value.activeModel}")
        if (_uiState.value.geminiApiKey.isNotBlank()) {
            addLog(LogLevel.OK, "AUTH", "Gemini API key loaded from local storage.")
        } else {
            addLog(LogLevel.WARN, "AUTH", "Gemini API key not configured. Visit Settings.")
        }
        if (_uiState.value.githubToken.isNotBlank()) {
            val ownerLabel = _uiState.value.githubOwner.ifBlank { "owner auto-detect" }
            addLog(LogLevel.OK, "AUTH", "GitHub PAT loaded ($ownerLabel).")
        }
    }

    fun selectTab(tab: VortexTab) {
        if (_uiState.value.selectedTab != tab) {
            sfx.play(SfxType.TAB_SWITCH)
            _uiState.update { it.copy(selectedTab = tab) }
        }
    }

    fun selectWorkspaceGroup(group: WorkspaceGroup) {
        sfx.play(SfxType.BUTTON_TAP)
        val nextMode = when (group) {
            WorkspaceGroup.MINECRAFT_PLUGIN -> BuildMode.PLUGIN
            WorkspaceGroup.MINECRAFT_MOD -> BuildMode.MOD
            WorkspaceGroup.APP_GAME -> {
                val current = _uiState.value.selectedMode
                if (current == BuildMode.GODOT_GAME) BuildMode.GODOT_GAME else BuildMode.ANDROID_APP
            }
            WorkspaceGroup.SCRIPT_AUTOMATION -> BuildMode.SCRIPT
            WorkspaceGroup.MY_EDITION -> BuildMode.MY_EDITION
        }
        _uiState.update { it.copy(selectedMode = nextMode) }
    }

    fun selectMode(mode: BuildMode) {
        sfx.play(SfxType.BUTTON_TAP)
        _uiState.update { it.copy(selectedMode = mode) }
    }

    private fun updateWorkspaceConfig(transform: (WorkspaceBuildConfig) -> WorkspaceBuildConfig) {
        val updated = transform(_uiState.value.workspaceConfig)
        prefs.saveWorkspaceConfig(updated)
        _uiState.update { it.copy(workspaceConfig = updated) }
    }

    fun selectPluginPlatform(platform: PluginPlatform) {
        sfx.play(SfxType.BUTTON_TAP)
        updateWorkspaceConfig { it.copy(pluginPlatform = platform) }
    }

    fun selectModLoader(loader: ModLoader) {
        sfx.play(SfxType.BUTTON_TAP)
        updateWorkspaceConfig { it.copy(modLoader = loader) }
    }

    fun selectJavaRuntime(runtime: JavaRuntime) {
        sfx.play(SfxType.BUTTON_TAP)
        updateWorkspaceConfig { cfg ->
            val nextVersion = MinecraftJavaMapper.coerceVersionForJava(runtime, cfg.minecraftVersion)
            cfg.copy(
                selectedJavaRuntime = runtime,
                minecraftVersion = nextVersion
            )
        }
        val updated = _uiState.value.workspaceConfig
        addLog(
            LogLevel.INFO,
            "TOOLCHAIN",
            "Selected ${updated.selectedJavaRuntime.label} • Gradle ${updated.selectedJavaRuntime.gradleVersion} • MC ${updated.minecraftVersion}"
        )
    }

    fun selectMinecraftVersion(version: String) {
        sfx.play(SfxType.BUTTON_TAP)
        updateWorkspaceConfig { cfg ->
            val inferredRuntime = MinecraftJavaMapper.javaRuntimeForVersion(version)
            val resolved = MinecraftJavaMapper.coerceVersionForJava(inferredRuntime, version)
            cfg.copy(
                selectedJavaRuntime = inferredRuntime,
                minecraftVersion = resolved
            )
        }
    }

    fun toggleUniversalMode() {
        sfx.play(SfxType.BUTTON_TAP)
        updateWorkspaceConfig { it.copy(universalMode = !it.universalMode) }
        val cfg = _uiState.value.workspaceConfig
        if (cfg.universalMode) {
            addLog(LogLevel.INFO, "UNIVERSAL", "Universal Mode ON — multi-version compatibility enabled (1.16.5 – 26.x).")
        } else {
            addLog(LogLevel.INFO, "UNIVERSAL", "Universal Mode OFF — locked to ${cfg.selectedJavaRuntime.label} / MC ${cfg.minecraftVersion}.")
        }
    }

    fun selectScriptRuntime(runtime: ScriptRuntime) {
        sfx.play(SfxType.BUTTON_TAP)
        updateWorkspaceConfig { it.copy(scriptRuntime = runtime) }
    }

    fun selectGodotPreset(preset: GodotGamePreset) {
        sfx.play(SfxType.BUTTON_TAP)
        updateWorkspaceConfig { it.copy(godotGamePreset = preset) }
    }

    fun selectGodotGraphicsTier(tier: GodotGraphicsTier) {
        sfx.play(SfxType.BUTTON_TAP)
        updateWorkspaceConfig { it.copy(godotGraphicsTier = tier) }
    }

    fun toggleGodotRealismPreset(preset: GodotRealismPreset) {
        sfx.play(SfxType.BUTTON_TAP)
        updateWorkspaceConfig { cfg ->
            val next = cfg.godotRealismPresets.toMutableSet()
            if (!next.add(preset)) next.remove(preset)
            cfg.copy(godotRealismPresets = next)
        }
    }

    fun applyStarterPrompt() {
        sfx.play(SfxType.BUTTON_TAP)
        val starter = _uiState.value.workspaceConfig.godotGamePreset.starterPrompt
        _uiState.update { it.copy(promptInput = starter, statusBanner = "Starter prompt applied!") }
    }

    fun updateRepoName(value: String) {
        _uiState.update { it.copy(repoNameInput = value) }
    }

    fun updatePrompt(value: String) {
        _uiState.update { it.copy(promptInput = value) }
    }

    fun clearEditingProject() {
        _uiState.update { it.copy(editingProjectId = null) }
    }

    fun selectActiveModel(model: String) {
        val sanitized = VortexDefaults.sanitizeModel(model)
        prefs.setActiveModel(sanitized)
        sfx.play(SfxType.BUTTON_TAP)
        _uiState.update { it.copy(activeModel = sanitized) }
        addLog(LogLevel.API, "MODEL", "Active Gemini model set to $sanitized")
    }

    fun moveModelOrder(fromIndex: Int, toIndex: Int) {
        val current = _uiState.value.modelPriorityOrder.toMutableList()
        if (fromIndex !in current.indices || toIndex !in current.indices) return
        val item = current.removeAt(fromIndex)
        current.add(toIndex, item)
        prefs.setModelPriorityOrder(current)
        sfx.play(SfxType.BUTTON_TAP)
        _uiState.update { it.copy(modelPriorityOrder = current) }
    }

    fun resetModelOrder() {
        val defaults = VortexDefaults.availableModels
        prefs.setModelPriorityOrder(defaults)
        sfx.play(SfxType.BUTTON_TAP)
        _uiState.update { it.copy(modelPriorityOrder = defaults, statusBanner = "Model fallback order reset.") }
    }

    fun toggleFallback() {
        val next = !_uiState.value.fallbackEnabled
        prefs.setFallbackEnabled(next)
        sfx.play(SfxType.BUTTON_TAP)
        _uiState.update { it.copy(fallbackEnabled = next) }
        addLog(LogLevel.INFO, "FALLBACK", if (next) "Auto-fallback enabled." else "Auto-fallback disabled.")
    }

    fun toggleAutoFix() {
        val next = !_uiState.value.autoFixEnabled
        prefs.setAutoFixEnabled(next)
        sfx.play(SfxType.BUTTON_TAP)
        _uiState.update { it.copy(autoFixEnabled = next) }
    }

    fun toggleSfx() {
        val next = !_uiState.value.sfxEnabled
        prefs.setSfxEnabled(next)
        sfx.setUiSoundOptIn(next)
        _uiState.update { it.copy(sfxEnabled = next) }
        if (next) sfx.play(SfxType.BUTTON_TAP, force = true)
    }

    fun previewSfx(type: SfxType) {
        sfx.play(type, force = true)
    }

    fun selectTimeoutMode(mode: TimeoutMode) {
        prefs.setTimeoutMode(mode)
        sfx.play(SfxType.BUTTON_TAP)
        _uiState.update { it.copy(timeoutMode = mode) }
    }

    fun cycleTimeoutMode() {
        val entries = TimeoutMode.entries
        val idx = entries.indexOf(_uiState.value.timeoutMode)
        val next = entries[(idx + 1) % entries.size]
        selectTimeoutMode(next)
    }

    fun applyGradientTheme(primaryHex: String, secondaryHex: String) {
        if (!VortexDefaults.isValidHex(primaryHex) || !VortexDefaults.isValidHex(secondaryHex)) {
            _uiState.update { it.copy(statusBanner = "Use valid hex colors like #00D4FF") }
            return
        }
        val normalizedPrimary = VortexDefaults.normalizeHex(primaryHex)
        val normalizedSecondary = VortexDefaults.normalizeHex(secondaryHex)
        prefs.setGradientTheme(normalizedPrimary, normalizedSecondary)
        sfx.play(SfxType.BUTTON_TAP)
        _uiState.update {
            it.copy(
                gradientTheme = GradientThemeConfig(normalizedPrimary, normalizedSecondary),
                statusBanner = "Theme updated!"
            )
        }
    }

    fun saveCredentials(geminiKey: String, githubToken: String, githubOwner: String) {
        val trimmedGemini = geminiKey.trim()
        val trimmedGitHub = githubToken.trim()
        val trimmedOwner = githubOwner.trim().removePrefix("@")

        val previous = _uiState.value
        val geminiChanged = trimmedGemini != previous.geminiApiKey
        val githubChanged = trimmedGitHub != previous.githubToken

        val persisted = prefs.saveCredentials(trimmedGemini, trimmedGitHub, trimmedOwner)
        if (persisted) {
            sfx.play(SfxType.BUILD_SUCCESS)
            _uiState.update {
                it.copy(
                    geminiApiKey = trimmedGemini,
                    githubToken = trimmedGitHub,
                    githubOwner = trimmedOwner,
                    geminiTestResult = if (geminiChanged) null else it.geminiTestResult,
                    githubTestResult = if (githubChanged) null else it.githubTestResult,
                    statusBanner = "Credentials trimmed & saved reliably."
                )
            }
            addLog(LogLevel.OK, "AUTH", "Credentials saved (Gemini len=${trimmedGemini.length}, GitHub len=${trimmedGitHub.length}, Owner=${trimmedOwner.ifBlank { "auto" }})")
        } else {
            sfx.play(SfxType.WARNING_ERROR)
            _uiState.update { it.copy(statusBanner = "Failed to persist credentials to storage.") }
            addLog(LogLevel.ERR, "AUTH", "SharedPreferences commit() returned false.")
        }
    }

    fun testGemini(candidateKey: String) {
        val trimmedKey = candidateKey.trim()
        val activeModel = _uiState.value.activeModel
        if (_uiState.value.isTestingGemini) return

        sfx.play(SfxType.BUTTON_TAP)
        _uiState.update { it.copy(isTestingGemini = true, geminiTestResult = null) }
        addLog(LogLevel.API, "GEMINI", "Testing API key against $activeModel...")

        viewModelScope.launch {
            val result = networkClient.testGeminiConnection(trimmedKey, activeModel)
            val badge = CredentialTestResult(
                ok = result.ok,
                statusCode = result.statusCode,
                message = result.message,
                latencyMs = result.latencyMs,
                testedAtMs = System.currentTimeMillis()
            )
            if (result.ok) {
                sfx.play(SfxType.BUILD_SUCCESS)
                addLog(LogLevel.OK, "GEMINI", "${result.message} (${result.latencyMs}ms)")
            } else {
                sfx.play(SfxType.WARNING_ERROR)
                addLog(LogLevel.ERR, "GEMINI", "HTTP ${result.statusCode}: ${result.message}")
            }
            _uiState.update {
                it.copy(
                    isTestingGemini = false,
                    geminiTestResult = badge
                )
            }
        }
    }

    fun testGitHub(candidateToken: String) {
        val trimmedToken = candidateToken.trim()
        if (_uiState.value.isTestingGitHub) return

        sfx.play(SfxType.BUTTON_TAP)
        _uiState.update { it.copy(isTestingGitHub = true, githubTestResult = null) }
        addLog(LogLevel.API, "GITHUB", "Testing GitHub Personal Access Token...")

        viewModelScope.launch {
            val result = networkClient.testGitHubConnection(trimmedToken)
            val badge = CredentialTestResult(
                ok = result.ok,
                statusCode = result.statusCode,
                message = result.message,
                latencyMs = result.latencyMs,
                githubLogin = result.githubLogin,
                testedAtMs = System.currentTimeMillis()
            )
            if (result.ok) {
                sfx.play(SfxType.BUILD_SUCCESS)
                addLog(LogLevel.OK, "GITHUB", "${result.message} (${result.latencyMs}ms)")
                val autoOwner = _uiState.value.githubOwner.ifBlank { result.githubLogin.orEmpty() }
                if (autoOwner.isNotBlank() && _uiState.value.githubOwner.isBlank()) {
                    prefs.setGitHubOwner(autoOwner)
                }
                _uiState.update {
                    it.copy(
                        isTestingGitHub = false,
                        githubTestResult = badge,
                        githubOwner = autoOwner
                    )
                }
            } else {
                sfx.play(SfxType.WARNING_ERROR)
                addLog(LogLevel.ERR, "GITHUB", "HTTP ${result.statusCode}: ${result.message}")
                _uiState.update {
                    it.copy(
                        isTestingGitHub = false,
                        githubTestResult = badge
                    )
                }
            }
        }
    }

    fun startBuild() {
        val state = _uiState.value
        if (state.isBuilding) return

        val repoName = state.repoNameInput.trim()
        val promptText = state.promptInput.trim()
        if (repoName.isBlank()) {
            notify("Enter a repository/project name first.")
            sfx.play(SfxType.WARNING_ERROR)
            return
        }
        if (promptText.isBlank()) {
            notify("Describe what you want Vortex Studio to build.")
            sfx.play(SfxType.WARNING_ERROR)
            return
        }
        if (state.geminiApiKey.isBlank()) {
            notify("Add your Gemini API key in Settings first.")
            sfx.play(SfxType.WARNING_ERROR)
            selectTab(VortexTab.SETTINGS)
            return
        }

        val targetSummary = buildTargetSummary(state.selectedMode, state.workspaceConfig)
        val projectId = state.editingProjectId ?: UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        val existing = state.projects.firstOrNull { it.id == projectId }
        val project = VortexProject(
            id = projectId,
            name = repoName,
            repoName = repoName,
            repoFullName = existing?.repoFullName.orEmpty(),
            mode = state.selectedMode,
            prompt = promptText,
            status = BuildStatus.GENERATING,
            createdAt = existing?.createdAt ?: now,
            updatedAt = now,
            modelUsed = state.activeModel,
            targetSummary = targetSummary,
            htmlUrl = existing?.htmlUrl.orEmpty()
        )

        val nextProjects = listOf(project) + state.projects.filterNot { it.id == projectId }
        prefs.saveProjects(nextProjects)

        sfx.play(SfxType.BUILD_START)
        _uiState.update {
            it.copy(
                isBuilding = true,
                projects = nextProjects,
                activeProjectLogFilterId = projectId,
                selectedTab = VortexTab.LIVE,
                buildSuccessBadge = null
            )
        }

        addLog(LogLevel.BUILD, "FORGE", "Starting ${state.selectedMode.label} build for '$repoName' ($targetSummary)", projectId)

        viewModelScope.launch {
            val apiResult = networkClient.geminiClient.generateWithFallback(
                apiKey = state.geminiApiKey,
                startingModel = state.activeModel,
                autoFallbackEnabled = state.fallbackEnabled,
                mode = state.selectedMode,
                repoName = repoName,
                prompt = promptText,
                workspaceConfig = state.workspaceConfig,
                modelPriorityOrder = state.modelPriorityOrder,
                timeoutOverrideSeconds = state.timeoutMode.seconds,
                onAttemptStart = { model, timeoutSec, idx, total ->
                    addLog(LogLevel.API, "GEMINI", "Attempt $idx/$total with $model (timeout ${timeoutSec}s)", projectId)
                },
                onModelFailed = { model, code, reason ->
                    addLog(LogLevel.WARN, "GEMINI", "$model failed (HTTP $code): $reason", projectId)
                },
                onModelSwitch = { from, to, reason ->
                    addLog(LogLevel.INFO, "FALLBACK", "Switching $from -> $to ($reason)", projectId)
                }
            )

            when (apiResult) {
                is ApiResult.Failure -> {
                    sfx.play(SfxType.WARNING_ERROR)
                    addLog(LogLevel.ERR, "FORGE", "Generation failed: ${apiResult.message}", projectId)
                    updateProject(projectId) {
                        it.copy(
                            status = BuildStatus.FAILED,
                            updatedAt = System.currentTimeMillis(),
                            errorSummary = apiResult.message
                        )
                    }
                    _uiState.update { it.copy(isBuilding = false, statusBanner = "Build failed: ${apiResult.message}") }
                }
                is ApiResult.Success -> {
                    addLog(LogLevel.OK, "GEMINI", "Generated response via ${apiResult.modelUsed} in ${apiResult.latencyMs}ms", projectId)
                    val plan = networkClient.parseBuildPlan(apiResult.content)
                    if (plan == null || plan.files.isEmpty()) {
                        val err = "AI output did not contain a valid JSON files array."
                        addLog(LogLevel.ERR, "PARSE", err, projectId)
                        sfx.play(SfxType.WARNING_ERROR)
                        updateProject(projectId) {
                            it.copy(
                                status = BuildStatus.FAILED,
                                modelUsed = apiResult.modelUsed,
                                fallbackSwitches = apiResult.fallbackSwitches,
                                updatedAt = System.currentTimeMillis(),
                                errorSummary = err
                            )
                        }
                        _uiState.update { it.copy(isBuilding = false, statusBanner = err) }
                        return@launch
                    }

                    addLog(LogLevel.INFO, "PLAN", "${plan.summary} (${plan.files.size} files)", projectId)

                    if (_uiState.value.githubToken.isBlank()) {
                        sfx.play(SfxType.BUILD_SUCCESS)
                        addLog(LogLevel.WARN, "GITHUB", "No GitHub PAT set — skipping push. Configure PAT in Settings to push & run CI.", projectId)
                        updateProject(projectId) {
                            it.copy(
                                status = BuildStatus.SUCCESS,
                                modelUsed = apiResult.modelUsed,
                                fallbackSwitches = apiResult.fallbackSwitches,
                                filesCommitted = plan.files.size,
                                updatedAt = System.currentTimeMillis()
                            )
                        }
                        _uiState.update {
                            it.copy(
                                isBuilding = false,
                                editingProjectId = null,
                                buildSuccessBadge = "Generated ${plan.files.size} files",
                                statusBanner = "Generated ${plan.files.size} files (add GitHub PAT to push)."
                            )
                        }
                        return@launch
                    }

                    updateProject(projectId) { it.copy(status = BuildStatus.PUSHING, modelUsed = apiResult.modelUsed) }
                    addLog(LogLevel.BUILD, "GITHUB", "Pushing ${plan.files.size} files to GitHub ($repoName)...", projectId)

                    val pushResult = networkClient.pushProjectToGitHub(
                        token = _uiState.value.githubToken,
                        owner = _uiState.value.githubOwner,
                        repoName = repoName,
                        mode = state.selectedMode,
                        workspaceConfig = state.workspaceConfig,
                        files = plan.files,
                        commitMessage = "feat: forge $repoName ($targetSummary) via Vortex Studio"
                    )

                    if (pushResult.ok) {
                        sfx.play(SfxType.BUILD_SUCCESS)
                        addLog(LogLevel.OK, "GITHUB", pushResult.message, projectId)
                        updateProject(projectId) {
                            it.copy(
                                status = BuildStatus.SUCCESS,
                                repoFullName = pushResult.repoFullName,
                                htmlUrl = pushResult.htmlUrl,
                                filesCommitted = pushResult.filesCommitted,
                                fallbackSwitches = apiResult.fallbackSwitches,
                                updatedAt = System.currentTimeMillis(),
                                errorSummary = ""
                            )
                        }
                        _uiState.update {
                            it.copy(
                                isBuilding = false,
                                editingProjectId = null,
                                buildSuccessBadge = "Pushed ${pushResult.filesCommitted} files",
                                statusBanner = "Successfully pushed to ${pushResult.repoFullName}!"
                            )
                        }
                    } else {
                        sfx.play(SfxType.WARNING_ERROR)
                        addLog(LogLevel.ERR, "GITHUB", pushResult.message, projectId)
                        updateProject(projectId) {
                            it.copy(
                                status = BuildStatus.FAILED,
                                repoFullName = pushResult.repoFullName,
                                htmlUrl = pushResult.htmlUrl,
                                errorSummary = pushResult.message,
                                updatedAt = System.currentTimeMillis()
                            )
                        }
                        _uiState.update { it.copy(isBuilding = false, statusBanner = pushResult.message) }
                    }
                }
            }
        }
    }

    private fun buildTargetSummary(mode: BuildMode, config: WorkspaceBuildConfig): String {
        return when (mode) {
            BuildMode.PLUGIN -> if (config.universalMode) {
                "${config.pluginPlatform.label} • Universal (All Versions)"
            } else {
                "${config.pluginPlatform.label} • MC ${config.minecraftVersion} (${config.selectedJavaRuntime.label})"
            }
            BuildMode.MOD -> if (config.universalMode) {
                "${config.modLoader.label} • Universal (All Versions)"
            } else {
                "${config.modLoader.label} • MC ${config.minecraftVersion} (${config.selectedJavaRuntime.label})"
            }
            BuildMode.GODOT_GAME -> "Godot 4 • ${config.godotGamePreset.label} (${config.godotGraphicsTier.label})"
            BuildMode.SCRIPT -> "Script • ${config.scriptRuntime.label}"
            BuildMode.ANDROID_APP -> "Android App • APK"
            BuildMode.MY_EDITION -> "My Edition • Launcher APK"
        }
    }

    private fun updateProject(id: String, transform: (VortexProject) -> VortexProject) {
        val updatedList = _uiState.value.projects.map { if (it.id == id) transform(it) else it }
        prefs.saveProjects(updatedList)
        _uiState.update { it.copy(projects = updatedList) }
    }

    fun openProjectInBuild(project: VortexProject) {
        sfx.play(SfxType.BUTTON_TAP)
        _uiState.update {
            it.copy(
                selectedMode = project.mode,
                repoNameInput = project.repoName,
                promptInput = project.prompt,
                editingProjectId = project.id,
                selectedTab = VortexTab.BUILD
            )
        }
    }

    fun rebuildProject(project: VortexProject) {
        openProjectInBuild(project)
        startBuild()
    }

    fun deleteProject(projectId: String) {
        sfx.play(SfxType.BUTTON_TAP)
        val updated = _uiState.value.projects.filterNot { it.id == projectId }
        prefs.saveProjects(updated)
        _uiState.update { it.copy(projects = updated, statusBanner = "Project removed.") }
    }

    fun viewProjectLogs(project: VortexProject) {
        sfx.play(SfxType.BUTTON_TAP)
        _uiState.update {
            it.copy(
                activeProjectLogFilterId = project.id,
                activeLogFilter = LogFilter.ALL,
                selectedTab = VortexTab.LIVE
            )
        }
    }

    fun setLogFilter(filter: LogFilter) {
        sfx.play(SfxType.BUTTON_TAP)
        _uiState.update { it.copy(activeLogFilter = filter) }
    }

    fun clearProjectLogFilter() {
        _uiState.update { it.copy(activeProjectLogFilterId = null) }
    }

    fun clearLogs() {
        sfx.play(SfxType.BUTTON_TAP)
        _uiState.update { it.copy(logs = emptyList()) }
    }

    fun runDiagnostics() {
        if (_uiState.value.isDiagnosing) return
        sfx.play(SfxType.BUTTON_TAP)
        _uiState.update { it.copy(isDiagnosing = true) }
        addLog(LogLevel.INFO, "DIAG", "Running full API & toolchain diagnostics...")
        viewModelScope.launch {
            val state = _uiState.value
            val gRes = networkClient.testGeminiConnection(state.geminiApiKey, state.activeModel)
            val ghRes = networkClient.testGitHubConnection(state.githubToken)
            addLog(if (gRes.ok) LogLevel.OK else LogLevel.ERR, "DIAG", "Gemini: ${gRes.message} (HTTP ${gRes.statusCode}, ${gRes.latencyMs}ms)")
            addLog(if (ghRes.ok) LogLevel.OK else LogLevel.ERR, "DIAG", "GitHub: ${ghRes.message} (HTTP ${ghRes.statusCode}, ${ghRes.latencyMs}ms)")
            val cfg = state.workspaceConfig
            val tc = MinecraftJavaMapper.resolveToolchain(cfg.minecraftVersion, cfg.selectedJavaRuntime, cfg.universalMode)
            addLog(LogLevel.INFO, "DIAG", "MC Toolchain: ${tc.compatibilityNote}")
            _uiState.update {
                it.copy(
                    isDiagnosing = false,
                    geminiTestResult = CredentialTestResult(gRes.ok, gRes.statusCode, gRes.message, gRes.latencyMs),
                    githubTestResult = CredentialTestResult(ghRes.ok, ghRes.statusCode, ghRes.message, ghRes.latencyMs, ghRes.githubLogin),
                    statusBanner = "Diagnostics finished."
                )
            }
        }
    }

    fun resolveFullRepo(project: VortexProject): String {
        if (project.repoFullName.contains("/")) return project.repoFullName
        val owner = _uiState.value.githubOwner.trim().removePrefix("@")
        return if (owner.isNotBlank()) "$owner/${project.repoName}" else project.repoName
    }

    fun getCachedApk(repoName: String): File? = apkDownloader.getCachedApkForRepo(repoName)

    fun getPartialBytes(repoName: String): Long = apkDownloader.getPartialBytes(repoName)

    fun downloadApk(project: VortexProject, resetPartial: Boolean) {
        val fullRepo = resolveFullRepo(project)
        val parts = fullRepo.split("/")
        if (parts.size != 2) {
            notify("Set your GitHub owner in Settings to download release APKs.")
            return
        }
        downloadJob?.cancel()
        downloadJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    apkDownloadState = ApkDownloadState(
                        isDownloading = true,
                        projectId = project.id,
                        repoName = project.repoName,
                        statusMessage = "Connecting to GitHub Releases..."
                    )
                )
            }
            val result = apkDownloader.downloadLatestReleaseApk(
                owner = parts[0],
                repo = parts[1],
                githubToken = _uiState.value.githubToken,
                resetPartial = resetPartial,
                onProgress = { progress ->
                    _uiState.update {
                        it.copy(
                            apkDownloadState = ApkDownloadState(
                                isDownloading = true,
                                projectId = project.id,
                                repoName = project.repoName,
                                fileName = progress.fileName,
                                bytesDownloaded = progress.bytesDownloaded,
                                totalBytes = progress.totalBytes,
                                attempt = progress.attempt,
                                maxAttempts = progress.maxAttempts,
                                isResuming = progress.isResuming,
                                statusMessage = progress.statusMessage
                            )
                        )
                    }
                }
            )
            when (result) {
                is ApkDownloadResult.Success -> {
                    sfx.play(SfxType.BUILD_SUCCESS)
                    _uiState.update {
                        it.copy(
                            apkDownloadState = it.apkDownloadState.copy(
                                isDownloading = false,
                                statusMessage = "Downloaded ${result.file.name}",
                                completedFile = result.file.absolutePath,
                                releaseTag = result.releaseTag
                            ),
                            statusBanner = "APK ready to install!"
                        )
                    }
                }
                is ApkDownloadResult.Failure -> {
                    sfx.play(SfxType.WARNING_ERROR)
                    _uiState.update {
                        it.copy(
                            apkDownloadState = it.apkDownloadState.copy(
                                isDownloading = false,
                                errorMessage = result.message
                            ),
                            statusBanner = result.message
                        )
                    }
                }
            }
        }
    }

    fun pauseDownload() {
        apkDownloader.cancel()
        downloadJob?.cancel()
        _uiState.update {
            it.copy(
                apkDownloadState = it.apkDownloadState.copy(
                    isDownloading = false,
                    statusMessage = "Download paused"
                )
            )
        }
    }

    fun dismissDownload() {
        _uiState.update { it.copy(apkDownloadState = ApkDownloadState()) }
    }

    fun installApk(file: File) {
        try {
            val uri: Uri = FileProvider.getUriForFile(
                appContext,
                "${appContext.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    putExtra(Intent.EXTRA_NOT_UNKNOWN_SOURCE, true)
                }
            }
            appContext.startActivity(intent)
        } catch (e: Exception) {
            notify("Could not launch APK installer: ${e.message}")
        }
    }

    fun formatBytes(bytes: Long): String {
        if (bytes < 0L) return "--"
        if (bytes < 1024L) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
        val mb = kb / 1024.0
        return String.format(Locale.US, "%.2f MB", mb)
    }

    fun notify(message: String) {
        _uiState.update { it.copy(statusBanner = message) }
    }

    fun clearBanner() {
        _uiState.update { it.copy(statusBanner = null) }
    }

    private fun addLog(level: LogLevel, tag: String, message: String, projectId: String? = null) {
        val entry = LogEntry(
            id = logIdSeq.getAndIncrement(),
            timestamp = timeFormat.format(Date()),
            level = level,
            tag = tag,
            message = message,
            projectId = projectId
        )
        _uiState.update {
            val nextLogs = (it.logs + entry).takeLast(400)
            it.copy(logs = nextLogs)
        }
    }
}
