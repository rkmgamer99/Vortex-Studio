package com.vortexstudio.ai.state

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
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
import org.json.JSONObject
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
        appendLog(
            LogLevel.INFO,
            "Mode Timeouts: My Edition (Launcher) = 1800s (30m) | All Other Modes = 600s (10m)"
        )
        appendLog(
            LogLevel.INFO,
            "UI Sound Effects (SFX): ${onOff(_uiState.value.sfxEnabled)} | Persistent Keystore CI: ACTIVE"
        )
        if (_uiState.value.geminiApiKey.isBlank()) {
            appendLog(LogLevel.WARN, "Gemini API key missing — add your key in Settings to run AI builds.")
        }
    }

    fun clearBanner() {
        _uiState.update { it.copy(statusBanner = null) }
    }

    fun notify(message: String) {
        _uiState.update { it.copy(statusBanner = message) }
    }

    fun selectTab(tab: VortexTab) {
        if (_uiState.value.selectedTab != tab) {
            sfx.play(SfxType.TAB_SWITCH)
            _uiState.update { it.copy(selectedTab = tab) }
        }
    }

    fun selectMode(mode: BuildMode) {
        sfx.play(SfxType.BUTTON_TAP)
        val modeTimeout = if (mode == BuildMode.MY_EDITION) TimeoutMode.LAUNCHER else TimeoutMode.STANDARD
        prefs.setTimeoutMode(modeTimeout)
        _uiState.update {
            it.copy(
                selectedMode = mode,
                timeoutMode = modeTimeout
            )
        }
        appendLog(
            LogLevel.INFO,
            "Mode switched to ${mode.label} -> Dynamic timeout set to ${mode.timeoutLabel}"
        )
    }

    fun selectActiveModel(model: String) {
        sfx.play(SfxType.BUTTON_TAP)
        val sanitized = VortexDefaults.sanitizeModel(model)
        prefs.setActiveModel(sanitized)
        _uiState.update {
            it.copy(
                activeModel = sanitized,
                statusBanner = "Primary AI model: $sanitized"
            )
        }
        appendLog(LogLevel.INFO, "Primary AI model selected: $sanitized")
    }

    fun moveModelUp(model: String) {
        val current = _uiState.value.modelPriorityOrder.toMutableList()
        val idx = current.indexOf(model)
        if (idx <= 0) return
        sfx.play(SfxType.BUTTON_TAP)
        current[idx] = current[idx - 1]
        current[idx - 1] = model
        val newPrimary = if (idx - 1 == 0) model else _uiState.value.activeModel
        prefs.setModelPriorityOrder(current)
        prefs.setActiveModel(newPrimary)
        _uiState.update {
            it.copy(
                modelPriorityOrder = current,
                activeModel = newPrimary
            )
        }
        appendLog(LogLevel.INFO, "Fallback priority updated: ${current.joinToString(" -> ")}")
    }

    fun moveModelDown(model: String) {
        val current = _uiState.value.modelPriorityOrder.toMutableList()
        val idx = current.indexOf(model)
        if (idx < 0 || idx >= current.lastIndex) return
        sfx.play(SfxType.BUTTON_TAP)
        current[idx] = current[idx + 1]
        current[idx + 1] = model
        val newPrimary = if (idx == 0) current.first() else _uiState.value.activeModel
        prefs.setModelPriorityOrder(current)
        prefs.setActiveModel(newPrimary)
        _uiState.update {
            it.copy(
                modelPriorityOrder = current,
                activeModel = newPrimary
            )
        }
        appendLog(LogLevel.INFO, "Moved $model down priority: ${current.joinToString(" -> ")}")
    }

    fun resetModelOrder() {
        sfx.play(SfxType.BUTTON_TAP)
        val defaultOrder = VortexDefaults.availableModels
        val defaultPrimary = defaultOrder.first()
        prefs.setModelPriorityOrder(defaultOrder)
        prefs.setActiveModel(defaultPrimary)
        _uiState.update {
            it.copy(
                modelPriorityOrder = defaultOrder,
                activeModel = defaultPrimary,
                statusBanner = "Model priority reset to defaults"
            )
        }
        appendLog(LogLevel.INFO, "Model priority reset: ${defaultOrder.joinToString(" -> ")}")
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
        if (next) {
            sfx.play(SfxType.BUTTON_TAP, force = true)
        }
        appendLog(LogLevel.INFO, "UI Sound Effects (SFX): ${onOff(next)}")
    }

    fun testSfx(type: SfxType = SfxType.BUILD_SUCCESS) {
        sfx.play(type, force = true)
        val label = when (type) {
            SfxType.BUTTON_TAP -> "Button Click"
            SfxType.TAB_SWITCH -> "Tab Switch"
            SfxType.BUILD_START -> "Build Start"
            SfxType.BUILD_SUCCESS -> "Success Chime"
            SfxType.WARNING_ERROR -> "Error Tone"
            SfxType.APP_LAUNCH -> "Launch Chime"
        }
        _uiState.update { it.copy(statusBanner = "Played SFX: $label") }
    }

    fun selectTimeoutMode(mode: TimeoutMode) {
        sfx.play(SfxType.BUTTON_TAP)
        prefs.setTimeoutMode(mode)
        _uiState.update { it.copy(timeoutMode = mode) }
        appendLog(LogLevel.INFO, "Timeout display mode set to ${mode.label} (${mode.seconds}s)")
    }

    fun cycleTimeoutMode() {
        val next = if (_uiState.value.timeoutMode == TimeoutMode.STANDARD) {
            TimeoutMode.LAUNCHER
        } else {
            TimeoutMode.STANDARD
        }
        selectTimeoutMode(next)
    }

    fun updateRepoName(name: String) {
        _uiState.update { it.copy(repoNameInput = name) }
    }

    fun updatePrompt(prompt: String) {
        _uiState.update { it.copy(promptInput = prompt) }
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
        sfx.play(SfxType.BUTTON_TAP)
        _uiState.update { it.copy(buildSuccessBadge = null) }
    }

    fun startBuild() {
        val snapshot = _uiState.value
        if (snapshot.isBuilding) return

        val repoName = snapshot.repoNameInput.trim()
            .ifBlank { "vortex-${snapshot.selectedMode.name.lowercase().replace("_", "-")}" }
        val prompt = snapshot.promptInput.trim()
        if (prompt.isBlank()) {
            sfx.play(SfxType.WARNING_ERROR)
            _uiState.update { it.copy(statusBanner = "Enter a build prompt before launching.") }
            return
        }
        if (snapshot.geminiApiKey.isBlank()) {
            sfx.play(SfxType.WARNING_ERROR)
            appendLog(LogLevel.ERR, "Build blocked: Gemini API key is not configured.")
            _uiState.update {
                it.copy(
                    statusBanner = "Add your Gemini API key in Settings first.",
                    selectedTab = VortexTab.SETTINGS
                )
            }
            return
        }

        val projectId = snapshot.editingProjectId ?: UUID.randomUUID().toString()
        val mode = snapshot.selectedMode
        val timeoutSeconds = networkClient.geminiClient.resolveTimeoutSeconds(mode)
        val initialProject = VortexProject(
            id = projectId,
            repoName = repoName,
            mode = mode,
            prompt = prompt,
            status = BuildStatus.BUILDING,
            updatedAt = System.currentTimeMillis(),
            lastSummary = "Building (${mode.timeoutLabel})...",
            lastModel = snapshot.activeModel,
            githubOwner = snapshot.githubOwner
        )

        upsertProject(initialProject)
        sfx.play(SfxType.BUILD_START)
        _uiState.update {
            it.copy(
                isBuilding = true,
                editingProjectId = projectId,
                buildSuccessBadge = null
            )
        }

        appendLog(
            LogLevel.BUILD,
            "Starting ${mode.label} build for '$repoName' | Dynamic Timeout: ${timeoutSeconds}s (${mode.timeoutLabel})",
            projectId
        )

        viewModelScope.launch {
            val result = networkClient.generateBuildPlan(
                apiKey = snapshot.geminiApiKey,
                model = snapshot.activeModel,
                autoFallbackEnabled = snapshot.fallbackEnabled,
                mode = mode,
                repoName = repoName,
                prompt = prompt,
                modelPriorityOrder = snapshot.modelPriorityOrder,
                onAttemptStart = { model, tSeconds, idx, total ->
                    appendLog(
                        LogLevel.API,
                        "Attempt $idx/$total -> Calling $model (timeout ${tSeconds}s)",
                        projectId
                    )
                },
                onModelFailed = { model, code, reason ->
                    appendLog(
                        LogLevel.WARN,
                        "Model '$model' failed ($reason) [code=$code]",
                        projectId
                    )
                },
                onModelSwitch = { fromModel, toModel, reason ->
                    appendLog(
                        LogLevel.WARN,
                        "Smart Fallback: Skipping $fromModel ($reason) -> immediately trying $toModel",
                        projectId
                    )
                }
            )

            when (result) {
                is ApiResult.Success -> {
                    handleBuildSuccess(initialProject, result)
                }

                is ApiResult.Failure -> {
                    if (snapshot.autoFixEnabled && result.code != 401 && result.code != 403) {
                        appendLog(
                            LogLevel.WARN,
                            "Primary build failed (${result.message}). Running Autonomous Auto-Fix...",
                            projectId
                        )
                        val fixResult = networkClient.generateAutoFix(
                            apiKey = snapshot.geminiApiKey,
                            model = snapshot.activeModel,
                            autoFallbackEnabled = snapshot.fallbackEnabled,
                            mode = mode,
                            repoName = repoName,
                            prompt = prompt,
                            errorContext = "Code ${result.code}: ${result.message} (Tried: ${result.attemptedModels.joinToString()})",
                            modelPriorityOrder = snapshot.modelPriorityOrder,
                            onAttemptStart = { model, tSeconds, idx, total ->
                                appendLog(
                                    LogLevel.API,
                                    "Auto-Fix $idx/$total -> Calling $model (timeout ${tSeconds}s)",
                                    projectId
                                )
                            },
                            onModelFailed = { model, code, reason ->
                                appendLog(
                                    LogLevel.WARN,
                                    "Auto-Fix model '$model' failed ($reason) [code=$code]",
                                    projectId
                                )
                            },
                            onModelSwitch = { from, to, reason ->
                                appendLog(
                                    LogLevel.WARN,
                                    "Auto-Fix Fallback: $from ($reason) -> immediately trying $to",
                                    projectId
                                )
                            }
                        )
                        if (fixResult is ApiResult.Success) {
                            handleBuildSuccess(initialProject, fixResult)
                            return@launch
                        }
                    }

                    sfx.play(SfxType.WARNING_ERROR)
                    val failedMsg = "Failed after trying ${result.attemptedModels.joinToString(" -> ")}: ${result.message}"
                    appendLog(LogLevel.ERR, failedMsg, projectId)
                    upsertProject(
                        initialProject.copy(
                            status = BuildStatus.FAILED,
                            updatedAt = System.currentTimeMillis(),
                            lastError = result.message,
                            lastSummary = "Build failed"
                        )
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

    private suspend fun handleBuildSuccess(project: VortexProject, result: ApiResult.Success) {
        val parsed = parseGeneratedOutput(result.content, project.mode, project.repoName)
        val files = parsed.first.toMutableList()
        val summary = parsed.second

        if (files.none { it.path.contains(".github/workflows/") }) {
            files.add(
                GeneratedFileSpec(
                    path = ".github/workflows/build.yml",
                    content = ProjectTemplateGenerator.generatePersistentSigningWorkflowYaml(
                        project.mode,
                        project.repoName
                    )
                )
            )
        }

        var finalSummary = "$summary (${files.size} files, ${result.modelUsed} in ${result.latencyMs}ms)"
        val snapshot = _uiState.value

        if (snapshot.githubToken.isNotBlank() && snapshot.githubOwner.isNotBlank()) {
            appendLog(LogLevel.BUILD, "Pushing ${files.size} generated files to GitHub (${snapshot.githubOwner}/${project.repoName})...", project.id)
            val push = networkClient.pushFilesToGitHub(
                token = snapshot.githubToken,
                owner = snapshot.githubOwner,
                repoName = project.repoName,
                files = files,
                commitMessage = "Vortex Studio: ${project.mode.label} build via ${result.modelUsed}"
            )
            if (push.ok) {
                appendLog(LogLevel.OK, push.message, project.id)
                finalSummary = "${push.message} | Model: ${result.modelUsed}"
            } else {
                appendLog(LogLevel.WARN, "GitHub push skipped/partial: ${push.message}", project.id)
            }
        } else {
            appendLog(LogLevel.INFO, "Generated ${files.size} files locally (add GitHub PAT in Settings to auto-push CI builds).", project.id)
        }

        appendLog(LogLevel.OK, "Build ready using ${result.modelUsed} (fallback switches: ${result.fallbackSwitches})", project.id)
        sfx.play(SfxType.BUILD_SUCCESS)

        upsertProject(
            project.copy(
                status = BuildStatus.READY,
                updatedAt = System.currentTimeMillis(),
                lastSummary = finalSummary,
                lastError = "",
                lastModel = result.modelUsed
            )
        )
        _uiState.update {
            it.copy(
                isBuilding = false,
                buildSuccessBadge = "Built ${project.repoName} via ${result.modelUsed} (${files.size} files)",
                statusBanner = "Build complete!"
            )
        }
    }

    private fun parseGeneratedOutput(
        raw: String,
        mode: BuildMode,
        repoName: String
    ): Pair<List<GeneratedFileSpec>, String> {
        val cleaned = raw.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        return try {
            val startIdx = cleaned.indexOf('{')
            val endIdx = cleaned.lastIndexOf('}')
            val jsonSlice = if (startIdx >= 0 && endIdx > startIdx) cleaned.substring(startIdx, endIdx + 1) else cleaned
            val root = JSONObject(jsonSlice)
            val summary = root.optString("summary").ifBlank { "${mode.label} architecture generated" }
            val arr = root.optJSONArray("files")
            val list = mutableListOf<GeneratedFileSpec>()
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    val path = item.optString("path").trim()
                    val content = item.optString("content")
                    if (path.isNotBlank()) {
                        list.add(GeneratedFileSpec(path, content))
                    }
                }
            }
            if (list.isEmpty()) {
                list.add(GeneratedFileSpec("README.md", "# $repoName\n\n$summary\n"))
            }
            list to summary
        } catch (_: Exception) {
            listOf(GeneratedFileSpec("BUILD_PLAN.md", raw)) to "Generated build blueprint"
        }
    }

    fun viewProjectLogs(project: VortexProject) {
        sfx.play(SfxType.TAB_SWITCH)
        _uiState.update {
            it.copy(
                activeProjectLogFilterId = project.id,
                selectedTab = VortexTab.LIVE
            )
        }
    }

    fun openProjectInBuild(project: VortexProject) {
        sfx.play(SfxType.BUTTON_TAP)
        val modeTimeout = if (project.mode == BuildMode.MY_EDITION) TimeoutMode.LAUNCHER else TimeoutMode.STANDARD
        prefs.setTimeoutMode(modeTimeout)
        _uiState.update {
            it.copy(
                selectedMode = project.mode,
                timeoutMode = modeTimeout,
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
        _uiState.update {
            it.copy(
                projects = updated,
                statusBanner = "Project removed"
            )
        }
    }

    fun downloadProjectApk(project: VortexProject, resetPartial: Boolean = false) {
        val fullRepo = resolveFullRepo(project)
        val owner = fullRepo.substringBefore("/", _uiState.value.githubOwner)
        val repo = fullRepo.substringAfter("/", project.repoName)
        if (owner.isBlank() || repo.isBlank()) {
            sfx.play(SfxType.WARNING_ERROR)
            _uiState.update { it.copy(statusBanner = "Set your GitHub token/owner in Settings first.") }
            return
        }

        sfx.play(SfxType.BUTTON_TAP)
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

            val res = apkDownloader.downloadLatestReleaseApk(
                owner = owner,
                repo = repo,
                githubToken = _uiState.value.githubToken,
                resetPartial = resetPartial
            ) { p ->
                val pct = if (p.totalBytes > 0L) {
                    (p.bytesDownloaded.toFloat() / p.totalBytes.toFloat()).coerceIn(0f, 1f)
                } else {
                    0f
                }
                _uiState.update {
                    it.copy(
                        apkDownloadState = it.apkDownloadState.copy(
                            isVisible = true,
                            isDownloading = true,
                            fileName = p.fileName,
                            progress = pct,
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

            when (res) {
                is ApkDownloadResult.Success -> {
                    sfx.play(SfxType.BUILD_SUCCESS)
                    appendLog(LogLevel.OK, "Downloaded APK ${res.file.name} (${res.releaseTag})", project.id)
                    upsertProject(project.copy(apkLocalPath = res.file.absolutePath, updatedAt = System.currentTimeMillis()))
                    _uiState.update {
                        it.copy(
                            apkDownloadState = it.apkDownloadState.copy(
                                isDownloading = false,
                                progress = 1f,
                                completedFilePath = res.file.absolutePath,
                                errorMessage = null,
                                statusMessage = "Downloaded ${res.releaseTag} — Ready to install"
                            )
                        )
                    }
                }

                is ApkDownloadResult.Failure -> {
                    sfx.play(SfxType.WARNING_ERROR)
                    appendLog(LogLevel.ERR, "APK download failed: ${res.message}", project.id)
                    _uiState.update {
                        it.copy(
                            apkDownloadState = it.apkDownloadState.copy(
                                isDownloading = false,
                                errorMessage = res.message,
                                statusMessage = res.message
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
        sfx.play(SfxType.BUTTON_TAP)
        apkDownloader.cancel()
        downloadJob?.cancel()
        _uiState.update { it.copy(apkDownloadState = ApkDownloadState()) }
    }

    fun installApk(file: File) {
        if (!file.exists()) {
            sfx.play(SfxType.WARNING_ERROR)
            notify("APK file not found")
            return
        }
        sfx.play(SfxType.BUTTON_TAP)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                !appContext.packageManager.canRequestPackageInstalls()
            ) {
                val permIntent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                    data = android.net.Uri.parse("package:${appContext.packageName}")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                appContext.startActivity(permIntent)
                notify("Enable 'Install unknown apps' for Vortex Studio, then tap Install again.")
                return
            }
            val uri = FileProvider.getUriForFile(
                appContext,
                "${appContext.packageName}.fileprovider",
                file
            )
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            appContext.startActivity(installIntent)
        } catch (e: Exception) {
            sfx.play(SfxType.WARNING_ERROR)
            notify("Could not launch installer: ${e.message}")
        }
    }

    fun getCachedApk(repoName: String): File? = apkDownloader.getCachedApkForRepo(repoName)

    fun getPartialBytes(repoName: String): Long = apkDownloader.getPartialBytes(repoName)

    fun resolveFullRepo(project: VortexProject): String {
        val owner = project.githubOwner.ifBlank { _uiState.value.githubOwner }
        val cleanRepo = project.repoName.trim().substringAfterLast("/")
        return if (owner.isNotBlank()) "$owner/$cleanRepo" else cleanRepo
    }

    fun formatBytes(bytes: Long): String {
        if (bytes < 1024L) return "${bytes}B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
        val mb = kb / 1024.0
        return String.format(Locale.US, "%.2f MB", mb)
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
            appendLog(LogLevel.INFO, "Running Vortex Studio system diagnostics...")
            val online = isNetworkAvailable()
            appendLog(
                if (online) LogLevel.OK else LogLevel.ERR,
                "Network Connectivity: ${if (online) "ONLINE" else "OFFLINE"}"
            )
            val s = _uiState.value
            appendLog(
                LogLevel.INFO,
                "Model Queue: ${s.modelPriorityOrder.joinToString(" -> ")} (Primary: ${s.activeModel})"
            )
            appendLog(
                LogLevel.INFO,
                "Timeouts: My Edition = ${BuildMode.MY_EDITION.timeoutLabel} | Standard Modes = ${BuildMode.ANDROID_APP.timeoutLabel}"
            )
            if (s.geminiApiKey.isNotBlank()) {
                val gem = networkClient.verifyGeminiKey(s.geminiApiKey)
                appendLog(
                    if (gem.ok) LogLevel.OK else LogLevel.ERR,
                    "Gemini API Check: ${gem.message} (${gem.latencyMs}ms)"
                )
            } else {
                appendLog(LogLevel.WARN, "Gemini API Check: Key missing")
            }
            if (s.githubToken.isNotBlank()) {
                val gh = networkClient.verifyGitHubToken(s.githubToken)
                appendLog(
                    if (gh.ok) LogLevel.OK else LogLevel.ERR,
                    "GitHub Token Check: ${gh.message} (${gh.latencyMs}ms)"
                )
            } else {
                appendLog(LogLevel.WARN, "GitHub Token Check: PAT missing")
            }
            _uiState.update { it.copy(isDiagnosing = false) }
        }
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
        appendLog(LogLevel.OK, "Saved API credentials locally.")
    }

    fun testGeminiConnection(geminiKey: String) {
        val trimmed = geminiKey.trim()
        if (trimmed.isBlank()) {
            sfx.play(SfxType.WARNING_ERROR)
            notify("Enter a Gemini API key to test.")
            return
        }
        sfx.play(SfxType.BUTTON_TAP)
        _uiState.update { it.copy(isTestingGemini = true) }
        viewModelScope.launch {
            val res = networkClient.verifyGeminiKey(trimmed)
            if (res.ok) {
                sfx.play(SfxType.BUILD_SUCCESS)
                prefs.setGeminiApiKey(trimmed)
                appendLog(LogLevel.OK, "Gemini verified (${res.latencyMs}ms)")
                _uiState.update {
                    it.copy(
                        isTestingGemini = false,
                        geminiApiKey = trimmed,
                        statusBanner = "Gemini connected (${res.latencyMs}ms)"
                    )
                }
            } else {
                sfx.play(SfxType.WARNING_ERROR)
                appendLog(LogLevel.ERR, "Gemini verification failed: ${res.message}")
                _uiState.update {
                    it.copy(
                        isTestingGemini = false,
                        statusBanner = "Gemini error: ${res.message}"
                    )
                }
            }
        }
    }

    fun testGitHubConnection(githubToken: String) {
        val trimmed = githubToken.trim()
        if (trimmed.isBlank()) {
            sfx.play(SfxType.WARNING_ERROR)
            notify("Enter a GitHub Personal Access Token to test.")
            return
        }
        sfx.play(SfxType.BUTTON_TAP)
        _uiState.update { it.copy(isTestingGitHub = true) }
        viewModelScope.launch {
            val res = networkClient.verifyGitHubToken(trimmed)
            if (res.ok) {
                sfx.play(SfxType.BUILD_SUCCESS)
                prefs.setGitHubToken(trimmed)
                val login = res.githubLogin.orEmpty()
                if (login.isNotBlank()) {
                    prefs.setGitHubOwner(login)
                }
                appendLog(LogLevel.OK, "GitHub verified as @$login (${res.latencyMs}ms)")
                _uiState.update {
                    it.copy(
                        isTestingGitHub = false,
                        githubToken = trimmed,
                        githubOwner = login.ifBlank { it.githubOwner },
                        statusBanner = "GitHub connected${if (login.isNotBlank()) " (@$login)" else ""}"
                    )
                }
            } else {
                sfx.play(SfxType.WARNING_ERROR)
                appendLog(LogLevel.ERR, "GitHub verification failed: ${res.message}")
                _uiState.update {
                    it.copy(
                        isTestingGitHub = false,
                        statusBanner = "GitHub error: ${res.message}"
                    )
                }
            }
        }
    }

    fun updateGradientTheme(primaryHex: String, secondaryHex: String) {
        sfx.play(SfxType.BUTTON_TAP)
        val cfg = GradientThemeConfig(
            primaryHex = VortexDefaults.normalizeHex(primaryHex),
            secondaryHex = VortexDefaults.normalizeHex(secondaryHex)
        )
        prefs.setGradientTheme(cfg)
        _uiState.update {
            it.copy(
                gradientTheme = cfg,
                statusBanner = "Theme gradient updated"
            )
        }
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
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun onOff(enabled: Boolean): String = if (enabled) "ON" else "OFF"
}
