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
import com.vortexstudio.ai.model.LogEntry
import com.vortexstudio.ai.model.LogFilter
import com.vortexstudio.ai.model.LogLevel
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
        appendLog(LogLevel.INFO, "Vortex Studio initialized. Ready to forge architectures.")
    }

    fun selectTab(tab: VortexTab) {
        sfx.play(SfxType.TAB_SWITCH)
        _uiState.update { it.copy(selectedTab = tab) }
    }

    fun selectWorkspaceGroup(group: WorkspaceGroup) {
        val targetMode = when (group) {
            WorkspaceGroup.MINECRAFT_PLUGIN -> BuildMode.PLUGIN
            WorkspaceGroup.MINECRAFT_MOD -> BuildMode.MOD
            WorkspaceGroup.APP_GAME -> BuildMode.ANDROID_APP
            WorkspaceGroup.SCRIPT_AUTOMATION -> BuildMode.SCRIPT
            WorkspaceGroup.MY_EDITION -> BuildMode.MY_EDITION
        }
        selectMode(targetMode)
    }

    fun selectMode(mode: BuildMode) {
        sfx.play(SfxType.BUTTON_TAP)
        _uiState.update { it.copy(selectedMode = mode) }
    }

    fun setRepoName(name: String) {
        _uiState.update { it.copy(repoNameInput = name) }
    }

    fun setPrompt(prompt: String) {
        _uiState.update { it.copy(promptInput = prompt) }
    }

    fun setActiveModel(model: String) {
        val sanitized = VortexDefaults.sanitizeModel(model)
        prefs.setActiveModel(sanitized)
        _uiState.update { it.copy(activeModel = sanitized) }
        appendLog(LogLevel.INFO, "Active AI model set to: $sanitized")
    }

    fun moveModelOrder(fromIndex: Int, toIndex: Int) {
        val current = _uiState.value.modelPriorityOrder.toMutableList()
        if (fromIndex in current.indices && toIndex in current.indices) {
            val item = current.removeAt(fromIndex)
            current.add(toIndex, item)
            prefs.setModelPriorityOrder(current)
            _uiState.update { it.copy(modelPriorityOrder = current) }
        }
    }

    fun resetModelOrder() {
        val defaults = VortexDefaults.availableModels
        prefs.setModelPriorityOrder(defaults)
        _uiState.update { it.copy(modelPriorityOrder = defaults) }
        appendLog(LogLevel.INFO, "AI model priority reset to default ranking.")
    }

    fun toggleFallback() {
        val next = !_uiState.value.fallbackEnabled
        prefs.setFallbackEnabled(next)
        _uiState.update { it.copy(fallbackEnabled = next) }
        appendLog(LogLevel.INFO, "Auto-fallback set to: $next")
    }

    fun toggleAutoFix() {
        val next = !_uiState.value.autoFixEnabled
        prefs.setAutoFixEnabled(next)
        _uiState.update { it.copy(autoFixEnabled = next) }
        appendLog(LogLevel.INFO, "Auto-fix set to: $next")
    }

    fun toggleSfx() {
        val next = !_uiState.value.sfxEnabled
        prefs.setSfxEnabled(next)
        _uiState.update { it.copy(sfxEnabled = next) }
    }

    fun playSfxPreview(type: SfxType) {
        sfx.play(type, force = true)
    }

    fun setTimeoutMode(mode: TimeoutMode) {
        prefs.setTimeoutMode(mode)
        _uiState.update { it.copy(timeoutMode = mode) }
        appendLog(LogLevel.INFO, "Timeout mode updated: ${mode.label}")
    }

    fun cycleTimeoutMode() {
        val entries = TimeoutMode.entries
        val currentIdx = entries.indexOf(_uiState.value.timeoutMode)
        val next = entries[(currentIdx + 1) % entries.size]
        setTimeoutMode(next)
    }

    fun setGradientTheme(primaryHex: String, secondaryHex: String) {
        prefs.setGradientTheme(primaryHex, secondaryHex)
        val updated = prefs.getGradientTheme()
        _uiState.update { it.copy(gradientTheme = updated) }
        appendLog(LogLevel.INFO, "Gradient theme applied: ${updated.primaryHex} -> ${updated.secondaryHex}")
    }

    fun saveCredentials(geminiKey: String, gitHubToken: String, gitHubOwner: String) {
        val cleanKey = geminiKey.trim()
        val cleanToken = gitHubToken.trim()
        val cleanOwner = gitHubOwner.trim().removePrefix("@")
        prefs.setGeminiApiKey(cleanKey)
        prefs.setGitHubToken(cleanToken)
        prefs.setGitHubOwner(cleanOwner)
        _uiState.update {
            it.copy(
                geminiApiKey = cleanKey,
                githubToken = cleanToken,
                githubOwner = cleanOwner,
                statusBanner = "Credentials saved"
            )
        }
        appendLog(LogLevel.INFO, "Credentials successfully saved and trimmed.")
    }

    fun testGemini(apiKey: String) {
        val clean = apiKey.trim().ifBlank { _uiState.value.geminiApiKey }
        if (clean.isBlank()) {
            _uiState.update {
                it.copy(
                    geminiTestResult = CredentialTestResult(false, "Gemini API key is blank"),
                    statusBanner = "Please enter a Gemini API key"
                )
            }
            return
        }

        _uiState.update { it.copy(isTestingGemini = true, geminiTestResult = null) }
        viewModelScope.launch {
            val ping = networkClient.testGeminiConnection(clean, _uiState.value.activeModel)
            val result = CredentialTestResult(ping.ok, ping.message, ping.latencyMs)
            _uiState.update { it.copy(isTestingGemini = false, geminiTestResult = result) }
            if (ping.ok) {
                sfx.play(SfxType.BUILD_SUCCESS)
                appendLog(LogLevel.API, "Gemini connection verified (${ping.latencyMs}ms)")
            } else {
                sfx.play(SfxType.WARNING_ERROR)
                appendLog(LogLevel.ERROR, "Gemini test failed: ${ping.message}")
            }
        }
    }

    fun testGitHub(token: String) {
        val clean = token.trim().ifBlank { _uiState.value.githubToken }
        if (clean.isBlank()) {
            _uiState.update {
                it.copy(
                    githubTestResult = CredentialTestResult(false, "GitHub token is blank"),
                    statusBanner = "Please enter a GitHub Personal Access Token"
                )
            }
            return
        }

        _uiState.update { it.copy(isTestingGitHub = true, githubTestResult = null) }
        viewModelScope.launch {
            val ping = networkClient.testGitHubConnection(clean)
            val result = CredentialTestResult(ping.ok, ping.message, ping.latencyMs, ping.githubLogin ?: "")
            _uiState.update {
                it.copy(
                    isTestingGitHub = false,
                    githubTestResult = result,
                    githubOwner = if (ping.ok && ping.githubLogin != null && it.githubOwner.isBlank()) ping.githubLogin else it.githubOwner
                )
            }
            if (ping.ok) {
                sfx.play(SfxType.BUILD_SUCCESS)
                appendLog(LogLevel.API, "GitHub connection verified (${ping.latencyMs}ms)")
            } else {
                sfx.play(SfxType.WARNING_ERROR)
                appendLog(LogLevel.ERROR, "GitHub test failed: ${ping.message}")
            }
        }
    }

    fun updateWorkspaceConfig(updater: (WorkspaceBuildConfig) -> WorkspaceBuildConfig) {
        val current = _uiState.value.workspaceConfig
        val updated = updater(current)
        prefs.saveWorkspaceConfig(updated)
        _uiState.update { it.copy(workspaceConfig = updated) }
    }

    fun setPluginPlatform(platform: PluginPlatform) = updateWorkspaceConfig { it.copy(pluginPlatform = platform) }
    fun setModLoader(loader: ModLoader) = updateWorkspaceConfig { it.copy(modLoader = loader) }
    fun setMinecraftVersion(version: String) = updateWorkspaceConfig { it.copy(minecraftVersion = version) }
    fun setScriptRuntime(runtime: ScriptRuntime) = updateWorkspaceConfig { it.copy(scriptRuntime = runtime) }
    fun setGodotPreset(preset: GodotGamePreset) = updateWorkspaceConfig { it.copy(godotPreset = preset) }
    fun setGodotGraphicsTier(tier: GodotGraphicsTier) = updateWorkspaceConfig { it.copy(godotGraphicsTier = tier) }
    fun toggleGodotRealism(preset: GodotRealismPreset) = updateWorkspaceConfig {
        val next = it.godotRealismPresets.toMutableSet()
        if (!next.add(preset)) next.remove(preset)
        it.copy(godotRealismPresets = next)
    }

    fun applyStarterPrompt() {
        val starter = _uiState.value.workspaceConfig.godotPreset.starterPrompt
        _uiState.update { it.copy(promptInput = starter) }
        sfx.play(SfxType.BUTTON_TAP)
    }

    fun startBuild() {
        val state = _uiState.value
        val repo = state.repoNameInput.trim()
        val prompt = state.promptInput.trim()
        if (repo.isBlank() || prompt.isBlank()) {
            _uiState.update { it.copy(statusBanner = "Repository name and prompt are required") }
            sfx.play(SfxType.WARNING_ERROR)
            return
        }
        if (state.geminiApiKey.isBlank()) {
            _uiState.update { it.copy(statusBanner = "Gemini API key missing in Settings") }
            sfx.play(SfxType.WARNING_ERROR)
            return
        }

        val projectId = state.editingProjectId ?: UUID.randomUUID().toString()
        val project = VortexProject(
            id = projectId,
            repoName = repo,
            prompt = prompt,
            mode = state.selectedMode,
            status = BuildStatus.BUILDING,
            createdAt = System.currentTimeMillis(),
            workspaceConfig = state.workspaceConfig
        )

        saveOrUpdateProject(project)
        _uiState.update { it.copy(isBuilding = true, statusBanner = "Architecting project with AI...") }
        sfx.play(SfxType.BUILD_START)
        appendLog(LogLevel.BUILD, "Initiated build for $repo [${project.mode.shortLabel}]", projectId)

        viewModelScope.launch {
            val apiRes = networkClient.geminiClient.generateWithFallback(
                apiKey = state.geminiApiKey,
                startingModel = state.activeModel,
                autoFallbackEnabled = state.fallbackEnabled,
                mode = state.selectedMode,
                repoName = repo,
                prompt = prompt,
                workspaceConfig = state.workspaceConfig,
                modelPriorityOrder = state.modelPriorityOrder,
                onAttemptStart = { m, timeout, idx, total ->
                    appendLog(LogLevel.API, "Attempt $idx/$total using model: $m (timeout ${timeout}s)", projectId)
                },
                onModelFailed = { m, code, reason ->
                    appendLog(LogLevel.WARN, "Model $m returned $code: $reason", projectId)
                },
                onModelSwitch = { from, to, reason ->
                    appendLog(LogLevel.WARN, "Fallback triggered: $from -> $to ($reason)", projectId)
                }
            )

            when (apiRes) {
                is ApiResult.Success -> {
                    appendLog(LogLevel.SUCCESS, "AI Plan received via ${apiRes.modelUsed} in ${apiRes.latencyMs}ms", projectId)
                    val plan = networkClient.parsePlan(apiRes.content)
                    appendLog(LogLevel.BUILD, "Generated ${plan.files.size} source files. Pushing to GitHub...", projectId)

                    if (state.githubToken.isNotBlank() && state.githubOwner.isNotBlank()) {
                        val push = networkClient.createOrUpdateRepoAndPushFiles(
                            githubToken = state.githubToken,
                            owner = state.githubOwner,
                            repoName = repo,
                            files = plan.files,
                            commitMessage = "Vortex Studio AI Auto-Forge: ${project.mode.label}"
                        )
                        if (push.ok) {
                            val finishedProj = project.copy(
                                status = BuildStatus.SUCCESS,
                                filesCount = plan.files.size,
                                githubUrl = push.htmlUrl
                            )
                            saveOrUpdateProject(finishedProj)
                            _uiState.update {
                                it.copy(
                                    isBuilding = false,
                                    buildSuccessBadge = "Built & Pushed ${plan.files.size} files",
                                    statusBanner = "Build Complete!"
                                )
                            }
                            sfx.play(SfxType.BUILD_SUCCESS)
                            appendLog(LogLevel.SUCCESS, "Pushed repository: ${push.repoFullName}", projectId)
                        } else {
                            val failedProj = project.copy(status = BuildStatus.FAILED, filesCount = plan.files.size)
                            saveOrUpdateProject(failedProj)
                            _uiState.update { it.copy(isBuilding = false, statusBanner = push.message) }
                            sfx.play(SfxType.WARNING_ERROR)
                            appendLog(LogLevel.ERROR, "GitHub push failed: ${push.message}", projectId)
                        }
                    } else {
                        val finishedProj = project.copy(status = BuildStatus.SUCCESS, filesCount = plan.files.size)
                        saveOrUpdateProject(finishedProj)
                        _uiState.update {
                            it.copy(
                                isBuilding = false,
                                buildSuccessBadge = "Plan ready (${plan.files.size} files)",
                                statusBanner = "AI Generation Finished (GitHub token skipped)"
                            )
                        }
                        sfx.play(SfxType.BUILD_SUCCESS)
                    }
                }
                is ApiResult.Failure -> {
                    val failedProj = project.copy(status = BuildStatus.FAILED)
                    saveOrUpdateProject(failedProj)
                    _uiState.update { it.copy(isBuilding = false, statusBanner = "Generation failed: ${apiRes.message}") }
                    sfx.play(SfxType.WARNING_ERROR)
                    appendLog(LogLevel.ERROR, "Build failed on ${apiRes.modelAttempted}: ${apiRes.message}", projectId)
                }
            }
        }
    }

    fun downloadApk(project: VortexProject, resetPartial: Boolean = false) {
        val token = _uiState.value.githubToken
        val owner = _uiState.value.githubOwner
        if (owner.isBlank()) {
            _uiState.update { it.copy(statusBanner = "GitHub owner username missing in Settings") }
            return
        }

        downloadJob?.cancel()
        downloadJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    apkDownloadState = ApkDownloadState(
                        isDownloading = true,
                        currentRepo = project.repoName,
                        message = "Connecting to GitHub Releases..."
                    )
                )
            }

            val result = apkDownloader.downloadLatestReleaseApk(
                owner = owner,
                repo = project.repoName,
                githubToken = token,
                resetPartial = resetPartial,
                onProgress = { p ->
                    val ratio = if (p.totalBytes > 0) p.bytesDownloaded.toFloat() / p.totalBytes else 0f
                    _uiState.update {
                        it.copy(
                            apkDownloadState = it.apkDownloadState.copy(
                                bytesDownloaded = p.bytesDownloaded,
                                totalBytes = p.totalBytes,
                                progressRatio = ratio,
                                message = p.statusMessage
                            )
                        )
                    }
                }
            )

            when (result) {
                is ApkDownloadResult.Success -> {
                    val updatedProj = project.copy(apkDownloadedPath = result.file.absolutePath)
                    saveOrUpdateProject(updatedProj)
                    _uiState.update {
                        it.copy(
                            apkDownloadState = ApkDownloadState(isDownloading = false),
                            statusBanner = "Downloaded ${result.file.name}"
                        )
                    }
                    sfx.play(SfxType.BUILD_SUCCESS)
                    appendLog(LogLevel.SUCCESS, "APK successfully downloaded: ${result.file.name}", project.id)
                }
                is ApkDownloadResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            apkDownloadState = ApkDownloadState(
                                isDownloading = false,
                                isError = true,
                                errorDetails = result.message
                            ),
                            statusBanner = result.message
                        )
                    }
                    sfx.play(SfxType.WARNING_ERROR)
                    appendLog(LogLevel.ERROR, "APK download failed: ${result.message}", project.id)
                }
            }
        }
    }

    fun pauseDownload() {
        apkDownloader.cancel()
        downloadJob?.cancel()
        _uiState.update { it.copy(apkDownloadState = ApkDownloadState(isDownloading = false)) }
    }

    fun dismissDownloadError() {
        _uiState.update { it.copy(apkDownloadState = ApkDownloadState()) }
    }

    fun installApk(file: File) {
        if (!file.exists()) {
            _uiState.update { it.copy(statusBanner = "APK file not found on device") }
            return
        }
        try {
            val uri = FileProvider.getUriForFile(appContext, "${appContext.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION
            }
            appContext.startActivity(intent)
        } catch (e: Exception) {
            _uiState.update { it.copy(statusBanner = "Failed to start installer: ${e.message}") }
        }
    }

    fun getCachedApk(repoName: String): File? = apkDownloader.getCachedApkForRepo(repoName)
    fun getPartialBytes(repoName: String): Long = apkDownloader.getPartialBytes(repoName)
    fun resolveFullRepo(project: VortexProject): String {
        val owner = _uiState.value.githubOwner.ifBlank { "vortex" }
        return "$owner/${project.repoName}"
    }

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0) return "0 B"
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        return if (mb >= 1.0) String.format(Locale.US, "%.1f MB", mb) else String.format(Locale.US, "%.1f KB", kb)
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

    fun clearBanner() {
        _uiState.update { it.copy(statusBanner = null) }
    }

    fun clearSuccessBadge() {
        _uiState.update { it.copy(buildSuccessBadge = null) }
    }

    fun deleteProject(id: String) {
        val updated = _uiState.value.projects.filter { it.id != id }
        prefs.saveProjects(updated)
        _uiState.update { it.copy(projects = updated) }
    }

    fun openProjectInBuild(project: VortexProject) {
        _uiState.update {
            it.copy(
                selectedTab = VortexTab.BUILD,
                selectedMode = project.mode,
                repoNameInput = project.repoName,
                promptInput = project.prompt,
                editingProjectId = project.id,
                workspaceConfig = project.workspaceConfig
            )
        }
    }

    private fun saveOrUpdateProject(project: VortexProject) {
        val current = _uiState.value.projects.toMutableList()
        val idx = current.indexOfFirst { it.id == project.id }
        if (idx >= 0) {
            current[idx] = project
        } else {
            current.add(0, project)
        }
        prefs.saveProjects(current)
        _uiState.update { it.copy(projects = current) }
    }

    private fun appendLog(level: LogLevel, message: String, projectId: String? = null) {
        val entry = LogEntry(
            id = logIdSeq.getAndIncrement(),
            timestamp = timeFormat.format(Date()),
            level = level,
            message = message,
            projectId = projectId
        )
        _uiState.update {
            val nextLogs = it.logs + entry
            it.copy(logs = if (nextLogs.size > 500) nextLogs.takeLast(500) else nextLogs)
        }
    }
}
