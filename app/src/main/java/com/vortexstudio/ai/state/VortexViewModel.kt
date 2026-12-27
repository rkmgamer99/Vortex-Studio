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
import com.vortexstudio.ai.model.AI
import com.vortexstudio.ai.model.ApkDownloadState
import com.vortexstudio.ai.model.BUILD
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
import com.vortexstudio.ai.model.ModLoader
import com.vortexstudio.ai.model.PluginPlatform
import com.vortexstudio.ai.model.ScriptRuntime
import com.vortexstudio.ai.model.SYSTEM
import com.vortexstudio.ai.model.TimeoutMode
import com.vortexstudio.ai.model.VortexDefaults
import com.vortexstudio.ai.model.VortexProject
import com.vortexstudio.ai.model.VortexTab
import com.vortexstudio.ai.model.WorkspaceBuildConfig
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
    private var buildJob: Job? = null

    private val _uiState = MutableStateFlow(
        VortexUiState(
            selectedMode = prefs.getSelectedMode(),
            activeModel = prefs.getActiveModel(),
            modelPriorityOrder = prefs.getModelPriorityOrder(),
            fallbackEnabled = prefs.isFallbackEnabled(),
            autoFixEnabled = prefs.isAutoFixEnabled(),
            sfxEnabled = prefs.isSfxEnabled(),
            timeoutMode = prefs.getTimeoutMode(),
            openRouterApiKey = prefs.getOpenRouterApiKey(),
            githubToken = prefs.getGitHubToken(),
            githubOwner = prefs.getGitHubOwner(),
            gradientTheme = prefs.getGradientTheme(),
            workspaceConfig = prefs.getWorkspaceConfig()
        )
    )
    val uiState: StateFlow<VortexUiState> = _uiState.asStateFlow()

    init {
        addLog("Vortex Studio initialized. Ready to forge high-performance systems.", LogLevel.INFO, tag = SYSTEM)
    }

    fun selectTab(tab: VortexTab) {
        sfx.play(SfxType.TAB_SWITCH)
        _uiState.update { it.copy(selectedTab = tab) }
    }

    fun selectMode(mode: BuildMode) {
        sfx.play(SfxType.BUTTON_TAP)
        prefs.setSelectedMode(mode)
        _uiState.update { it.copy(selectedMode = mode) }
        addLog("Switched build workspace to ${mode.label}", LogLevel.INFO, tag = SYSTEM)
    }

    fun setRepoName(name: String) {
        _uiState.update { it.copy(repoNameInput = name) }
    }

    fun setPrompt(prompt: String) {
        _uiState.update { it.copy(promptInput = prompt) }
    }

    fun setWorkspaceConfig(config: WorkspaceBuildConfig) {
        prefs.setWorkspaceConfig(config)
        _uiState.update { it.copy(workspaceConfig = config) }
    }

    fun updateWorkspaceConfig(transform: (WorkspaceBuildConfig) -> WorkspaceBuildConfig) {
        val updated = transform(_uiState.value.workspaceConfig)
        setWorkspaceConfig(updated)
    }

    fun setActiveModel(model: String) {
        val sanitized = VortexDefaults.sanitizeModel(model)
        prefs.setActiveModel(sanitized)
        _uiState.update { it.copy(activeModel = sanitized) }
        addLog("Active AI model switched to $sanitized", LogLevel.INFO, tag = AI)
    }

    fun setModelPriorityOrder(order: List<String>) {
        val sanitized = VortexDefaults.sanitizeModelOrder(order)
        prefs.setModelPriorityOrder(sanitized)
        _uiState.update { it.copy(modelPriorityOrder = sanitized) }
    }

    fun moveModelInPriorityOrder(model: String, moveUp: Boolean) {
        val current = _uiState.value.modelPriorityOrder.toMutableList()
        val index = current.indexOf(model)
        if (index == -1) return
        val targetIndex = if (moveUp) index - 1 else index + 1
        if (targetIndex in 0 until current.size) {
            val item = current.removeAt(index)
            current.add(targetIndex, item)
            setModelPriorityOrder(current)
        }
    }

    fun resetModelPriorityOrder() {
        val reset = prefs.resetModelPriorityOrder()
        _uiState.update { it.copy(modelPriorityOrder = reset) }
        addLog("AI model priority order reset to defaults.", LogLevel.INFO, tag = AI)
    }

    fun setFallbackEnabled(enabled: Boolean) {
        prefs.setFallbackEnabled(enabled)
        _uiState.update { it.copy(fallbackEnabled = enabled) }
    }

    fun setAutoFixEnabled(enabled: Boolean) {
        prefs.setAutoFixEnabled(enabled)
        _uiState.update { it.copy(autoFixEnabled = enabled) }
    }

    fun setSfxEnabled(enabled: Boolean) {
        prefs.setSfxEnabled(enabled)
        _uiState.update { it.copy(sfxEnabled = enabled) }
    }

    fun setTimeoutMode(mode: TimeoutMode) {
        prefs.setTimeoutMode(mode)
        _uiState.update { it.copy(timeoutMode = mode) }
    }

    fun setGradientTheme(theme: GradientThemeConfig) {
        prefs.setGradientTheme(theme)
        _uiState.update { it.copy(gradientTheme = theme) }
    }

    fun setOpenRouterApiKey(key: String) {
        prefs.setOpenRouterApiKey(key)
        _uiState.update { it.copy(openRouterApiKey = key) }
    }

    fun setGitHubToken(token: String) {
        prefs.setGitHubToken(token)
        _uiState.update { it.copy(githubToken = token) }
    }

    fun setGitHubOwner(owner: String) {
        prefs.setGitHubOwner(owner)
        _uiState.update { it.copy(githubOwner = owner) }
    }

    fun clearBanner() {
        _uiState.update { it.copy(statusBanner = null) }
    }

    fun clearSuccessBadge() {
        _uiState.update { it.copy(buildSuccessBadge = null) }
    }

    fun setLogFilter(filter: LogFilter) {
        _uiState.update { it.copy(activeLogFilter = filter) }
    }

    fun setProjectLogFilter(projectId: String?) {
        _uiState.update { it.copy(activeProjectLogFilterId = projectId) }
    }

    fun clearLogs() {
        _uiState.update { it.copy(logs = emptyList()) }
    }

    fun addLog(
        message: String,
        level: LogLevel = LogLevel.INFO,
        projectId: String? = null,
        tag: String = "AI"
    ) {
        val entry = LogEntry(
            id = logIdSeq.getAndIncrement(),
            timestamp = timeFormat.format(Date()),
            message = message,
            level = level,
            projectId = projectId,
            tag = tag
        )
        _uiState.update { it.copy(logs = it.logs + entry) }
    }

    fun testOpenRouterConnection() {
        val key = _uiState.value.openRouterApiKey
        val model = _uiState.value.activeModel
        viewModelScope.launch {
            _uiState.update { it.copy(isTestingOpenRouter = true) }
            addLog("Testing OpenRouter connectivity via $model...", LogLevel.INFO, tag = AI)
            val ping = networkClient.testOpenRouterConnection(key, model)
            val result = CredentialTestResult(ok = ping.ok, message = ping.message, latencyMs = ping.latencyMs)
            _uiState.update { it.copy(isTestingOpenRouter = false, openRouterTestResult = result) }
            if (ping.ok) {
                sfx.play(SfxType.BUILD_SUCCESS)
                addLog("OpenRouter connected successfully in ${ping.latencyMs}ms.", LogLevel.SUCCESS, tag = AI)
            } else {
                sfx.play(SfxType.WARNING_ERROR)
                addLog("OpenRouter connection failed: ${ping.message}", LogLevel.ERROR, tag = AI)
            }
        }
    }

    fun testGitHubConnection() {
        val token = _uiState.value.githubToken
        val owner = _uiState.value.githubOwner
        viewModelScope.launch {
            _uiState.update { it.copy(isTestingGitHub = true) }
            addLog("Validating GitHub token & account ($owner)...", LogLevel.INFO, tag = SYSTEM)
            val ping = networkClient.testGitHubConnection(token, owner)
            val result = CredentialTestResult(ok = ping.ok, message = ping.message, latencyMs = ping.latencyMs)
            _uiState.update { it.copy(isTestingGitHub = false, githubTestResult = result) }
            if (ping.ok) {
                sfx.play(SfxType.BUILD_SUCCESS)
                addLog("GitHub connected: ${ping.message}", LogLevel.SUCCESS, tag = SYSTEM)
            } else {
                sfx.play(SfxType.WARNING_ERROR)
                addLog("GitHub connection failed: ${ping.message}", LogLevel.ERROR, tag = SYSTEM)
            }
        }
    }

    fun startBuild() {
        val state = _uiState.value
        val repoName = state.repoNameInput.trim()
        val prompt = state.promptInput.trim()
        val apiKey = state.openRouterApiKey.trim()
        val githubToken = state.githubToken.trim()
        val githubOwner = state.githubOwner.trim()

        if (repoName.isBlank()) {
            _uiState.update { it.copy(statusBanner = "Project repository name cannot be blank.") }
            sfx.play(SfxType.WARNING_ERROR)
            return
        }
        if (prompt.isBlank()) {
            _uiState.update { it.copy(statusBanner = "Please enter a prompt describing your project.") }
            sfx.play(SfxType.WARNING_ERROR)
            return
        }
        if (apiKey.isBlank()) {
            _uiState.update { it.copy(statusBanner = "OpenRouter API key is required. Check Settings.") }
            sfx.play(SfxType.WARNING_ERROR)
            return
        }

        val projectId = UUID.randomUUID().toString()
        val project = VortexProject(
            id = projectId,
            name = repoName,
            mode = state.selectedMode,
            prompt = prompt,
            status = BuildStatus.BUILDING,
            workspaceConfig = state.workspaceConfig,
            repoFullName = if (githubOwner.isNotBlank()) "$githubOwner/$repoName" else repoName,
            createdAt = System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis()
        )

        _uiState.update {
            it.copy(
                isBuilding = true,
                projects = listOf(project) + it.projects.filterNot { p -> p.id == projectId },
                statusBanner = "Initiating synthesis for ${project.name}...",
                selectedTab = VortexTab.LIVE
            )
        }
        sfx.play(SfxType.BUILD_START)
        addLog("Beginning code synthesis for project '${project.name}' [${project.mode.label}]", LogLevel.INFO, projectId, tag = AI)

        buildJob?.cancel()
        buildJob = viewModelScope.launch {
            val genResult = networkClient.openRouterClient.generateWithFallback(
                apiKey = apiKey,
                startingModel = state.activeModel,
                autoFallbackEnabled = state.fallbackEnabled,
                mode = state.selectedMode,
                repoName = repoName,
                userPrompt = prompt,
                workspaceConfig = state.workspaceConfig,
                modelPriorityOrder = state.modelPriorityOrder,
                onAttemptStart = { model, timeout, attempt, total ->
                    addLog("AI Synthesis Attempt $attempt/$total using $model (timeout: ${timeout}s)...", LogLevel.INFO, projectId, tag = AI)
                },
                onModelFailed = { model, code, reason ->
                    addLog("Model $model failed ($code): $reason", LogLevel.WARNING, projectId, tag = AI)
                },
                onModelSwitch = { from, to, reason ->
                    addLog("Fallback triggered: switching from $from to $to ($reason)", LogLevel.INFO, projectId, tag = AI)
                }
            )

            when (genResult) {
                is ApiResult.Success -> {
                    addLog("Code generated successfully using ${genResult.modelUsed} in ${genResult.latencyMs}ms.", LogLevel.SUCCESS, projectId, tag = AI)
                    updateProject(project.copy(status = BuildStatus.SUCCESS, updatedAt = System.currentTimeMillis()))
                    _uiState.update {
                        it.copy(
                            isBuilding = false,
                            buildSuccessBadge = "Synthesized via ${genResult.modelUsed}",
                            statusBanner = "Project ${project.name} built successfully!"
                        )
                    }
                    sfx.play(SfxType.BUILD_SUCCESS)
                }
                is ApiResult.Failure -> {
                    addLog("Build failed: ${genResult.message}", LogLevel.ERROR, projectId, tag = AI)
                    updateProject(project.copy(status = BuildStatus.FAILED, lastError = genResult.message, updatedAt = System.currentTimeMillis()))
                    _uiState.update {
                        it.copy(
                            isBuilding = false,
                            statusBanner = "Build failed: ${genResult.message}"
                        )
                    }
                    sfx.play(SfxType.WARNING_ERROR)
                }
            }
        }
    }

    fun cancelBuild() {
        buildJob?.cancel()
        buildJob = null
        _uiState.update { it.copy(isBuilding = false, statusBanner = "Build cancelled by user.") }
        addLog("Build operation cancelled by user.", LogLevel.WARNING, tag = SYSTEM)
    }

    fun updateProject(project: VortexProject) {
        _uiState.update {
            it.copy(projects = it.projects.map { p -> if (p.id == project.id) project else p })
        }
    }

    fun deleteProject(projectId: String) {
        _uiState.update {
            it.copy(projects = it.projects.filterNot { p -> p.id == projectId })
        }
        addLog("Project deleted.", LogLevel.INFO, projectId, tag = SYSTEM)
    }

    fun downloadApk(projectId: String) {
        val project = _uiState.value.projects.firstOrNull { it.id == projectId } ?: return
        val repoFullName = project.repoFullName
        if (repoFullName.isBlank()) {
            addLog("Cannot download APK: GitHub repository name is missing.", LogLevel.ERROR, projectId, tag = BUILD)
            return
        }
        val parts = repoFullName.split("/")
        val owner = if (parts.size >= 2) parts[0] else prefs.getGitHubOwner()
        val repo = if (parts.size >= 2) parts[1] else repoFullName
        val token = prefs.getGitHubToken()

        downloadJob?.cancel()
        downloadJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    apkDownloadState = ApkDownloadState(
                        isDownloading = true,
                        projectId = projectId,
                        fileName = "$repo.apk",
                        statusMessage = "Connecting to GitHub Releases..."
                    )
                )
            }
            addLog("Searching for release APK asset in $owner/$repo...", LogLevel.INFO, projectId, tag = BUILD)

            val result = apkDownloader.downloadLatestReleaseApk(
                owner = owner,
                repo = repo,
                githubToken = token,
                onProgress = { progress ->
                    _uiState.update {
                        it.copy(
                            apkDownloadState = it.apkDownloadState.copy(
                                projectId = projectId,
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
                    addLog("APK downloaded successfully: ${result.file.name} (${result.releaseTag})", LogLevel.SUCCESS, projectId, tag = BUILD)
                    updateProject(
                        project.copy(
                            apkCachedPath = result.file.absolutePath,
                            releaseTag = result.releaseTag,
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                    _uiState.update {
                        it.copy(
                            apkDownloadState = it.apkDownloadState.copy(
                                isDownloading = false,
                                projectId = projectId,
                                fileName = result.file.name,
                                completedFilePath = result.file.absolutePath,
                                statusMessage = "Downloaded ${result.file.name}"
                            ),
                            statusBanner = "APK ready to install!"
                        )
                    }
                    sfx.play(SfxType.BUILD_SUCCESS)
                }
                is ApkDownloadResult.Failure -> {
                    addLog("APK download failed: ${result.message}", LogLevel.ERROR, projectId, tag = BUILD)
                    _uiState.update {
                        it.copy(
                            apkDownloadState = it.apkDownloadState.copy(
                                isDownloading = false,
                                projectId = projectId,
                                error = result.message,
                                statusMessage = "Download failed: ${result.message}"
                            )
                        )
                    }
                    sfx.play(SfxType.WARNING_ERROR)
                }
            }
        }
    }

    fun openApk(file: File) {
        try {
            val uri: Uri = FileProvider.getUriForFile(
                appContext,
                "${appContext.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            appContext.startActivity(intent)
        } catch (e: Exception) {
            addLog("Failed to launch package installer: ${e.message}", LogLevel.ERROR, tag = SYSTEM)
        }
    }
}
