package com.vortexstudio.ai.state

import android.content.Context
import android.content.Intent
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
    val isTestingOpenRouter: Boolean = false,
    val isTestingGitHub: Boolean = false,
    val openRouterTestResult: CredentialTestResult? = null,
    val githubTestResult: CredentialTestResult? = null,
    val isDiagnosing: Boolean = false,
    val projects: List<VortexProject> = emptyList(),
    val logs: List<LogEntry> = emptyList(),
    val activeLogFilter: LogFilter = LogFilter.ALL,
    val activeProjectLogFilterId: String? = null,
    val activeModel: String = VortexDefaults.DEFAULT_MODEL,
    val modelPriorityOrder: List<String> = VortexDefaults.availableModels,
    val fallbackEnabled: Boolean = true,
    val autoFixEnabled: Boolean = true,
    val sfxEnabled: Boolean = true,
    val timeoutMode: TimeoutMode = TimeoutMode.STANDARD,
    val openRouterApiKey: String = "",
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
            selectedMode = prefs.getSelectedMode(),
            workspaceConfig = prefs.getWorkspaceConfig(),
            projects = prefs.getProjects(),
            activeModel = prefs.getActiveModel(),
            modelPriorityOrder = prefs.getModelPriorityOrder(),
            fallbackEnabled = prefs.isFallbackEnabled(),
            autoFixEnabled = prefs.isAutoFixEnabled(),
            sfxEnabled = prefs.isSfxEnabled(),
            timeoutMode = prefs.getTimeoutMode(),
            openRouterApiKey = prefs.getOpenRouterApiKey(),
            githubToken = prefs.getGitHubToken(),
            githubOwner = prefs.getGitHubOwner(),
            gradientTheme = prefs.getGradientTheme()
        )
    )
    val uiState: StateFlow<VortexUiState> = _uiState.asStateFlow()

    init {
        val state = _uiState.value
        addLog(
            LogLevel.INFO,
            "Vortex Studio ready — OpenRouter ONLY (${state.modelPriorityOrder.size} free models loaded)",
            tag = "BOOT"
        )
        addLog(
            LogLevel.AI,
            "Default engine: ${state.activeModel} | Auto-Fallback: ${if (state.fallbackEnabled) "ON" else "OFF"}",
            tag = "OR"
        )
        sfx.play(SfxType.APP_LAUNCH)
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
        prefs.setSelectedMode(nextMode)
        _uiState.update { it.copy(selectedMode = nextMode) }
    }

    fun selectMode(mode: BuildMode) {
        sfx.play(SfxType.BUTTON_TAP)
        prefs.setSelectedMode(mode)
        _uiState.update { it.copy(selectedMode = mode) }
    }

    fun updatePluginPlatform(platform: PluginPlatform) {
        updateWorkspaceConfig { it.copy(pluginPlatform = platform) }
    }

    fun updateModLoader(loader: ModLoader) {
        updateWorkspaceConfig { it.copy(modLoader = loader) }
    }

    fun updateScriptRuntime(runtime: ScriptRuntime) {
        updateWorkspaceConfig { it.copy(scriptRuntime = runtime) }
    }

    fun updateMinecraftVersion(version: String) {
        val runtime = MinecraftJavaMapper.javaRuntimeForVersion(version)
        updateWorkspaceConfig { it.copy(minecraftVersion = version, selectedJavaRuntime = runtime) }
    }

    fun updateJavaRuntime(runtime: JavaRuntime) {
        val validVersions = runtime.minecraftVersions
        updateWorkspaceConfig {
            val nextMc = if (it.minecraftVersion in validVersions) it.minecraftVersion else validVersions.first()
            it.copy(selectedJavaRuntime = runtime, minecraftVersion = nextMc)
        }
    }

    fun updateUniversalMode(enabled: Boolean) {
        updateWorkspaceConfig { it.copy(universalMode = enabled) }
    }

    fun updateGodotGamePreset(preset: GodotGamePreset) {
        updateWorkspaceConfig { it.copy(godotGamePreset = preset) }
    }

    fun updateGodotGraphicsTier(tier: GodotGraphicsTier) {
        updateWorkspaceConfig { it.copy(godotGraphicsTier = tier) }
    }

    fun updateGodotRealismPreset(preset: GodotRealismPreset) {
        updateWorkspaceConfig { it.copy(godotRealismPreset = preset) }
    }

    private fun updateWorkspaceConfig(transform: (WorkspaceBuildConfig) -> WorkspaceBuildConfig) {
        _uiState.update { current ->
            val updated = transform(current.workspaceConfig)
            prefs.setWorkspaceConfig(updated)
            current.copy(workspaceConfig = updated)
        }
    }

    fun updateRepoName(value: String) {
        _uiState.update { it.copy(repoNameInput = value) }
    }

    fun updatePrompt(value: String) {
        _uiState.update { it.copy(promptInput = value) }
    }

    fun cancelEditingProject() {
        _uiState.update { it.copy(editingProjectId = null, repoNameInput = "", promptInput = "") }
    }

    fun selectModel(model: String) {
        val sanitized = VortexDefaults.sanitizeModel(model)
        prefs.setActiveModel(sanitized)
        val apiId = VortexDefaults.resolveOpenRouterApiModelId(sanitized)
        _uiState.update { it.copy(activeModel = sanitized) }
        sfx.play(SfxType.BUTTON_TAP)
        addLog(
            LogLevel.AI,
            "Switched OpenRouter model to $sanitized" + if (apiId != sanitized) " → $apiId" else "",
            tag = "MODEL"
        )
    }

    fun setFallbackEnabled(enabled: Boolean) {
        prefs.setFallbackEnabled(enabled)
        _uiState.update { it.copy(fallbackEnabled = enabled) }
        sfx.play(SfxType.BUTTON_TAP)
        addLog(
            LogLevel.INFO,
            "OpenRouter Auto-Fallback ${if (enabled) "ENABLED" else "DISABLED"}",
            tag = "MODEL"
        )
    }

    fun moveModelInPriorityOrder(model: String, moveUp: Boolean) {
        val current = _uiState.value.modelPriorityOrder.toMutableList()
        val index = current.indexOf(model)
        if (index < 0) return
        val targetIndex = if (moveUp) index - 1 else index + 1
        if (targetIndex !in current.indices) return
        current[index] = current[targetIndex]
        current[targetIndex] = model
        val sanitized = VortexDefaults.sanitizeModelOrder(current)
        prefs.setModelPriorityOrder(sanitized)
        _uiState.update { it.copy(modelPriorityOrder = sanitized) }
        sfx.play(SfxType.BUTTON_TAP)
    }

    fun resetModelPriorityOrder() {
        val reset = prefs.resetModelPriorityOrder()
        _uiState.update { it.copy(modelPriorityOrder = reset, activeModel = VortexDefaults.DEFAULT_MODEL) }
        prefs.setActiveModel(VortexDefaults.DEFAULT_MODEL)
        sfx.play(SfxType.BUTTON_TAP)
        showBanner("Priority order reset to default 19 OpenRouter free models")
        addLog(LogLevel.INFO, "Model priority order reset (default: ${VortexDefaults.DEFAULT_MODEL})", tag = "MODEL")
    }

    fun setAutoFixEnabled(enabled: Boolean) {
        prefs.setAutoFixEnabled(enabled)
        _uiState.update { it.copy(autoFixEnabled = enabled) }
        sfx.play(SfxType.BUTTON_TAP)
    }

    fun setSfxEnabled(enabled: Boolean) {
        prefs.setSfxEnabled(enabled)
        _uiState.update { it.copy(sfxEnabled = enabled) }
        if (enabled) sfx.play(SfxType.BUTTON_TAP, force = true)
    }

    fun setTimeoutMode(mode: TimeoutMode) {
        prefs.setTimeoutMode(mode)
        _uiState.update { it.copy(timeoutMode = mode) }
        sfx.play(SfxType.BUTTON_TAP)
    }

    fun setGradientTheme(config: GradientThemeConfig) {
        prefs.setGradientTheme(config)
        _uiState.update { it.copy(gradientTheme = config) }
        sfx.play(SfxType.BUTTON_TAP)
    }

    fun saveCredentials(openRouterKey: String, githubToken: String, githubOwner: String) {
        val cleanKey = openRouterKey.trim()
        val cleanToken = githubToken.trim()
        val cleanOwner = githubOwner.trim().removePrefix("@")
        prefs.saveCredentials(cleanKey, cleanToken, cleanOwner)
        _uiState.update {
            it.copy(
                openRouterApiKey = cleanKey,
                githubToken = cleanToken,
                githubOwner = cleanOwner,
                statusBanner = "Credentials saved securely"
            )
        }
        sfx.play(SfxType.BUILD_SUCCESS)
        addLog(LogLevel.SUCCESS, "Saved OpenRouter & GitHub credentials", tag = "CFG")
    }

    fun updateOpenRouterApiKey(key: String) {
        _uiState.update { it.copy(openRouterApiKey = key) }
    }

    fun updateGitHubToken(token: String) {
        _uiState.update { it.copy(githubToken = token) }
    }

    fun updateGitHubOwner(owner: String) {
        _uiState.update { it.copy(githubOwner = owner) }
    }

    fun testOpenRouterConnection(candidateKey: String = _uiState.value.openRouterApiKey) {
        if (_uiState.value.isTestingOpenRouter) return
        val activeModel = _uiState.value.activeModel
        val cleanKey = candidateKey.trim()
        prefs.setOpenRouterApiKey(cleanKey)
        _uiState.update {
            it.copy(
                openRouterApiKey = cleanKey,
                isTestingOpenRouter = true,
                openRouterTestResult = null
            )
        }
        addLog(LogLevel.AI, "Testing OpenRouter connection via $activeModel...", tag = "PING")

        viewModelScope.launch {
            val res = networkClient.testOpenRouterConnection(cleanKey, activeModel)
            val result = CredentialTestResult(
                ok = res.ok,
                statusCode = res.statusCode,
                message = res.message,
                latencyMs = res.latencyMs,
                timestamp = now()
            )
            _uiState.update {
                it.copy(
                    isTestingOpenRouter = false,
                    openRouterTestResult = result,
                    statusBanner = if (res.ok) "OpenRouter OK (${res.latencyMs}ms)" else "OpenRouter test failed"
                )
            }
            if (res.ok) {
                sfx.play(SfxType.BUILD_SUCCESS)
                addLog(LogLevel.SUCCESS, "${res.message} (${res.latencyMs}ms)", tag = "PING")
            } else {
                sfx.play(SfxType.WARNING_ERROR)
                addLog(LogLevel.ERROR, res.message, tag = "PING")
            }
        }
    }

    fun testGitHubConnection(
        candidateToken: String = _uiState.value.githubToken,
        candidateOwner: String = _uiState.value.githubOwner
    ) {
        if (_uiState.value.isTestingGitHub) return
        val cleanToken = candidateToken.trim()
        val cleanOwner = candidateOwner.trim().removePrefix("@")
        prefs.setGitHubToken(cleanToken)
        prefs.setGitHubOwner(cleanOwner)
        _uiState.update {
            it.copy(
                githubToken = cleanToken,
                githubOwner = cleanOwner,
                isTestingGitHub = true,
                githubTestResult = null
            )
        }
        addLog(LogLevel.GIT, "Testing GitHub API connection...", tag = "PING")

        viewModelScope.launch {
            val res = networkClient.testGitHubConnection(cleanToken, cleanOwner)
            val resolvedOwner = res.githubLogin?.takeIf { it.isNotBlank() } ?: cleanOwner
            if (res.ok && resolvedOwner != cleanOwner) {
                prefs.setGitHubOwner(resolvedOwner)
            }
            val result = CredentialTestResult(
                ok = res.ok,
                statusCode = res.statusCode,
                message = res.message,
                latencyMs = res.latencyMs,
                timestamp = now()
            )
            _uiState.update {
                it.copy(
                    isTestingGitHub = false,
                    githubOwner = resolvedOwner,
                    githubTestResult = result,
                    statusBanner = if (res.ok) "GitHub OK (@$resolvedOwner)" else "GitHub test failed"
                )
            }
            if (res.ok) {
                sfx.play(SfxType.BUILD_SUCCESS)
                addLog(LogLevel.SUCCESS, "${res.message} (${res.latencyMs}ms)", tag = "PING")
            } else {
                sfx.play(SfxType.WARNING_ERROR)
                addLog(LogLevel.ERROR, res.message, tag = "PING")
            }
        }
    }

    fun startBuild() {
        val state = _uiState.value
        if (state.isBuilding) return

        val repoName = state.repoNameInput.trim().ifBlank { "vortex-project-${System.currentTimeMillis() % 10000}" }
        val userPrompt = state.promptInput.trim()
        if (userPrompt.isBlank()) {
            sfx.play(SfxType.WARNING_ERROR)
            showBanner("Enter a build prompt first.")
            return
        }
        if (state.openRouterApiKey.isBlank()) {
            sfx.play(SfxType.WARNING_ERROR)
            showBanner("Add your OpenRouter API key in Settings.")
            selectTab(VortexTab.SETTINGS)
            return
        }

        val projectId = state.editingProjectId ?: UUID.randomUUID().toString()
        val existing = state.projects.firstOrNull { it.id == projectId }
        val project = (existing ?: VortexProject(
            id = projectId,
            name = repoName,
            repoName = repoName,
            mode = state.selectedMode,
            prompt = userPrompt,
            workspaceConfig = state.workspaceConfig
        )).copy(
            name = repoName,
            repoName = repoName,
            mode = state.selectedMode,
            prompt = userPrompt,
            status = BuildStatus.GENERATING,
            modelUsed = state.activeModel,
            errorMessage = "",
            updatedAt = now(),
            workspaceConfig = state.workspaceConfig
        )

        upsertProject(project)
        _uiState.update {
            it.copy(
                isBuilding = true,
                buildSuccessBadge = null,
                selectedTab = VortexTab.LIVE,
                activeProjectLogFilterId = projectId
            )
        }
        sfx.play(SfxType.BUILD_START)

        viewModelScope.launch {
            val timeoutOverride = if (state.selectedMode == BuildMode.MY_EDITION) {
                state.timeoutMode.launcherSeconds
            } else {
                state.timeoutMode.standardSeconds
            }

            val apiResult = networkClient.openRouterClient.generateWithFallback(
                apiKey = state.openRouterApiKey,
                startingModel = state.activeModel,
                autoFallbackEnabled = state.fallbackEnabled,
                mode = state.selectedMode,
                repoName = repoName,
                userPrompt = userPrompt,
                workspaceConfig = state.workspaceConfig,
                modelPriorityOrder = state.modelPriorityOrder,
                timeoutOverrideSeconds = timeoutOverride,
                onAttemptStart = { model, timeoutSec, attemptIdx, total ->
                    val apiId = VortexDefaults.resolveOpenRouterApiModelId(model)
                    addLog(
                        LogLevel.AI,
                        "[$attemptIdx/$total] Generating with $model" +
                            (if (apiId != model) " ($apiId)" else "") +
                            " · timeout ${timeoutSec}s",
                        tag = "OR",
                        projectId = projectId
                    )
                },
                onModelFailed = { model, code, reason ->
                    addLog(
                        LogLevel.WARN,
                        "Model $model failed ($code): $reason",
                        tag = "FALLBACK",
                        projectId = projectId
                    )
                },
                onModelSwitch = { fromModel, toModel, reason ->
                    addLog(
                        LogLevel.WARN,
                        "Auto-Fallback: $fromModel → $toModel ($reason)",
                        tag = "FALLBACK",
                        projectId = projectId
                    )
                }
            )

            when (apiResult) {
                is ApiResult.Failure -> {
                    val failedProject = project.copy(
                        status = BuildStatus.FAILED,
                        modelUsed = apiResult.modelAttempted,
                        errorMessage = apiResult.message,
                        updatedAt = now()
                    )
                    upsertProject(failedProject)
                    _uiState.update {
                        it.copy(
                            isBuilding = false,
                            statusBanner = "Build failed on ${apiResult.modelAttempted}"
                        )
                    }
                    sfx.play(SfxType.WARNING_ERROR)
                    addLog(LogLevel.ERROR, apiResult.message, tag = "BUILD", projectId = projectId)
                }

                is ApiResult.Success -> {
                    addLog(
                        LogLevel.SUCCESS,
                        "Response received from ${apiResult.modelUsed} in ${apiResult.latencyMs}ms" +
                            if (apiResult.fallbackSwitches > 0) " (${apiResult.fallbackSwitches} fallback switch(es))" else "",
                        tag = "OR",
                        projectId = projectId
                    )

                    val plan = networkClient.parseBuildPlan(
                        apiResult.content,
                        fallbackSummary = "Generated via ${apiResult.modelUsed}"
                    )
                    if (plan == null) {
                        val failed = project.copy(
                            status = BuildStatus.FAILED,
                            modelUsed = apiResult.modelUsed,
                            errorMessage = "Could not parse valid JSON file plan from OpenRouter response.",
                            updatedAt = now()
                        )
                        upsertProject(failed)
                        _uiState.update { it.copy(isBuilding = false, statusBanner = "Invalid JSON plan") }
                        sfx.play(SfxType.WARNING_ERROR)
                        addLog(LogLevel.ERROR, "Model returned non-JSON output. Try another model or retry.", tag = "PARSE", projectId = projectId)
                        return@launch
                    }

                    addLog(
                        LogLevel.BUILD,
                        "Parsed ${plan.files.size} files: ${plan.summary}",
                        tag = "PLAN",
                        projectId = projectId
                    )

                    var repoFullName = "${state.githubOwner}/$repoName"
                    var commitUrl = ""
                    var workflowUrl = ""
                    var finalStatus = BuildStatus.SUCCESS
                    var pushMessage = ""

                    if (state.githubToken.isNotBlank() && state.githubOwner.isNotBlank()) {
                        upsertProject(project.copy(status = BuildStatus.PUSHING, modelUsed = apiResult.modelUsed, filesCount = plan.files.size))
                        addLog(LogLevel.GIT, "Pushing ${plan.files.size} files to $repoFullName...", tag = "GIT", projectId = projectId)
                        val pushRes = networkClient.createOrUpdateRepoAndPush(
                            owner = state.githubOwner,
                            repoName = repoName,
                            description = plan.summary,
                            token = state.githubToken,
                            files = plan.files
                        )
                        if (pushRes.ok) {
                            repoFullName = pushRes.repoFullName
                            commitUrl = pushRes.htmlUrl
                            addLog(LogLevel.SUCCESS, pushRes.message, tag = "GIT", projectId = projectId)
                            val run = networkClient.pollLatestWorkflowRun(state.githubOwner, repoName, state.githubToken)
                            if (run != null) {
                                workflowUrl = run.htmlUrl
                            }
                        } else {
                            finalStatus = BuildStatus.FAILED
                            pushMessage = pushRes.message
                            addLog(LogLevel.ERROR, pushRes.message, tag = "GIT", projectId = projectId)
                        }
                    } else {
                        addLog(LogLevel.WARN, "GitHub credentials not set — plan saved locally only.", tag = "GIT", projectId = projectId)
                    }

                    val finished = project.copy(
                        repoFullName = repoFullName.trimStart('/'),
                        status = finalStatus,
                        modelUsed = apiResult.modelUsed,
                        summary = plan.summary,
                        errorMessage = pushMessage,
                        filesCount = plan.files.size,
                        lastCommitUrl = commitUrl,
                        lastWorkflowUrl = workflowUrl,
                        updatedAt = now()
                    )
                    upsertProject(finished)
                    _uiState.update {
                        it.copy(
                            isBuilding = false,
                            editingProjectId = null,
                            buildSuccessBadge = if (finalStatus == BuildStatus.SUCCESS) "Built with ${apiResult.modelUsed}" else null,
                            statusBanner = if (finalStatus == BuildStatus.SUCCESS) "Build complete via ${apiResult.modelUsed}" else pushMessage
                        )
                    }
                    if (finalStatus == BuildStatus.SUCCESS) {
                        sfx.play(SfxType.BUILD_SUCCESS)
                    } else {
                        sfx.play(SfxType.WARNING_ERROR)
                    }
                }
            }
        }
    }

    fun diagnoseLatestErrors() {
        val state = _uiState.value
        if (state.isDiagnosing) return
        val recentErrors = state.logs
            .filter { it.level == LogLevel.ERROR || it.level == LogLevel.WARN }
            .takeLast(12)
            .joinToString("\n") { "[${it.timestamp}] ${it.tag}: ${it.message}" }
        if (recentErrors.isBlank()) {
            showBanner("No errors found in Live logs.")
            return
        }
        if (state.openRouterApiKey.isBlank()) {
            showBanner("Add your OpenRouter API key in Settings first.")
            return
        }

        _uiState.update { it.copy(isDiagnosing = true) }
        addLog(LogLevel.AI, "Running OpenRouter AI diagnostics via ${state.activeModel}...", tag = "DIAG")

        viewModelScope.launch {
            val res = networkClient.openRouterClient.generateWithFallback(
                apiKey = state.openRouterApiKey,
                startingModel = state.activeModel,
                autoFallbackEnabled = state.fallbackEnabled,
                mode = state.selectedMode,
                repoName = state.repoNameInput.ifBlank { "vortex-diagnostics" },
                userPrompt = "Diagnose these runtime/build errors concisely and suggest exact fixes:",
                workspaceConfig = state.workspaceConfig,
                isAutoFix = true,
                errorContext = recentErrors,
                modelPriorityOrder = state.modelPriorityOrder,
                timeoutOverrideSeconds = 120L,
                onModelSwitch = { fromModel, toModel, reason ->
                    addLog(LogLevel.WARN, "Diag fallback: $fromModel → $toModel ($reason)", tag = "FALLBACK")
                }
            )
            _uiState.update { it.copy(isDiagnosing = false) }
            when (res) {
                is ApiResult.Success -> {
                    addLog(LogLevel.AI, "Diagnostic (${res.modelUsed}): ${res.content.take(500)}", tag = "DIAG")
                    sfx.play(SfxType.BUILD_SUCCESS)
                }
                is ApiResult.Failure -> {
                    addLog(LogLevel.ERROR, "Diagnostics failed: ${res.message}", tag = "DIAG")
                    sfx.play(SfxType.WARNING_ERROR)
                }
            }
        }
    }

    fun selectLogFilter(filter: LogFilter) {
        _uiState.update { it.copy(activeLogFilter = filter) }
        sfx.play(SfxType.BUTTON_TAP)
    }

    fun clearProjectLogFilter() {
        _uiState.update { it.copy(activeProjectLogFilterId = null) }
    }

    fun clearLogs() {
        _uiState.update { it.copy(logs = emptyList(), activeProjectLogFilterId = null) }
        sfx.play(SfxType.BUTTON_TAP)
    }

    fun clearBanner() {
        _uiState.update { it.copy(statusBanner = null) }
    }

    fun deleteProject(projectId: String) {
        val updated = _uiState.value.projects.filterNot { it.id == projectId }
        prefs.saveProjects(updated)
        _uiState.update { it.copy(projects = updated, statusBanner = "Project removed") }
        sfx.play(SfxType.BUTTON_TAP)
    }

    fun editProject(project: VortexProject) {
        _uiState.update {
            it.copy(
                editingProjectId = project.id,
                selectedMode = project.mode,
                repoNameInput = project.repoName,
                promptInput = project.prompt,
                workspaceConfig = project.workspaceConfig,
                selectedTab = VortexTab.BUILD
            )
        }
        sfx.play(SfxType.BUTTON_TAP)
    }

    fun openProjectLogs(projectId: String) {
        _uiState.update {
            it.copy(
                activeProjectLogFilterId = projectId,
                activeLogFilter = LogFilter.ALL,
                selectedTab = VortexTab.LIVE
            )
        }
        sfx.play(SfxType.BUTTON_TAP)
    }

    fun downloadProjectApk(project: VortexProject, resetPartial: Boolean = false) {
        val state = _uiState.value
        val owner = state.githubOwner.trim().ifBlank {
            project.repoFullName.substringBefore("/", "")
        }
        if (owner.isBlank()) {
            showBanner("Set GitHub owner in Settings to download APKs.")
            return
        }
        downloadJob?.cancel()
        downloadJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    apkDownloadState = ApkDownloadState(
                        isDownloading = true,
                        projectId = project.id,
                        fileName = "${project.repoName}.apk",
                        statusMessage = "Starting download..."
                    )
                )
            }
            val result = apkDownloader.downloadLatestReleaseApk(
                owner = owner,
                repo = project.repoName,
                githubToken = state.githubToken,
                resetPartial = resetPartial
            ) { progress ->
                _uiState.update {
                    it.copy(
                        apkDownloadState = ApkDownloadState(
                            isDownloading = true,
                            projectId = project.id,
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
            when (result) {
                is ApkDownloadResult.Success -> {
                    val updated = project.copy(
                        apkCachedPath = result.file.absolutePath,
                        releaseTag = result.releaseTag,
                        updatedAt = now()
                    )
                    upsertProject(updated)
                    _uiState.update {
                        it.copy(
                            apkDownloadState = ApkDownloadState(
                                isDownloading = false,
                                projectId = project.id,
                                fileName = result.file.name,
                                completedFilePath = result.file.absolutePath,
                                statusMessage = "Downloaded ${result.releaseTag}"
                            ),
                            statusBanner = "APK ready: ${result.file.name}"
                        )
                    }
                    sfx.play(SfxType.BUILD_SUCCESS)
                }
                is ApkDownloadResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            apkDownloadState = ApkDownloadState(
                                isDownloading = false,
                                projectId = project.id,
                                errorMessage = result.message,
                                statusMessage = "Download failed"
                            ),
                            statusBanner = result.message
                        )
                    }
                    sfx.play(SfxType.WARNING_ERROR)
                }
            }
        }
    }

    fun cancelApkDownload() {
        apkDownloader.cancel()
        downloadJob?.cancel()
        _uiState.update { it.copy(apkDownloadState = ApkDownloadState()) }
    }

    fun installApk(filePath: String) {
        val file = File(filePath)
        if (!file.exists()) {
            showBanner("APK file not found.")
            return
        }
        try {
            val uri = FileProvider.getUriForFile(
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
            showBanner("Install launch failed: ${e.message ?: "error"}")
        }
    }

    private fun upsertProject(project: VortexProject) {
        _uiState.update { current ->
            val mutable = current.projects.toMutableList()
            val idx = mutable.indexOfFirst { it.id == project.id }
            if (idx >= 0) {
                mutable[idx] = project
            } else {
                mutable.add(0, project)
            }
            prefs.saveProjects(mutable)
            current.copy(projects = mutable)
        }
    }

    private fun showBanner(message: String) {
        _uiState.update { it.copy(statusBanner = message) }
    }

    private fun addLog(level: LogLevel, message: String, tag: String = level.tag, projectId: String? = null) {
        val entry = LogEntry(
            id = logIdSeq.getAndIncrement(),
            timestamp = now(),
            level = level,
            message = message,
            tag = tag,
            projectId = projectId
        )
        _uiState.update { current ->
            val next = (current.logs + entry).takeLast(500)
            current.copy(logs = next)
        }
    }

    private fun now(): String = timeFormat.format(Date())
}
