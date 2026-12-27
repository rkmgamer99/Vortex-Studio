package com.vortexstudio.ai.state

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vortexstudio.ai.audio.SfxType
import com.vortexstudio.ai.audio.SoundEffectsManager
import com.vortexstudio.ai.data.ApiResult
import com.vortexstudio.ai.data.ApkDownloadResult
import com.vortexstudio.ai.data.ApkDownloader
import com.vortexstudio.ai.data.NetworkClient
import com.vortexstudio.ai.data.ProjectTemplateGenerator
import com.vortexstudio.ai.data.VortexPreferences
import com.vortexstudio.ai.model.ApkDownloadState
import com.vortexstudio.ai.model.BuildMode
import com.vortexstudio.ai.model.BuildStatus
import com.vortexstudio.ai.model.GradientThemeConfig
import com.vortexstudio.ai.model.LogEntry
import com.vortexstudio.ai.model.LogFilter
import com.vortexstudio.ai.model.LogLevel
import com.vortexstudio.ai.model.TimeoutMode
import com.vortexstudio.ai.model.VortexDefaults
import com.vortexstudio.ai.model.VortexProject
import com.vortexstudio.ai.model.VortexTab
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
            activeModel = prefs.getActiveModel(),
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
            "Model: ${_uiState.value.activeModel} | Auto-Fallback: ${onOff(_uiState.value.fallbackEnabled)} | Auto-Fix: ${onOff(_uiState.value.autoFixEnabled)}"
        )
        appendLog(
            LogLevel.INFO,
            "Mode Timeouts: My Edition (Launcher) = 1800s (30m) | All Other Modes = 600s (10m)"
        )
        appendLog(
            LogLevel.INFO,
            "UI Sound Effects (SFX): ${onOff(_uiState.value.sfxEnabled)} | Persistent Keystore CI: ACTIVE"
        )
        if (_uiState.value.geminiApiKey.isBlank()) {
            appendLog(LogLevel.WARN, "Gemini API key missing — add it in Settings before running AI builds.")
        }
    }

    fun selectTab(tab: VortexTab) {
        if (_uiState.value.selectedTab != tab) {
            sfx.play(SfxType.TAB_SWITCH)
            _uiState.update { it.copy(selectedTab = tab) }
        }
    }

    fun selectMode(mode: BuildMode) {
        sfx.play(SfxType.BUTTON_TAP)
        val timeoutMode = if (mode == BuildMode.MY_EDITION) TimeoutMode.LAUNCHER else TimeoutMode.STANDARD
        prefs.setTimeoutMode(timeoutMode)
        _uiState.update {
            it.copy(
                selectedMode = mode,
                timeoutMode = timeoutMode
            )
        }
        appendLog(
            LogLevel.INFO,
            "Mode switched to ${mode.label} | Timeout: ${mode.timeoutLabel}" +
                if (mode.requiresPersistentKeystore) " | Persistent Keystore CI: ON" else ""
        )
    }

    fun updateRepoName(value: String) {
        _uiState.update { it.copy(repoNameInput = value) }
    }

    fun updatePrompt(value: String) {
        _uiState.update { it.copy(promptInput = value) }
    }

    fun clearForm() {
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

    fun clearBanner() {
        _uiState.update { it.copy(statusBanner = null) }
    }

    fun dismissSuccessBadge() {
        _uiState.update { it.copy(buildSuccessBadge = null) }
    }

    fun notify(message: String) {
        _uiState.update { it.copy(statusBanner = message) }
    }

    fun selectActiveModel(model: String) {
        sfx.play(SfxType.BUTTON_TAP)
        val sanitized = VortexDefaults.sanitizeModel(model)
        prefs.setActiveModel(sanitized)
        _uiState.update { it.copy(activeModel = sanitized, statusBanner = "Active model: $sanitized") }
        appendLog(LogLevel.INFO, "Manual model selected: $sanitized")
    }

    fun toggleFallback() {
        sfx.play(SfxType.BUTTON_TAP)
        val next = !_uiState.value.fallbackEnabled
        prefs.setFallbackEnabled(next)
        _uiState.update {
            it.copy(
                fallbackEnabled = next,
                statusBanner = "Auto-Fallback Models: ${onOff(next)}"
            )
        }
        appendLog(LogLevel.INFO, "Auto-Fallback Models set to ${onOff(next)}")
    }

    fun toggleAutoFix() {
        sfx.play(SfxType.BUTTON_TAP)
        val next = !_uiState.value.autoFixEnabled
        prefs.setAutoFixEnabled(next)
        _uiState.update {
            it.copy(
                autoFixEnabled = next,
                statusBanner = "Auto-Fix on Build Error: ${onOff(next)}"
            )
        }
        appendLog(LogLevel.INFO, "Auto-Fix on Build Error set to ${onOff(next)}")
    }

    fun toggleSfx() {
        val next = !_uiState.value.sfxEnabled
        prefs.setSfxEnabled(next)
        _uiState.update {
            it.copy(
                sfxEnabled = next,
                statusBanner = "UI Sound Effects: ${onOff(next)}"
            )
        }
        if (next) {
            sfx.play(SfxType.BUTTON_TAP, force = true)
        }
        appendLog(LogLevel.INFO, "UI Sound Effects (SFX) set to ${onOff(next)}")
    }

    fun testSfx() {
        sfx.play(SfxType.BUILD_SUCCESS, force = true)
        _uiState.update { it.copy(statusBanner = "Playing UI SFX preview chime") }
        appendLog(LogLevel.INFO, "SFX preview played (procedural WAV / ToneGenerator)")
    }

    fun selectTimeoutMode(mode: TimeoutMode) {
        sfx.play(SfxType.BUTTON_TAP)
        prefs.setTimeoutMode(mode)
        _uiState.update { it.copy(timeoutMode = mode) }
        appendLog(
            LogLevel.INFO,
            "Timeout preference indicator: ${mode.label} (${mode.seconds}s). Note: My Edition always uses 1800s, others use 600s."
        )
    }

    fun cycleTimeoutMode() {
        val next = if (_uiState.value.timeoutMode == TimeoutMode.STANDARD) TimeoutMode.LAUNCHER else TimeoutMode.STANDARD
        selectTimeoutMode(next)
    }

    fun saveCredentials(geminiKey: String, githubToken: String) {
        sfx.play(SfxType.BUTTON_TAP)
        prefs.setGeminiApiKey(geminiKey)
        prefs.setGitHubToken(githubToken)
        _uiState.update {
            it.copy(
                geminiApiKey = geminiKey.trim(),
                githubToken = githubToken.trim(),
                statusBanner = "Credentials saved securely"
            )
        }
        appendLog(LogLevel.OK, "Credentials saved (Gemini key & GitHub token)")
    }

    fun testGeminiKey(keyOverride: String? = null) {
        val key = (keyOverride ?: _uiState.value.geminiApiKey).trim()
        if (key.isBlank()) {
            sfx.play(SfxType.WARNING_ERROR)
            _uiState.update { it.copy(statusBanner = "Enter a Gemini API key first") }
            return
        }
        sfx.play(SfxType.BUTTON_TAP)
        prefs.setGeminiApiKey(key)
        _uiState.update { it.copy(geminiApiKey = key, isTestingGemini = true) }
        viewModelScope.launch {
            appendLog(LogLevel.API, "Testing Gemini API key...")
            val result = networkClient.verifyGeminiKey(key)
            _uiState.update { it.copy(isTestingGemini = false) }
            if (result.ok) {
                sfx.play(SfxType.BUILD_SUCCESS)
                appendLog(LogLevel.OK, "Gemini API verified (${result.latencyMs}ms, HTTP ${result.statusCode})")
                _uiState.update { it.copy(statusBanner = "Gemini API connected (${result.latencyMs}ms)") }
            } else {
                sfx.play(SfxType.WARNING_ERROR)
                appendLog(LogLevel.ERR, "Gemini verification failed: HTTP ${result.statusCode} — ${result.message}")
                _uiState.update { it.copy(statusBanner = "Gemini test failed: ${result.message}") }
            }
        }
    }

    fun testGitHubToken(tokenOverride: String? = null) {
        val token = (tokenOverride ?: _uiState.value.githubToken).trim()
        if (token.isBlank()) {
            sfx.play(SfxType.WARNING_ERROR)
            _uiState.update { it.copy(statusBanner = "Enter a GitHub token first") }
            return
        }
        sfx.play(SfxType.BUTTON_TAP)
        prefs.setGitHubToken(token)
        _uiState.update { it.copy(githubToken = token, isTestingGitHub = true) }
        viewModelScope.launch {
            appendLog(LogLevel.API, "Verifying GitHub token...")
            val result = networkClient.verifyGitHubToken(token)
            _uiState.update { it.copy(isTestingGitHub = false) }
            if (result.ok) {
                sfx.play(SfxType.BUILD_SUCCESS)
                val login = result.githubLogin.orEmpty()
                if (login.isNotBlank()) {
                    prefs.setGitHubOwner(login)
                }
                _uiState.update {
                    it.copy(
                        githubOwner = if (login.isNotBlank()) login else it.githubOwner,
                        statusBanner = result.message
                    )
                }
                appendLog(LogLevel.OK, "GitHub verified: ${result.message} (${result.latencyMs}ms)")
            } else {
                sfx.play(SfxType.WARNING_ERROR)
                appendLog(LogLevel.ERR, "GitHub verification failed: HTTP ${result.statusCode} — ${result.message}")
                _uiState.update { it.copy(statusBanner = "GitHub test failed: ${result.message}") }
            }
        }
    }

    fun updateGradient(primaryHex: String, secondaryHex: String) {
        val cfg = GradientThemeConfig(
            primaryHex = VortexDefaults.normalizeHex(primaryHex),
            secondaryHex = VortexDefaults.normalizeHex(secondaryHex)
        )
        prefs.setGradientTheme(cfg)
        _uiState.update { it.copy(gradientTheme = cfg) }
    }

    fun setLogFilter(filter: LogFilter) {
        sfx.play(SfxType.BUTTON_TAP)
        _uiState.update { it.copy(activeLogFilter = filter) }
    }

    fun clearProjectLogFilter() {
        sfx.play(SfxType.BUTTON_TAP)
        _uiState.update { it.copy(activeProjectLogFilterId = null) }
    }

    fun clearLogs() {
        sfx.play(SfxType.BUTTON_TAP)
        _uiState.update { it.copy(logs = emptyList()) }
        appendLog(LogLevel.INFO, "Console cleared")
    }

    fun runDiagnostics() {
        if (_uiState.value.isDiagnosing) return
        sfx.play(SfxType.BUTTON_TAP)
        _uiState.update { it.copy(isDiagnosing = true) }
        viewModelScope.launch {
            val state = _uiState.value
            val online = isNetworkAvailable()
            appendLog(
                if (online) LogLevel.OK else LogLevel.ERR,
                "Diagnostics: Network=${if (online) "ONLINE" else "OFFLINE"} | ActiveModel=${state.activeModel} | Fallback=${onOff(state.fallbackEnabled)} | AutoFix=${onOff(state.autoFixEnabled)}"
            )
            appendLog(
                LogLevel.INFO,
                "Fallback Queue: ${VortexDefaults.buildFallbackOrder(state.activeModel).joinToString(" -> ")}"
            )
            appendLog(
                LogLevel.INFO,
                "Timeout Policy: My Edition=${VortexDefaults.LAUNCHER_TIMEOUT_SECONDS}s (30m) | All Others=${VortexDefaults.STANDARD_TIMEOUT_SECONDS}s (10m)"
            )
            if (state.geminiApiKey.isNotBlank()) {
                val g = networkClient.verifyGeminiKey(state.geminiApiKey)
                appendLog(if (g.ok) LogLevel.OK else LogLevel.ERR, "Gemini API: ${g.message} (${g.latencyMs}ms)")
            } else {
                appendLog(LogLevel.WARN, "Gemini API key not configured")
            }
            if (state.githubToken.isNotBlank()) {
                val gh = networkClient.verifyGitHubToken(state.githubToken)
                appendLog(if (gh.ok) LogLevel.OK else LogLevel.ERR, "GitHub API: ${gh.message} (${gh.latencyMs}ms)")
            } else {
                appendLog(LogLevel.WARN, "GitHub token not configured")
            }
            _uiState.update { it.copy(isDiagnosing = false, statusBanner = "Diagnostics complete") }
        }
    }

    fun startBuild() {
        val state = _uiState.value
        if (state.isBuilding) return

        val repoName = state.repoNameInput.trim()
        val prompt = state.promptInput.trim()
        if (repoName.isBlank() || prompt.isBlank()) {
            sfx.play(SfxType.WARNING_ERROR)
            _uiState.update { it.copy(statusBanner = "Enter both repository name and build prompt") }
            return
        }

        val mode = state.selectedMode
        val timeoutSeconds = mode.timeoutSeconds
        val projectId = state.editingProjectId ?: UUID.randomUUID().toString()
        val now = System.currentTimeMillis()

        val project = VortexProject(
            id = projectId,
            repoName = repoName,
            mode = mode,
            prompt = prompt,
            status = if (state.geminiApiKey.isBlank()) BuildStatus.NEEDS_KEY else BuildStatus.BUILDING,
            updatedAt = now,
            lastSummary = if (state.geminiApiKey.isBlank()) "Waiting for Gemini API key in Settings" else "Generating architecture & persistent CI workflow...",
            lastModel = state.activeModel,
            githubOwner = state.githubOwner
        )
        upsertProject(project)

        if (state.geminiApiKey.isBlank()) {
            sfx.play(SfxType.WARNING_ERROR)
            appendLog(LogLevel.WARN, "Build paused for '$repoName': Gemini API key missing.", projectId)
            _uiState.update {
                it.copy(
                    editingProjectId = projectId,
                    statusBanner = "Add your Gemini API key in Settings to run AI builds"
                )
            }
            return
        }

        sfx.play(SfxType.BUILD_START)
        _uiState.update {
            it.copy(
                isBuilding = true,
                editingProjectId = projectId,
                buildSuccessBadge = null,
                selectedTab = VortexTab.LIVE,
                activeProjectLogFilterId = projectId
            )
        }

        viewModelScope.launch {
            appendLog(
                LogLevel.BUILD,
                "Starting ${mode.label} build for '$repoName' | Timeout: ${mode.timeoutLabel} | Auto-Fallback: ${onOff(state.fallbackEnabled)} | Auto-Fix: ${onOff(state.autoFixEnabled)}",
                projectId
            )

            if (mode.requiresPersistentKeystore) {
                val workflowPreview = ProjectTemplateGenerator.generatePersistentSigningWorkflowYaml(mode, repoName)
                appendLog(
                    LogLevel.INFO,
                    "Persistent signing keystore CI attached (${workflowPreview.lines().size} lines, artifact + GitHub Release enabled).",
                    projectId
                )
            }

            var result = networkClient.generateBuildPlan(
                apiKey = state.geminiApiKey,
                model = state.activeModel,
                autoFallbackEnabled = state.fallbackEnabled,
                mode = mode,
                repoName = repoName,
                prompt = prompt,
                onAttemptStart = { model, timeout, idx, total ->
                    appendLog(
                        LogLevel.API,
                        "[$idx/$total] Calling $model (connect/read/write timeout=${timeout}s)...",
                        projectId
                    )
                },
                onModelSwitch = { fromModel, toModel, reason ->
                    sfx.play(SfxType.WARNING_ERROR)
                    appendLog(
                        LogLevel.WARN,
                        "AUTO-SWITCH: $fromModel -> $toModel | Reason: $reason",
                        projectId
                    )
                    prefs.setActiveModel(toModel)
                    _uiState.update { it.copy(activeModel = toModel) }
                }
            )

            if (result is ApiResult.Failure && state.autoFixEnabled && result.code != 401 && result.code != 403) {
                sfx.play(SfxType.WARNING_ERROR)
                appendLog(
                    LogLevel.WARN,
                    "Build step hit error (${result.message}). Running Auto-Fix pass...",
                    projectId
                )
                val retryModel = _uiState.value.activeModel
                result = networkClient.generateAutoFix(
                    apiKey = state.geminiApiKey,
                    model = retryModel,
                    autoFallbackEnabled = state.fallbackEnabled,
                    mode = mode,
                    repoName = repoName,
                    prompt = prompt,
                    errorContext = "HTTP ${result.code}: ${result.message}",
                    onAttemptStart = { model, timeout, idx, total ->
                        appendLog(
                            LogLevel.API,
                            "[AUTO-FIX $idx/$total] Calling $model (timeout=${timeout}s)...",
                            projectId
                        )
                    },
                    onModelSwitch = { fromModel, toModel, reason ->
                        appendLog(
                            LogLevel.WARN,
                            "AUTO-SWITCH (Auto-Fix): $fromModel -> $toModel | Reason: $reason",
                            projectId
                        )
                        prefs.setActiveModel(toModel)
                        _uiState.update { it.copy(activeModel = toModel) }
                    }
                )
            }

            when (result) {
                is ApiResult.Success -> {
                    sfx.play(SfxType.BUILD_SUCCESS)
                    val summary = result.content.lineSequence()
                        .map { it.trim() }
                        .firstOrNull { it.isNotBlank() && !it.startsWith("#") }
                        ?.take(160)
                        ?: "Build plan generated successfully."
                    upsertProject(
                        project.copy(
                            status = BuildStatus.READY,
                            updatedAt = System.currentTimeMillis(),
                            lastSummary = summary,
                            lastError = "",
                            lastModel = result.modelUsed
                        )
                    )
                    prefs.setActiveModel(result.modelUsed)
                    val badgeMsg = "BUILD SUCCEEDED • ${result.modelUsed} • ${result.latencyMs}ms"
                    appendLog(
                        LogLevel.OK,
                        "✓ GREEN CHECK — Build succeeded with ${result.modelUsed} in ${result.latencyMs}ms (switches=${result.fallbackSwitches}, timeout=${result.timeoutSeconds}s)",
                        projectId
                    )
                    _uiState.update {
                        it.copy(
                            isBuilding = false,
                            activeModel = result.modelUsed,
                            buildSuccessBadge = badgeMsg,
                            statusBanner = "✓ Build complete with ${result.modelUsed}"
                        )
                    }
                }

                is ApiResult.Failure -> {
                    sfx.play(SfxType.WARNING_ERROR)
                    upsertProject(
                        project.copy(
                            status = BuildStatus.FAILED,
                            updatedAt = System.currentTimeMillis(),
                            lastError = result.message,
                            lastSummary = "Failed across ${result.attemptedModels.size} model(s).",
                            lastModel = result.modelAttempted
                        )
                    )
                    appendLog(
                        LogLevel.ERR,
                        "Build failed: HTTP ${result.code} — ${result.message} (attempted: ${result.attemptedModels.joinToString(", ")})",
                        projectId
                    )
                    _uiState.update {
                        it.copy(
                            isBuilding = false,
                            statusBanner = "Build failed: ${result.message}"
                        )
                    }
                }
            }
        }
    }

    fun openProjectLogs(project: VortexProject) {
        sfx.play(SfxType.TAB_SWITCH)
        _uiState.update {
            it.copy(
                activeProjectLogFilterId = project.id,
                activeLogFilter = LogFilter.ALL,
                selectedTab = VortexTab.LIVE
            )
        }
    }

    fun openProjectInBuild(project: VortexProject) {
        sfx.play(SfxType.TAB_SWITCH)
        val timeoutMode = if (project.mode == BuildMode.MY_EDITION) TimeoutMode.LAUNCHER else TimeoutMode.STANDARD
        _uiState.update {
            it.copy(
                selectedMode = project.mode,
                timeoutMode = timeoutMode,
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
        val remaining = _uiState.value.projects.filterNot { it.id == projectId }
        prefs.saveProjects(remaining)
        _uiState.update {
            it.copy(
                projects = remaining,
                editingProjectId = if (it.editingProjectId == projectId) null else it.editingProjectId,
                statusBanner = "Project removed"
            )
        }
        appendLog(LogLevel.INFO, "Project deleted from local workspace")
    }

    fun getCachedApkFile(repoName: String): File? = apkDownloader.getCachedApkForRepo(repoName)

    fun getPartialApkBytes(repoName: String): Long = apkDownloader.getPartialBytes(repoName)

    fun downloadProjectApk(project: VortexProject, resetPartial: Boolean = false) {
        val fullRepo = resolveFullRepoName(project)
        val parts = fullRepo.split("/")
        if (parts.size != 2 || parts[0].isBlank() || parts[1].isBlank()) {
            sfx.play(SfxType.WARNING_ERROR)
            _uiState.update {
                it.copy(statusBanner = "Set your GitHub owner in Settings or use owner/repo format")
            }
            return
        }

        val owner = parts[0]
        val repo = parts[1]
        downloadJob?.cancel()
        sfx.play(SfxType.BUTTON_TAP)

        _uiState.update {
            it.copy(
                apkDownloadState = ApkDownloadState(
                    isVisible = true,
                    isDownloading = true,
                    projectId = project.id,
                    repoFullName = fullRepo,
                    fileName = "$repo.apk",
                    statusMessage = "Connecting to GitHub Releases..."
                )
            )
        }

        downloadJob = viewModelScope.launch {
            val result = apkDownloader.downloadLatestReleaseApk(
                owner = owner,
                repo = repo,
                githubToken = _uiState.value.githubToken,
                resetPartial = resetPartial,
                onProgress = { progress ->
                    val frac = if (progress.totalBytes > 0L) {
                        (progress.bytesDownloaded.toFloat() / progress.totalBytes.toFloat()).coerceIn(0f, 1f)
                    } else 0f
                    _uiState.update {
                        it.copy(
                            apkDownloadState = it.apkDownloadState.copy(
                                isVisible = true,
                                isDownloading = true,
                                fileName = progress.fileName,
                                progress = frac,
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
            )

            when (result) {
                is ApkDownloadResult.Success -> {
                    sfx.play(SfxType.BUILD_SUCCESS)
                    val updatedProject = project.copy(
                        apkLocalPath = result.file.absolutePath,
                        updatedAt = System.currentTimeMillis()
                    )
                    upsertProject(updatedProject)
                    appendLog(
                        LogLevel.OK,
                        "✓ APK downloaded: ${result.file.name} (${result.releaseTag}, sha256:${result.shaHint})",
                        project.id
                    )
                    _uiState.update {
                        it.copy(
                            apkDownloadState = it.apkDownloadState.copy(
                                isVisible = true,
                                isDownloading = false,
                                progress = 1f,
                                completedFilePath = result.file.absolutePath,
                                releaseTag = result.releaseTag,
                                shaHint = result.shaHint,
                                errorMessage = null,
                                statusMessage = "Ready to install (${result.releaseTag})"
                            ),
                            statusBanner = "✓ Downloaded ${result.file.name}"
                        )
                    }
                }

                is ApkDownloadResult.Failure -> {
                    sfx.play(SfxType.WARNING_ERROR)
                    appendLog(LogLevel.WARN, "APK download stopped: ${result.message}", project.id)
                    _uiState.update {
                        it.copy(
                            apkDownloadState = it.apkDownloadState.copy(
                                isVisible = true,
                                isDownloading = false,
                                bytesDownloaded = result.partialBytes,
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
        sfx.play(SfxType.BUTTON_TAP)
        apkDownloader.cancel()
    }

    fun dismissApkDownloadCard() {
        sfx.play(SfxType.BUTTON_TAP)
        _uiState.update { it.copy(apkDownloadState = ApkDownloadState()) }
    }

    fun installApk(file: File) {
        sfx.play(SfxType.BUTTON_TAP)
        val res = apkDownloader.installApk(file)
        res.onFailure { err ->
            sfx.play(SfxType.WARNING_ERROR)
            _uiState.update { it.copy(statusBanner = err.message ?: "Unable to launch installer") }
        }
    }

    fun resolveFullRepoName(project: VortexProject): String {
        val raw = project.repoName.trim()
        if (raw.contains("/")) return raw
        val owner = project.githubOwner.ifBlank { _uiState.value.githubOwner }.trim()
        return if (owner.isNotBlank()) "$owner/$raw" else raw
    }

    fun formatBytes(bytes: Long): String = apkDownloader.formatBytes(bytes)

    private fun upsertProject(project: VortexProject) {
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
        _uiState.update { state ->
            val next = (state.logs + entry).takeLast(400)
            state.copy(logs = next)
        }
    }

    private fun isNetworkAvailable(): Boolean {
        return try {
            val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } catch (_: Exception) {
            false
        }
    }

    private fun onOff(enabled: Boolean): String = if (enabled) "ON" else "OFF"
}
