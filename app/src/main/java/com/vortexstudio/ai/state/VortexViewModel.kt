package com.vortexstudio.ai.state

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vortexstudio.ai.audio.SfxType
import com.vortexstudio.ai.audio.SoundEffectsManager
import com.vortexstudio.ai.data.ApiResult
import com.vortexstudio.ai.data.ApkDownloadResult
import com.vortexstudio.ai.data.ApkDownloader
import com.vortexstudio.ai.data.GeneratedFileSpec
import com.vortexstudio.ai.data.NetworkClient
import com.vortexstudio.ai.data.ProjectTemplateGenerator
import com.vortexstudio.ai.data.VortexPreferences
import com.vortexstudio.ai.model.ApkDownloadState
import com.vortexstudio.ai.model.BuildMode
import com.vortexstudio.ai.model.BuildStatus
import com.vortexstudio.ai.model.GodotGamePreset
import com.vortexstudio.ai.model.GodotGraphicsTier
import com.vortexstudio.ai.model.GodotRealismPreset
import com.vortexstudio.ai.model.GradientThemeConfig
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
        appendLog(LogLevel.INFO, "Vortex Studio initialized (com.vortexstudio.ai)")
        appendLog(
            LogLevel.INFO,
            "Primary Model: ${_uiState.value.activeModel} | Queue: ${_uiState.value.modelPriorityOrder.joinToString(" -> ")}"
        )
        appendLog(
            LogLevel.INFO,
            "Smart Fallback: ${onOff(_uiState.value.fallbackEnabled)} | Auto-Fix: ${onOff(_uiState.value.autoFixEnabled)}"
        )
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
                if (_uiState.value.selectedMode == BuildMode.GODOT_GAME) BuildMode.GODOT_GAME else BuildMode.ANDROID_APP
            }
            WorkspaceGroup.SCRIPT_AUTOMATION -> BuildMode.SCRIPT
            WorkspaceGroup.MY_EDITION -> BuildMode.MY_EDITION
        }
        selectMode(nextMode)
    }

    fun selectMode(mode: BuildMode) {
        sfx.play(SfxType.BUTTON_TAP)
        _uiState.update { state ->
            val nextTimeout = if (mode == BuildMode.MY_EDITION) TimeoutMode.LAUNCHER else state.timeoutMode
            state.copy(selectedMode = mode, timeoutMode = nextTimeout)
        }
        appendLog(LogLevel.INFO, "Workspace mode -> ${mode.label} (${mode.targetTag})")
    }

    fun selectPluginPlatform(platform: PluginPlatform) {
        sfx.play(SfxType.BUTTON_TAP)
        updateWorkspaceConfig { it.copy(pluginPlatform = platform) }
    }

    fun selectModLoader(loader: ModLoader) {
        sfx.play(SfxType.BUTTON_TAP)
        updateWorkspaceConfig { it.copy(modLoader = loader) }
    }

    fun selectMinecraftVersion(version: String) {
        sfx.play(SfxType.BUTTON_TAP)
        updateWorkspaceConfig { it.copy(minecraftVersion = version) }
        val toolchain = MinecraftJavaMapper.resolveToolchain(version)
        appendLog(LogLevel.INFO, "MC $version auto-mapped -> ${toolchain.label}")
    }

    fun selectScriptRuntime(runtime: ScriptRuntime) {
        sfx.play(SfxType.BUTTON_TAP)
        updateWorkspaceConfig { it.copy(scriptRuntime = runtime) }
    }

    fun selectGodotPreset(preset: GodotGamePreset) {
        sfx.play(SfxType.BUTTON_TAP)
        updateWorkspaceConfig { it.copy(godotPreset = preset) }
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

    fun applyStarterPromptForMode() {
        sfx.play(SfxType.BUTTON_TAP)
        val state = _uiState.value
        val cfg = state.workspaceConfig
        val starter = when (state.selectedMode) {
            BuildMode.GODOT_GAME -> cfg.godotPreset.starterPrompt
            BuildMode.PLUGIN -> "Build a ${cfg.pluginPlatform.label} plugin for Minecraft ${cfg.minecraftVersion} featuring a custom /vortex GUI menu, economy/kit rewards, permission nodes, and YAML configuration."
            BuildMode.MOD -> "Build a ${cfg.modLoader.label} mod for Minecraft ${cfg.minecraftVersion} adding custom elemental tools, a glowing ore block, crafting recipes, and balanced progression."
            BuildMode.ANDROID_APP -> "Build a sleek Jetpack Compose Material 3 Android app with dark glassmorphic cards, local persistence, animated charts, and clean navigation."
            BuildMode.SCRIPT -> "Build a modular ${cfg.scriptRuntime.label} automation tool with CLI arguments, structured logging, retry logic, and automated unit tests."
            BuildMode.MY_EDITION -> "Build a custom Minecraft Java Edition launcher APK targeting MC ${cfg.minecraftVersion} with profile management, modpack downloader, Java runtime selector, and cyber-glass Compose UI."
        }
        _uiState.update { it.copy(promptInput = starter) }
        notifyUser("Starter prompt loaded for ${state.selectedMode.label}")
    }

    private inline fun updateWorkspaceConfig(transform: (WorkspaceBuildConfig) -> WorkspaceBuildConfig) {
        val updated = transform(_uiState.value.workspaceConfig)
        prefs.saveWorkspaceConfig(updated)
        _uiState.update { it.copy(workspaceConfig = updated) }
    }

    fun onRepoNameChange(value: String) {
        _uiState.update { it.copy(repoNameInput = value) }
    }

    fun onPromptChange(value: String) {
        _uiState.update { it.copy(promptInput = value) }
    }

    fun clearBuildForm() {
        sfx.play(SfxType.BUTTON_TAP)
        _uiState.update {
            it.copy(
                repoNameInput = "",
                promptInput = "",
                editingProjectId = null,
                buildSuccessBadge = null
            )
        }
    }

    fun dismissSuccessBadge() {
        _uiState.update { it.copy(buildSuccessBadge = null) }
    }

    fun clearBanner() {
        _uiState.update { it.copy(statusBanner = null) }
    }

    fun notifyUser(message: String) {
        _uiState.update { it.copy(statusBanner = message) }
    }

    fun selectActiveModel(model: String) {
        sfx.play(SfxType.BUTTON_TAP)
        val sanitized = VortexDefaults.sanitizeModel(model)
        prefs.setActiveModel(sanitized)
        _uiState.update { it.copy(activeModel = sanitized) }
        appendLog(LogLevel.INFO, "Active model selected: $sanitized")
    }

    fun moveModelUp(model: String) {
        sfx.play(SfxType.BUTTON_TAP)
        val list = _uiState.value.modelPriorityOrder.toMutableList()
        val idx = list.indexOf(model)
        if (idx > 0) {
            list[idx] = list[idx - 1]
            list[idx - 1] = model
            prefs.setModelPriorityOrder(list)
            _uiState.update { it.copy(modelPriorityOrder = list) }
        }
    }

    fun moveModelDown(model: String) {
        sfx.play(SfxType.BUTTON_TAP)
        val list = _uiState.value.modelPriorityOrder.toMutableList()
        val idx = list.indexOf(model)
        if (idx >= 0 && idx < list.lastIndex) {
            list[idx] = list[idx + 1]
            list[idx + 1] = model
            prefs.setModelPriorityOrder(list)
            _uiState.update { it.copy(modelPriorityOrder = list) }
        }
    }

    fun resetModelOrder() {
        sfx.play(SfxType.BUTTON_TAP)
        prefs.setModelPriorityOrder(VortexDefaults.availableModels)
        prefs.setActiveModel(VortexDefaults.availableModels.first())
        _uiState.update {
            it.copy(
                modelPriorityOrder = VortexDefaults.availableModels,
                activeModel = VortexDefaults.availableModels.first()
            )
        }
        notifyUser("Model priority order reset")
    }

    fun toggleFallback() {
        sfx.play(SfxType.BUTTON_TAP)
        val next = !_uiState.value.fallbackEnabled
        prefs.setFallbackEnabled(next)
        _uiState.update { it.copy(fallbackEnabled = next) }
        appendLog(LogLevel.INFO, "Smart Model Fallback: ${onOff(next)}")
    }

    fun toggleAutoFix() {
        sfx.play(SfxType.BUTTON_TAP)
        val next = !_uiState.value.autoFixEnabled
        prefs.setAutoFixEnabled(next)
        _uiState.update { it.copy(autoFixEnabled = next) }
        appendLog(LogLevel.INFO, "Autonomous Auto-Fix: ${onOff(next)}")
    }

    fun toggleSfx() {
        val next = !_uiState.value.sfxEnabled
        prefs.setSfxEnabled(next)
        _uiState.update { it.copy(sfxEnabled = next) }
        if (next) sfx.play(SfxType.BUTTON_TAP, force = true)
    }

    fun testSfx(type: SfxType = SfxType.BUILD_SUCCESS) {
        sfx.play(type, force = true)
    }

    fun selectTimeoutMode(mode: TimeoutMode) {
        sfx.play(SfxType.BUTTON_TAP)
        prefs.setTimeoutMode(mode)
        _uiState.update { it.copy(timeoutMode = mode) }
        appendLog(LogLevel.INFO, "Timeout preset set to ${mode.label}")
    }

    fun cycleTimeoutMode() {
        val next = if (_uiState.value.timeoutMode == TimeoutMode.STANDARD) TimeoutMode.LAUNCHER else TimeoutMode.STANDARD
        selectTimeoutMode(next)
    }

    fun updateGradientTheme(primaryHex: String, secondaryHex: String) {
        val cfg = GradientThemeConfig(
            primaryHex = VortexDefaults.normalizeHex(primaryHex),
            secondaryHex = VortexDefaults.normalizeHex(secondaryHex)
        )
        prefs.setGradientTheme(cfg)
        _uiState.update { it.copy(gradientTheme = cfg) }
        sfx.play(SfxType.BUTTON_TAP)
    }

    fun saveCredentials(geminiKey: String, githubToken: String) {
        sfx.play(SfxType.BUTTON_TAP)
        prefs.setGeminiApiKey(geminiKey)
        prefs.setGitHubToken(githubToken)
        _uiState.update {
            it.copy(
                geminiApiKey = geminiKey.trim(),
                githubToken = githubToken.trim(),
                statusBanner = "Credentials saved locally"
            )
        }
        appendLog(LogLevel.OK, "API credentials updated")
    }

    fun testGeminiConnection(rawKey: String) {
        val key = rawKey.trim()
        if (key.isBlank()) {
            sfx.play(SfxType.WARNING_ERROR)
            notifyUser("Enter a Gemini API key first")
            return
        }
        prefs.setGeminiApiKey(key)
        _uiState.update { it.copy(geminiApiKey = key, isTestingGemini = true) }
        viewModelScope.launch {
            appendLog(LogLevel.API, "Testing Gemini API connection...")
            val res = networkClient.verifyGeminiKey(key)
            _uiState.update { it.copy(isTestingGemini = false) }
            if (res.ok) {
                sfx.play(SfxType.BUILD_SUCCESS)
                appendLog(LogLevel.OK, "${res.message} (${res.latencyMs}ms)")
                notifyUser("Gemini OK (${res.latencyMs}ms)")
            } else {
                sfx.play(SfxType.WARNING_ERROR)
                appendLog(LogLevel.ERR, "Gemini verification failed: ${res.message}")
                notifyUser("Gemini failed: ${res.message}")
            }
        }
    }

    fun testGitHubConnection(rawToken: String) {
        val token = rawToken.trim()
        if (token.isBlank()) {
            sfx.play(SfxType.WARNING_ERROR)
            notifyUser("Enter a GitHub PAT first")
            return
        }
        prefs.setGitHubToken(token)
        _uiState.update { it.copy(githubToken = token, isTestingGitHub = true) }
        viewModelScope.launch {
            appendLog(LogLevel.API, "Testing GitHub token...")
            val res = networkClient.verifyGitHubToken(token)
            _uiState.update {
                it.copy(
                    isTestingGitHub = false,
                    githubOwner = res.githubLogin ?: it.githubOwner
                )
            }
            res.githubLogin?.let { prefs.setGitHubOwner(it) }
            if (res.ok) {
                sfx.play(SfxType.BUILD_SUCCESS)
                appendLog(LogLevel.OK, "${res.message} (${res.latencyMs}ms)")
                notifyUser(res.message)
            } else {
                sfx.play(SfxType.WARNING_ERROR)
                appendLog(LogLevel.ERR, "GitHub verification failed: ${res.message}")
                notifyUser("GitHub failed: ${res.message}")
            }
        }
    }

    fun startBuild() {
        val state = _uiState.value
        if (state.isBuilding) return

        val repoInput = state.repoNameInput.trim()
        val prompt = state.promptInput.trim()
        if (repoInput.isBlank() || prompt.isBlank()) {
            sfx.play(SfxType.WARNING_ERROR)
            notifyUser("Repository name and project prompt are required")
            return
        }
        if (state.geminiApiKey.isBlank() || state.githubToken.isBlank()) {
            sfx.play(SfxType.WARNING_ERROR)
            notifyUser("Configure Gemini API Key and GitHub Token in Settings")
            selectTab(VortexTab.SETTINGS)
            return
        }

        sfx.play(SfxType.BUILD_START)
        val projectId = state.editingProjectId ?: UUID.randomUUID().toString()
        val mode = state.selectedMode
        val config = state.workspaceConfig
        val existingOwner = if ("/" in repoInput) repoInput.substringBefore("/") else state.githubOwner

        val draftProject = VortexProject(
            id = projectId,
            repoName = repoInput,
            mode = mode,
            prompt = prompt,
            status = BuildStatus.BUILDING,
            updatedAt = System.currentTimeMillis(),
            lastModel = state.activeModel,
            githubOwner = existingOwner
        )
        upsertProject(draftProject)

        _uiState.update {
            it.copy(
                isBuilding = true,
                buildSuccessBadge = null,
                editingProjectId = projectId
            )
        }

        viewModelScope.launch {
            appendLog(LogLevel.BUILD, "Starting build for $repoInput [${mode.label}]", projectId)
            logModeToolchainDetails(mode, config, projectId)

            val apiResult = networkClient.generateBuildPlan(
                apiKey = state.geminiApiKey,
                model = state.activeModel,
                autoFallbackEnabled = state.fallbackEnabled,
                mode = mode,
                repoName = repoInput,
                prompt = prompt,
                workspaceConfig = config,
                modelPriorityOrder = state.modelPriorityOrder,
                onAttemptStart = { model, timeoutSec, idx, total ->
                    appendLog(LogLevel.API, "[$idx/$total] Invoking $model (timeout ${timeoutSec}s)...", projectId)
                },
                onModelFailed = { model, code, reason ->
                    appendLog(LogLevel.WARN, "$model failed ($code): $reason", projectId)
                },
                onModelSwitch = { from, to, reason ->
                    appendLog(LogLevel.INFO, "Switching model $from -> $to ($reason)", projectId)
                }
            )

            when (apiResult) {
                is ApiResult.Failure -> {
                    sfx.play(SfxType.WARNING_ERROR)
                    val errMsg = "AI generation failed: ${apiResult.message}"
                    appendLog(LogLevel.ERR, errMsg, projectId)
                    upsertProject(draftProject.copy(status = BuildStatus.FAILED, lastError = errMsg, updatedAt = System.currentTimeMillis()))
                    _uiState.update { it.copy(isBuilding = false, statusBanner = errMsg) }
                }

                is ApiResult.Success -> {
                    appendLog(LogLevel.OK, "Generated via ${apiResult.modelUsed} in ${apiResult.latencyMs}ms", projectId)
                    val parsed = networkClient.parseBuildPlanJson(apiResult.content)
                    if (parsed == null || parsed.files.isEmpty()) {
                        if (state.autoFixEnabled) {
                            appendLog(LogLevel.WARN, "Output JSON malformed; running Auto-Fix pass...", projectId)
                            val fixRes = networkClient.generateAutoFix(
                                apiKey = state.geminiApiKey,
                                model = apiResult.modelUsed,
                                autoFallbackEnabled = state.fallbackEnabled,
                                mode = mode,
                                repoName = repoInput,
                                prompt = prompt,
                                errorContext = "Model returned invalid or empty JSON files array. Raw snippet: ${apiResult.content.take(400)}",
                                workspaceConfig = config,
                                modelPriorityOrder = state.modelPriorityOrder
                            )
                            val fixedParsed = (fixRes as? ApiResult.Success)?.let { networkClient.parseBuildPlanJson(it.content) }
                            if (fixedParsed != null && fixedParsed.files.isNotEmpty()) {
                                pushGeneratedProject(draftProject, fixedParsed.summary, fixedParsed.files, apiResult.modelUsed, config)
                            } else {
                                failBuild(draftProject, "Failed to parse AI output JSON after Auto-Fix")
                            }
                        } else {
                            failBuild(draftProject, "Failed to parse AI output JSON")
                        }
                    } else {
                        pushGeneratedProject(draftProject, parsed.summary, parsed.files, apiResult.modelUsed, config)
                    }
                }
            }
        }
    }

    private suspend fun pushGeneratedProject(
        project: VortexProject,
        summary: String,
        generatedFiles: List<GeneratedFileSpec>,
        modelUsed: String,
        config: WorkspaceBuildConfig
    ) {
        val state = _uiState.value
        val mergedFiles = ensureModeBaselineFiles(project.mode, project.repoName, generatedFiles, config)
        appendLog(LogLevel.BUILD, "Pushing ${mergedFiles.size} files to GitHub...", project.id)

        val pushRes = networkClient.pushFilesToGitHub(
            token = state.githubToken,
            ownerHint = state.githubOwner,
            repoInput = project.repoName,
            files = mergedFiles,
            commitMessage = "feat: generate ${project.mode.label} via Vortex Studio",
            description = summary.ifBlank { "Generated by Vortex Studio" }
        )

        if (!pushRes.ok) {
            failBuild(project, "GitHub push failed: ${pushRes.message}")
            return
        }

        val resolvedOwner = pushRes.repoFullName.substringBefore("/")
        if (resolvedOwner.isNotBlank() && state.githubOwner.isBlank()) {
            prefs.setGitHubOwner(resolvedOwner)
            _uiState.update { it.copy(githubOwner = resolvedOwner) }
        }

        sfx.play(SfxType.BUILD_SUCCESS)
        appendLog(LogLevel.OK, pushRes.message, project.id)
        appendLog(LogLevel.INFO, "GitHub Actions CI triggered on ${pushRes.repoFullName}", project.id)

        val readyProject = project.copy(
            status = BuildStatus.READY,
            updatedAt = System.currentTimeMillis(),
            lastSummary = summary,
            lastError = "",
            lastModel = modelUsed,
            githubOwner = resolvedOwner
        )
        upsertProject(readyProject)

        _uiState.update {
            it.copy(
                isBuilding = false,
                buildSuccessBadge = "Pushed ${mergedFiles.size} files to ${pushRes.repoFullName}",
                statusBanner = "Build & GitHub push complete!"
            )
        }
    }

    private fun ensureModeBaselineFiles(
        mode: BuildMode,
        repoName: String,
        files: List<GeneratedFileSpec>,
        config: WorkspaceBuildConfig
    ): List<GeneratedFileSpec> {
        val byPath = linkedMapOf<String, GeneratedFileSpec>()
        files.forEach { byPath[it.path] = it }

        // Always guarantee a deterministic, mode-accurate CI workflow with mapped Java/Godot export
        val workflowPath = ".github/workflows/build.yml"
        byPath[workflowPath] = GeneratedFileSpec(
            path = workflowPath,
            content = ProjectTemplateGenerator.generateWorkflowYaml(mode, repoName, config)
        )

        if (mode == BuildMode.GODOT_GAME && !byPath.containsKey("export_presets.cfg")) {
            byPath["export_presets.cfg"] = GeneratedFileSpec(
                path = "export_presets.cfg",
                content = ProjectTemplateGenerator.generateGodotExportPresetsCfg(repoName, config)
            )
        }
        return byPath.values.toList()
    }

    private fun logModeToolchainDetails(mode: BuildMode, config: WorkspaceBuildConfig, projectId: String) {
        when (mode) {
            BuildMode.PLUGIN -> {
                val tc = MinecraftJavaMapper.resolveToolchain(config.minecraftVersion)
                appendLog(LogLevel.INFO, "Target: ${config.pluginPlatform.label} ${config.minecraftVersion} | ${tc.label}", projectId)
            }
            BuildMode.MOD -> {
                val tc = MinecraftJavaMapper.resolveToolchain(config.minecraftVersion)
                appendLog(LogLevel.INFO, "Target: ${config.modLoader.label} ${config.minecraftVersion} | ${tc.label}", projectId)
            }
            BuildMode.GODOT_GAME -> {
                val realism = config.godotRealismPresets.joinToString(", ") { it.label }.ifBlank { "Standard" }
                appendLog(
                    LogLevel.INFO,
                    "Godot 4.3 Preset: ${config.godotPreset.label} | Tier: ${config.godotGraphicsTier.shortLabel} | Realism: $realism",
                    projectId
                )
            }
            BuildMode.SCRIPT -> {
                appendLog(LogLevel.INFO, "Script Runtime: ${config.scriptRuntime.label}", projectId)
            }
            BuildMode.MY_EDITION -> {
                val tc = MinecraftJavaMapper.resolveToolchain(config.minecraftVersion)
                appendLog(LogLevel.INFO, "My Edition Launcher | MC ${config.minecraftVersion} (Java ${tc.javaVersion})", projectId)
            }
            BuildMode.ANDROID_APP -> {
                appendLog(LogLevel.INFO, "Target: Android Compose APK (JDK 17 / Gradle 8.9)", projectId)
            }
        }
    }

    private fun failBuild(project: VortexProject, reason: String) {
        sfx.play(SfxType.WARNING_ERROR)
        appendLog(LogLevel.ERR, reason, project.id)
        upsertProject(project.copy(status = BuildStatus.FAILED, lastError = reason, updatedAt = System.currentTimeMillis()))
        _uiState.update { it.copy(isBuilding = false, statusBanner = reason) }
    }

    private fun upsertProject(project: VortexProject) {
        val current = _uiState.value.projects.toMutableList()
        val idx = current.indexOfFirst { it.id == project.id }
        if (idx >= 0) current[idx] = project else current.add(0, project)
        prefs.saveProjects(current)
        _uiState.update { it.copy(projects = current) }
    }

    fun openProjectInBuild(project: VortexProject) {
        sfx.play(SfxType.BUTTON_TAP)
        _uiState.update {
            it.copy(
                selectedTab = VortexTab.BUILD,
                selectedMode = project.mode,
                repoNameInput = project.repoName,
                promptInput = project.prompt,
                editingProjectId = project.id,
                buildSuccessBadge = null
            )
        }
    }

    fun rebuildProject(project: VortexProject) {
        openProjectInBuild(project)
        startBuild()
    }

    fun deleteProject(projectId: String) {
        sfx.play(SfxType.BUTTON_TAP)
        val next = _uiState.value.projects.filterNot { it.id == projectId }
        prefs.saveProjects(next)
        _uiState.update { it.copy(projects = next) }
        notifyUser("Project removed")
    }

    fun viewProjectLogs(project: VortexProject) {
        sfx.play(SfxType.TAB_SWITCH)
        _uiState.update {
            it.copy(
                selectedTab = VortexTab.LIVE,
                activeProjectLogFilterId = project.id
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
        viewModelScope.launch {
            val online = isNetworkAvailable()
            appendLog(if (online) LogLevel.OK else LogLevel.ERR, "Network connectivity: ${if (online) "ONLINE" else "OFFLINE"}")
            val state = _uiState.value
            if (state.geminiApiKey.isNotBlank()) {
                val g = networkClient.verifyGeminiKey(state.geminiApiKey)
                appendLog(if (g.ok) LogLevel.OK else LogLevel.ERR, "Gemini ping: ${g.message} (${g.latencyMs}ms)")
            } else {
                appendLog(LogLevel.WARN, "Gemini API key not configured")
            }
            if (state.githubToken.isNotBlank()) {
                val gh = networkClient.verifyGitHubToken(state.githubToken)
                appendLog(if (gh.ok) LogLevel.OK else LogLevel.ERR, "GitHub ping: ${gh.message} (${gh.latencyMs}ms)")
            } else {
                appendLog(LogLevel.WARN, "GitHub PAT not configured")
            }
            _uiState.update { it.copy(isDiagnosing = false) }
        }
    }

    fun downloadLatestApk(project: VortexProject, resetPartial: Boolean = false) {
        val state = _uiState.value
        val fullRepo = resolveFullRepo(project)
        val owner = fullRepo.substringBefore("/", "").ifBlank { state.githubOwner }
        val repo = fullRepo.substringAfterLast("/")
        if (owner.isBlank() || repo.isBlank()) {
            sfx.play(SfxType.WARNING_ERROR)
            notifyUser("GitHub owner unknown. Verify GitHub token in Settings.")
            return
        }

        downloadJob?.cancel()
        downloadJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    apkDownloadState = ApkDownloadState(
                        isVisible = true,
                        isDownloading = true,
                        projectId = project.id,
                        repoFullName = "$owner/$repo",
                        statusMessage = "Connecting to GitHub Releases..."
                    )
                )
            }

            when (val result = apkDownloader.downloadLatestReleaseApk(
                owner = owner,
                repo = repo,
                githubToken = state.githubToken,
                resetPartial = resetPartial,
                onProgress = { progress ->
                    val pct = if (progress.totalBytes > 0L) {
                        (progress.bytesDownloaded.toFloat() / progress.totalBytes.toFloat()).coerceIn(0f, 1f)
                    } else {
                        0f
                    }
                    _uiState.update {
                        it.copy(
                            apkDownloadState = it.apkDownloadState.copy(
                                isVisible = true,
                                isDownloading = true,
                                fileName = progress.fileName,
                                progress = pct,
                                bytesDownloaded = progress.bytesDownloaded,
                                totalBytes = progress.totalBytes,
                                attempt = progress.attempt,
                                maxAttempts = progress.maxAttempts,
                                isResuming = progress.isResuming,
                                statusMessage = progress.statusMessage,
                                errorMessage = null
                            )
                        )
                    }
                }
            )) {
                is ApkDownloadResult.Success -> {
                    sfx.play(SfxType.BUILD_SUCCESS)
                    appendLog(LogLevel.OK, "Downloaded APK (${result.releaseTag}): ${result.file.name}", project.id)
                    upsertProject(project.copy(apkLocalPath = result.file.absolutePath))
                    _uiState.update {
                        it.copy(
                            apkDownloadState = it.apkDownloadState.copy(
                                isDownloading = false,
                                progress = 1f,
                                completedFilePath = result.file.absolutePath,
                                statusMessage = "Ready to install (${result.releaseTag})"
                            )
                        )
                    }
                }

                is ApkDownloadResult.Failure -> {
                    sfx.play(SfxType.WARNING_ERROR)
                    appendLog(LogLevel.ERR, "APK download failed: ${result.message}", project.id)
                    _uiState.update {
                        it.copy(
                            apkDownloadState = it.apkDownloadState.copy(
                                isDownloading = false,
                                errorMessage = result.message,
                                statusMessage = result.message
                            )
                        )
                    }
                }
            }
        }
    }

    fun pauseApkDownload() {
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

    fun dismissApkDownload() {
        _uiState.update { it.copy(apkDownloadState = ApkDownloadState()) }
    }

    fun installApk(file: File) {
        if (!file.exists()) {
            notifyUser("APK file not found")
            return
        }
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !appContext.packageManager.canRequestPackageInstalls()) {
                val permIntent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                    data = Uri.parse("package:${appContext.packageName}")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                appContext.startActivity(permIntent)
                notifyUser("Allow install from this source, then tap Install again")
                return
            }
            val uri = FileProvider.getUriForFile(appContext, "${appContext.packageName}.fileprovider", file)
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            appContext.startActivity(installIntent)
        } catch (e: Exception) {
            notifyUser("Install failed: ${e.message ?: "Unknown error"}")
        }
    }

    fun getCachedApk(repoName: String): File? = apkDownloader.getCachedApkForRepo(repoName)

    fun getPartialBytes(repoName: String): Long = apkDownloader.getPartialBytes(repoName)

    fun resolveFullRepo(project: VortexProject): String {
        if ("/" in project.repoName) return project.repoName
        val owner = project.githubOwner.ifBlank { _uiState.value.githubOwner }
        return if (owner.isNotBlank()) "$owner/${project.repoName}" else project.repoName
    }

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val kb = 1024.0
        val mb = kb * 1024.0
        return when {
            bytes >= mb -> String.format(Locale.US, "%.2f MB", bytes / mb)
            bytes >= kb -> String.format(Locale.US, "%.1f KB", bytes / kb)
            else -> "$bytes B"
        }
    }

    private fun appendLog(level: LogLevel, message: String, projectId: String? = null) {
        val entry = LogEntry(
            id = logIdSeq.getAndIncrement(),
            timestamp = timeFormat.format(Date()),
            level = level,
            message = message,
            projectId = projectId
        )
        _uiState.update { state ->
            state.copy(logs = (state.logs + entry).takeLast(400))
        }
    }

    private fun isNetworkAvailable(): Boolean {
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun onOff(enabled: Boolean): String = if (enabled) "ON" else "OFF"
}
