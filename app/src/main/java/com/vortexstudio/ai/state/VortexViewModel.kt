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
            appendLog(LogLevel.WARN, "Gemini API key missing — add it in Settings to run live AI builds.")
        } else {
            appendLog(LogLevel.OK, "Gemini API key loaded (${maskSecret(_uiState.value.geminiApiKey)})")
        }
        if (_uiState.value.githubToken.isNotBlank()) {
            appendLog(LogLevel.OK, "GitHub token loaded (${maskSecret(_uiState.value.githubToken)})")
        }
    }

    fun playTap() {
        sfx.play(SfxType.BUTTON_TAP)
    }

    fun playTestSound() {
        sfx.playTestSound()
        appendLog(LogLevel.INFO, "Played SFX preview chime (Settings -> Test Sound).")
        postBanner("SFX preview played")
    }

    fun selectTab(tab: VortexTab) {
        if (_uiState.value.selectedTab != tab) {
            sfx.play(SfxType.TAB_SWITCH)
        }
        _uiState.update {
            it.copy(
                selectedTab = tab,
                activeProjectLogFilterId = if (tab != VortexTab.LIVE) null else it.activeProjectLogFilterId
            )
        }
    }

    fun selectMode(mode: BuildMode) {
        sfx.play(SfxType.BUTTON_TAP)
        val modeTimeout = if (mode == BuildMode.MY_EDITION) TimeoutMode.LAUNCHER else TimeoutMode.STANDARD
        prefs.setTimeoutMode(modeTimeout)
        _uiState.update { it.copy(selectedMode = mode, timeoutMode = modeTimeout) }
        appendLog(
            LogLevel.INFO,
            "Build mode switched -> ${mode.label} (${mode.targetTag}) | Timeout: ${mode.timeoutLabel}"
        )
    }

    fun updateRepoName(value: String) {
        _uiState.update { it.copy(repoNameInput = value) }
    }

    fun updatePrompt(value: String) {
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

    fun selectActiveModel(model: String) {
        val safe = VortexDefaults.sanitizeModel(model)
        sfx.play(SfxType.BUTTON_TAP)
        prefs.setActiveModel(safe)
        _uiState.update { it.copy(activeModel = safe) }
        appendLog(LogLevel.INFO, "Manual model selected -> $safe")
        postBanner("Active model: $safe")
    }

    fun setFallbackEnabled(enabled: Boolean) {
        sfx.play(SfxType.BUTTON_TAP)
        prefs.setFallbackEnabled(enabled)
        _uiState.update { it.copy(fallbackEnabled = enabled) }
        appendLog(LogLevel.INFO, "Auto-Fallback Models set to ${onOff(enabled)}")
    }

    fun toggleFallback() {
        setFallbackEnabled(!_uiState.value.fallbackEnabled)
    }

    fun setAutoFixEnabled(enabled: Boolean) {
        sfx.play(SfxType.BUTTON_TAP)
        prefs.setAutoFixEnabled(enabled)
        _uiState.update { it.copy(autoFixEnabled = enabled) }
        appendLog(LogLevel.INFO, "Auto-Fix on Build Error set to ${onOff(enabled)}")
    }

    fun setSfxEnabled(enabled: Boolean) {
        prefs.setSfxEnabled(enabled)
        _uiState.update { it.copy(sfxEnabled = enabled) }
        if (enabled) sfx.play(SfxType.BUTTON_TAP, force = true)
        appendLog(LogLevel.INFO, "UI Sound Effects (SFX) ${onOff(enabled)}")
    }

    fun selectTimeoutMode(mode: TimeoutMode) {
        sfx.play(SfxType.BUTTON_TAP)
        prefs.setTimeoutMode(mode)
        _uiState.update { it.copy(timeoutMode = mode) }
        appendLog(LogLevel.INFO, "Timeout reference switched -> ${mode.label} (${mode.seconds}s)")
    }

    fun saveCredentials(geminiKey: String, githubToken: String, githubOwner: String) {
        sfx.play(SfxType.BUTTON_TAP)
        val gKey = geminiKey.trim()
        val ghTok = githubToken.trim()
        val owner = githubOwner.trim().removePrefix("@")
        prefs.setGeminiApiKey(gKey)
        prefs.setGitHubToken(ghTok)
        prefs.setGitHubOwner(owner)
        _uiState.update {
            it.copy(
                geminiApiKey = gKey,
                githubToken = ghTok,
                githubOwner = owner
            )
        }
        appendLog(LogLevel.OK, "Credentials saved securely to local preferences.")
        postBanner("Settings saved")
    }

    fun updateGitHubOwner(owner: String) {
        val cleaned = owner.trim().removePrefix("@")
        prefs.setGitHubOwner(cleaned)
        _uiState.update { it.copy(githubOwner = cleaned) }
    }

    fun updateGradientTheme(primaryHex: String, secondaryHex: String) {
        val config = GradientThemeConfig(
            primaryHex = VortexDefaults.normalizeHex(primaryHex),
            secondaryHex = VortexDefaults.normalizeHex(secondaryHex)
        )
        prefs.setGradientTheme(config)
        _uiState.update { it.copy(gradientTheme = config) }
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
    }

    fun postBanner(message: String) {
        _uiState.update { it.copy(statusBanner = message) }
    }

    fun clearBanner() {
        _uiState.update { it.copy(statusBanner = null) }
    }

    fun openProjectInBuild(project: VortexProject) {
        sfx.play(SfxType.TAB_SWITCH)
        _uiState.update {
            it.copy(
                selectedTab = VortexTab.BUILD,
                selectedMode = project.mode,
                repoNameInput = project.repoName,
                promptInput = project.prompt,
                editingProjectId = project.id,
                timeoutMode = if (project.mode == BuildMode.MY_EDITION) TimeoutMode.LAUNCHER else TimeoutMode.STANDARD
            )
        }
    }

    fun viewProjectLogs(project: VortexProject) {
        sfx.play(SfxType.TAB_SWITCH)
        _uiState.update {
            it.copy(
                selectedTab = VortexTab.LIVE,
                activeProjectLogFilterId = project.id,
                activeLogFilter = LogFilter.ALL
            )
        }
    }

    fun deleteProject(projectId: String) {
        sfx.play(SfxType.BUTTON_TAP)
        val updated = _uiState.value.projects.filterNot { it.id == projectId }
        prefs.saveProjects(updated)
        _uiState.update {
            it.copy(
                projects = updated,
                editingProjectId = if (it.editingProjectId == projectId) null else it.editingProjectId,
                activeProjectLogFilterId = if (it.activeProjectLogFilterId == projectId) null else it.activeProjectLogFilterId
            )
        }
        appendLog(LogLevel.INFO, "Removed project from workspace.")
        postBanner("Project deleted")
    }

    fun rebuildProject(project: VortexProject) {
        openProjectInBuild(project)
        startBuild()
    }

    fun startBuild() {
        val current = _uiState.value
        if (current.isBuilding) {
            postBanner("A build is already running.")
            return
        }

        val repoRaw = current.repoNameInput.trim()
        val prompt = current.promptInput.trim()
        val mode = current.selectedMode
        if (repoRaw.isBlank()) {
            sfx.play(SfxType.WARNING_ERROR)
            postBanner("Enter a repository name first.")
            appendLog(LogLevel.WARN, "Build blocked: repository name is empty.")
            return
        }
        if (prompt.isBlank()) {
            sfx.play(SfxType.WARNING_ERROR)
            postBanner("Enter a build prompt describing what to generate.")
            appendLog(LogLevel.WARN, "Build blocked: build prompt is empty.")
            return
        }

        val parsedOwner = if (repoRaw.contains("/")) repoRaw.substringBefore("/").trim() else current.githubOwner
        val cleanRepoName = if (repoRaw.contains("/")) repoRaw else repoRaw.replace(" ", "-")
        val projectId = current.editingProjectId ?: UUID.randomUUID().toString()
        val now = System.currentTimeMillis()

        val draftProject = VortexProject(
            id = projectId,
            repoName = cleanRepoName,
            mode = mode,
            prompt = prompt,
            status = if (current.geminiApiKey.isBlank()) BuildStatus.NEEDS_KEY else BuildStatus.BUILDING,
            updatedAt = now,
            lastSummary = if (mode.requiresPersistentKeystore) {
                "Persistent signing keystore + Release/Artifact CI queued"
            } else {
                "Build plan queued"
            },
            lastModel = current.activeModel,
            githubOwner = parsedOwner
        )
        upsertProject(draftProject)

        if (current.geminiApiKey.isBlank()) {
            sfx.play(SfxType.WARNING_ERROR)
            appendLog(LogLevel.WARN, "[$cleanRepoName] Missing Gemini API key — add it in Settings.", projectId)
            postBanner("Add Gemini API key in Settings to run live AI build.")
            return
        }

        if (!isNetworkAvailable()) {
            sfx.play(SfxType.WARNING_ERROR)
            updateProjectStatus(projectId, BuildStatus.FAILED, lastError = "No internet connection")
            appendLog(LogLevel.ERR, "[$cleanRepoName] No active internet connection.", projectId)
            postBanner("No internet connection")
            return
        }

        sfx.play(SfxType.BUILD_START)
        val timeoutSec = networkClient.geminiClient.resolveTimeoutSeconds(mode)
        _uiState.update { it.copy(isBuilding = true, buildSuccessBadge = null) }

        appendLog(
            LogLevel.BUILD,
            "[$cleanRepoName] Starting ${mode.label} (${mode.targetTag}) build | Timeout: ${timeoutSec}s (${mode.timeoutShortLabel})",
            projectId
        )
        if (mode.requiresPersistentKeystore) {
            appendLog(
                LogLevel.INFO,
                "[$cleanRepoName] Persistent signing keystore + GitHub Release/Artifact upload enabled.",
                projectId
            )
        }

        viewModelScope.launch {
            val result = networkClient.generateBuildPlan(
                apiKey = current.geminiApiKey,
                model = current.activeModel,
                autoFallbackEnabled = current.fallbackEnabled,
                mode = mode,
                repoName = cleanRepoName,
                prompt = prompt,
                onAttemptStart = { model, tSec, index, total ->
                    appendLog(
                        LogLevel.API,
                        "[$cleanRepoName] Attempt $index/$total -> $model (connect/read/write timeout: ${tSec}s)",
                        projectId
                    )
                },
                onModelSwitch = { fromModel, toModel, reason ->
                    sfx.play(SfxType.WARNING_ERROR)
                    _uiState.update { it.copy(activeModel = toModel) }
                    prefs.setActiveModel(toModel)
                    appendLog(
                        LogLevel.WARN,
                        "[AUTO-FALLBACK] $fromModel failed ($reason). Switching immediately -> $toModel",
                        projectId
                    )
                }
            )

            when (result) {
                is ApiResult.Success -> {
                    val summary = result.content.lines()
                        .firstOrNull { it.isNotBlank() }
                        ?.trim()
                        ?.removePrefix("-")
                        ?.removePrefix("*")
                        ?.trim()
                        ?.take(140)
                        ?: "Build plan ready"

                    updateProjectStatus(
                        id = projectId,
                        status = BuildStatus.READY,
                        lastSummary = summary,
                        lastError = "",
                        lastModel = result.modelUsed
                    )
                    appendLog(
                        LogLevel.OK,
                        "[GREEN CHECK] [$cleanRepoName] Build succeeded via ${result.modelUsed} in ${result.latencyMs}ms (switches: ${result.fallbackSwitches})",
                        projectId
                    )
                    appendLog(LogLevel.INFO, result.content.take(800), projectId)
                    sfx.play(SfxType.BUILD_SUCCESS)
                    _uiState.update {
                        it.copy(
                            isBuilding = false,
                            activeModel = result.modelUsed,
                            buildSuccessBadge = "$cleanRepoName ready (${result.modelUsed})"
                        )
                    }
                    prefs.setActiveModel(result.modelUsed)
                    postBanner("Build complete: $cleanRepoName")
                }

                is ApiResult.Failure -> {
                    appendLog(
                        LogLevel.ERR,
                        "[$cleanRepoName] Build failed (${result.code}) after ${result.attemptedModels.size} model(s): ${result.message}",
                        projectId
                    )
                    sfx.play(SfxType.WARNING_ERROR)
                    updateProjectStatus(
                        id = projectId,
                        status = BuildStatus.FAILED,
                        lastError = result.message,
                        lastModel = result.modelAttempted
                    )

                    val canAutoFix = _uiState.value.autoFixEnabled &&
                        result.code != 401 && result.code != 403
                    if (canAutoFix) {
                        appendLog(
                            LogLevel.BUILD,
                            "[AUTO-FIX] Auto-Fix on Build Error is ON — launching recovery pass for $cleanRepoName...",
                            projectId
                        )
                        val fixResult = networkClient.generateAutoFix(
                            apiKey = current.geminiApiKey,
                            model = _uiState.value.activeModel,
                            autoFallbackEnabled = _uiState.value.fallbackEnabled,
                            mode = mode,
                            repoName = cleanRepoName,
                            prompt = prompt,
                            errorContext = result.message,
                            onAttemptStart = { model, tSec, index, total ->
                                appendLog(
                                    LogLevel.API,
                                    "[AUTO-FIX] Attempt $index/$total -> $model (${tSec}s timeout)",
                                    projectId
                                )
                            },
                            onModelSwitch = { fromModel, toModel, reason ->
                                sfx.play(SfxType.WARNING_ERROR)
                                _uiState.update { it.copy(activeModel = toModel) }
                                prefs.setActiveModel(toModel)
                                appendLog(
                                    LogLevel.WARN,
                                    "[AUTO-FALLBACK] $fromModel failed ($reason). Switching -> $toModel",
                                    projectId
                                )
                            }
                        )
                        if (fixResult is ApiResult.Success) {
                            appendLog(
                                LogLevel.OK,
                                "[GREEN CHECK] [AUTO-FIX] Recovery patch ready via ${fixResult.modelUsed} in ${fixResult.latencyMs}ms",
                                projectId
                            )
                            appendLog(LogLevel.INFO, fixResult.content.take(700), projectId)
                            updateProjectStatus(
                                id = projectId,
                                status = BuildStatus.READY,
                                lastSummary = "Auto-fixed via ${fixResult.modelUsed}",
                                lastError = "",
                                lastModel = fixResult.modelUsed
                            )
                            sfx.play(SfxType.BUILD_SUCCESS)
                            _uiState.update {
                                it.copy(
                                    isBuilding = false,
                                    buildSuccessBadge = "$cleanRepoName auto-fixed (${fixResult.modelUsed})"
                                )
                            }
                            postBanner("Auto-Fix succeeded for $cleanRepoName")
                            return@launch
                        } else if (fixResult is ApiResult.Failure) {
                            appendLog(
                                LogLevel.ERR,
                                "[AUTO-FIX] Recovery pass failed: ${fixResult.message}",
                                projectId
                            )
                        }
                    }

                    _uiState.update { it.copy(isBuilding = false) }
                    postBanner("Build failed: ${result.message.take(60)}")
                }
            }
        }
    }

    fun testGeminiKey(keyInput: String) {
        val key = keyInput.trim()
        if (key.isBlank()) {
            sfx.play(SfxType.WARNING_ERROR)
            postBanner("Enter a Gemini API key first.")
            return
        }
        sfx.play(SfxType.BUTTON_TAP)
        _uiState.update { it.copy(isTestingGemini = true) }
        viewModelScope.launch {
            val res = networkClient.verifyGeminiKey(key)
            if (res.ok) {
                sfx.play(SfxType.BUILD_SUCCESS)
                appendLog(LogLevel.OK, "[GREEN CHECK] Gemini API OK (${res.statusCode}) in ${res.latencyMs}ms")
                postBanner("Gemini API verified (${res.latencyMs}ms)")
            } else {
                sfx.play(SfxType.WARNING_ERROR)
                appendLog(LogLevel.ERR, "Gemini API check failed (${res.statusCode}): ${res.message}")
                postBanner("Gemini check failed: ${res.message.take(55)}")
            }
            _uiState.update { it.copy(isTestingGemini = false) }
        }
    }

    fun testGitHubToken(tokenInput: String) {
        val token = tokenInput.trim()
        if (token.isBlank()) {
            sfx.play(SfxType.WARNING_ERROR)
            postBanner("Enter a GitHub token first.")
            return
        }
        sfx.play(SfxType.BUTTON_TAP)
        _uiState.update { it.copy(isTestingGitHub = true) }
        viewModelScope.launch {
            val res = networkClient.verifyGitHubToken(token)
            if (res.ok) {
                sfx.play(SfxType.BUILD_SUCCESS)
                if (!res.githubLogin.isNullOrBlank()) {
                    prefs.setGitHubOwner(res.githubLogin)
                    _uiState.update { it.copy(githubOwner = res.githubLogin) }
                }
                appendLog(LogLevel.OK, "[GREEN CHECK] ${res.message} in ${res.latencyMs}ms")
                postBanner("${res.message} (${res.latencyMs}ms)")
            } else {
                sfx.play(SfxType.WARNING_ERROR)
                appendLog(LogLevel.ERR, "GitHub token check failed (${res.statusCode}): ${res.message}")
                postBanner("GitHub check failed: ${res.message.take(55)}")
            }
            _uiState.update { it.copy(isTestingGitHub = false) }
        }
    }

    fun runDiagnostics() {
        if (_uiState.value.isDiagnosing) return
        sfx.play(SfxType.BUILD_START)
        _uiState.update { it.copy(isDiagnosing = true) }
        appendLog(LogLevel.BUILD, "Running Vortex Studio AI & Network diagnostics...")
        viewModelScope.launch {
            val online = isNetworkAvailable()
            appendLog(
                if (online) LogLevel.OK else LogLevel.ERR,
                "Network connectivity: ${if (online) "ONLINE" else "OFFLINE"}"
            )
            appendLog(
                LogLevel.INFO,
                "Fallback order (${VortexDefaults.availableModels.size} models): ${VortexDefaults.availableModels.joinToString(" -> ")}"
            )
            val state = _uiState.value
            if (online && state.geminiApiKey.isNotBlank()) {
                val g = networkClient.verifyGeminiKey(state.geminiApiKey)
                appendLog(
                    if (g.ok) LogLevel.OK else LogLevel.ERR,
                    "Gemini check: ${g.message} (${g.latencyMs}ms)"
                )
            } else {
                appendLog(LogLevel.WARN, "Gemini check skipped (no API key or offline).")
            }
            if (online && state.githubToken.isNotBlank()) {
                val gh = networkClient.verifyGitHubToken(state.githubToken)
                if (!gh.githubLogin.isNullOrBlank()) {
                    prefs.setGitHubOwner(gh.githubLogin)
                    _uiState.update { it.copy(githubOwner = gh.githubLogin) }
                }
                appendLog(
                    if (gh.ok) LogLevel.OK else LogLevel.ERR,
                    "GitHub check: ${gh.message} (${gh.latencyMs}ms)"
                )
            }
            sfx.play(if (online) SfxType.BUILD_SUCCESS else SfxType.WARNING_ERROR)
            _uiState.update { it.copy(isDiagnosing = false) }
        }
    }

    fun resolveOwnerRepo(project: VortexProject, fallbackOwner: String = _uiState.value.githubOwner): Pair<String, String> {
        val raw = project.repoName.trim()
        return if (raw.contains("/")) {
            raw.substringBefore("/").trim() to raw.substringAfter("/").trim()
        } else {
            val owner = project.githubOwner.ifBlank { fallbackOwner }.trim()
            owner to raw
        }
    }

    fun getSigningWorkflowForProject(project: VortexProject): String {
        return ProjectTemplateGenerator.generatePersistentSigningWorkflowYaml(project.mode, project.repoName)
    }

    fun startApkDownload(project: VortexProject, ownerOverride: String? = null) {
        val (resolvedOwner, repo) = resolveOwnerRepo(project, ownerOverride ?: _uiState.value.githubOwner)
        if (resolvedOwner.isBlank()) {
            sfx.play(SfxType.WARNING_ERROR)
            postBanner("Set your GitHub username/owner to download APKs.")
            return
        }
        if (ownerOverride != null && ownerOverride.isNotBlank()) {
            updateGitHubOwner(ownerOverride)
        }

        sfx.play(SfxType.BUILD_START)
        downloadJob?.cancel()
        val repoFull = "$resolvedOwner/$repo"
        _uiState.update {
            it.copy(
                apkDownloadState = ApkDownloadState(
                    isVisible = true,
                    isDownloading = true,
                    projectId = project.id,
                    repoFullName = repoFull,
                    fileName = "$repo.apk",
                    progress = 0f,
                    statusMessage = "Preparing resilient download...",
                    maxAttempts = ApkDownloader.MAX_ATTEMPTS
                )
            )
        }
        appendLog(LogLevel.BUILD, "[APK] Starting download with retry/resume for $repoFull", project.id)

        downloadJob = viewModelScope.launch {
            val result = apkDownloader.downloadLatestReleaseApk(
                owner = resolvedOwner,
                repo = repo,
                githubToken = _uiState.value.githubToken,
                onProgress = { p ->
                    val ratio = if (p.totalBytes > 0L) {
                        (p.bytesDownloaded.toFloat() / p.totalBytes.toFloat()).coerceIn(0f, 1f)
                    } else {
                        0f
                    }
                    _uiState.update {
                        it.copy(
                            apkDownloadState = it.apkDownloadState.copy(
                                fileName = p.fileName,
                                progress = ratio,
                                bytesDownloaded = p.bytesDownloaded,
                                totalBytes = p.totalBytes,
                                attempt = p.attempt,
                                maxAttempts = p.maxAttempts,
                                statusMessage = p.statusMessage,
                                isResuming = p.isResuming
                            )
                        )
                    }
                }
            )

            when (result) {
                is ApkDownloadResult.Success -> {
                    sfx.play(SfxType.BUILD_SUCCESS)
                    appendLog(
                        LogLevel.OK,
                        "[GREEN CHECK] [APK] Verified download complete: ${result.file.name} (${result.releaseTag})",
                        project.id
                    )
                    updateProjectApkPath(project.id, result.file.absolutePath, resolvedOwner)
                    _uiState.update {
                        it.copy(
                            apkDownloadState = it.apkDownloadState.copy(
                                isDownloading = false,
                                progress = 1f,
                                statusMessage = "Verified & ready to install (${result.releaseTag})",
                                completedFilePath = result.file.absolutePath,
                                errorMessage = null
                            )
                        )
                    }
                }

                is ApkDownloadResult.Failure -> {
                    sfx.play(SfxType.WARNING_ERROR)
                    appendLog(
                        LogLevel.ERR,
                        "[APK] Download error ($repoFull): ${result.message}",
                        project.id
                    )
                    _uiState.update {
                        it.copy(
                            apkDownloadState = it.apkDownloadState.copy(
                                isDownloading = false,
                                statusMessage = "Download interrupted — safe resume available",
                                errorMessage = result.message
                            )
                        )
                    }
                }
            }
        }
    }

    fun retryApkDownload() {
        val projectId = _uiState.value.apkDownloadState.projectId ?: return
        val project = _uiState.value.projects.firstOrNull { it.id == projectId } ?: return
        startApkDownload(project)
    }

    fun cancelApkDownload() {
        sfx.play(SfxType.BUTTON_TAP)
        apkDownloader.cancel()
    }

    fun dismissApkDownloadDialog() {
        if (_uiState.value.apkDownloadState.isDownloading) {
            apkDownloader.cancel()
        }
        _uiState.update { it.copy(apkDownloadState = ApkDownloadState()) }
    }

    fun installApkFile(path: String) {
        sfx.play(SfxType.BUTTON_TAP)
        val file = File(path)
        val result = apkDownloader.launchInstallApk(file)
        result.onSuccess { msg ->
            appendLog(LogLevel.OK, "[APK] $msg")
            postBanner(msg)
        }.onFailure { err ->
            sfx.play(SfxType.WARNING_ERROR)
            appendLog(LogLevel.ERR, "[APK] Install launch failed: ${err.message}")
            postBanner("Install failed: ${err.message?.take(55)}")
        }
    }

    fun getCachedApkPath(project: VortexProject): String? {
        if (project.apkLocalPath.isNotBlank() && File(project.apkLocalPath).exists()) {
            return project.apkLocalPath
        }
        return apkDownloader.getCachedApkForRepo(project.repoName)?.absolutePath
    }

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

    private fun updateProjectStatus(
        id: String,
        status: BuildStatus,
        lastSummary: String? = null,
        lastError: String? = null,
        lastModel: String? = null
    ) {
        val updated = _uiState.value.projects.map { p ->
            if (p.id == id) {
                p.copy(
                    status = status,
                    updatedAt = System.currentTimeMillis(),
                    lastSummary = lastSummary ?: p.lastSummary,
                    lastError = lastError ?: p.lastError,
                    lastModel = lastModel ?: p.lastModel
                )
            } else {
                p
            }
        }
        prefs.saveProjects(updated)
        _uiState.update { it.copy(projects = updated) }
    }

    private fun updateProjectApkPath(id: String, path: String, owner: String) {
        val updated = _uiState.value.projects.map { p ->
            if (p.id == id) {
                p.copy(apkLocalPath = path, githubOwner = owner.ifBlank { p.githubOwner })
            } else {
                p
            }
        }
        prefs.saveProjects(updated)
        _uiState.update { it.copy(projects = updated) }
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
            val next = (state.logs + entry).takeLast(300)
            state.copy(logs = next)
        }
    }

    private fun isNetworkAvailable(): Boolean {
        return try {
            val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val net = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(net) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } catch (_: Exception) {
            true
        }
    }

    private fun maskSecret(secret: String): String {
        if (secret.length <= 8) return "****"
        return "${secret.take(4)}...${secret.takeLast(4)}"
    }

    private fun onOff(enabled: Boolean): String = if (enabled) "ON" else "OFF"
}
