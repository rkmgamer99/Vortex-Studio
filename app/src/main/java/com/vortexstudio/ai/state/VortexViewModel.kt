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
import com.vortexstudio.ai.model.CredentialTestResult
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
        addLog(LogLevel.OK, "Vortex Studio initialized with dual gradient accent engine & Gemini priority queue.")
    }

    fun selectTab(tab: VortexTab) {
        sfx.play(SfxType.TAB_SWITCH)
        _uiState.update { it.copy(selectedTab = tab) }
    }

    fun selectWorkspaceGroup(group: WorkspaceGroup) {
        sfx.play(SfxType.BUTTON_TAP)
        val targetMode = when (group) {
            WorkspaceGroup.MINECRAFT_PLUGIN -> BuildMode.PLUGIN
            WorkspaceGroup.MINECRAFT_MOD -> BuildMode.MOD
            WorkspaceGroup.APP_GAME -> BuildMode.ANDROID_APP
            WorkspaceGroup.SCRIPT_AUTOMATION -> BuildMode.SCRIPT
            WorkspaceGroup.MY_EDITION -> BuildMode.MY_EDITION
        }
        _uiState.update { it.copy(selectedMode = targetMode) }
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

    fun selectPluginPlatform(platform: PluginPlatform) {
        sfx.play(SfxType.BUTTON_TAP)
        _uiState.update {
            val cfg = it.workspaceConfig.copy(pluginPlatform = platform)
            prefs.saveWorkspaceConfig(cfg)
            it.copy(workspaceConfig = cfg)
        }
    }

    fun selectModLoader(loader: ModLoader) {
        sfx.play(SfxType.BUTTON_TAP)
        _uiState.update {
            val cfg = it.workspaceConfig.copy(modLoader = loader)
            prefs.saveWorkspaceConfig(cfg)
            it.copy(workspaceConfig = cfg)
        }
    }

    fun selectMinecraftVersion(ver: String) {
        sfx.play(SfxType.BUTTON_TAP)
        _uiState.update {
            val cfg = it.workspaceConfig.copy(minecraftVersion = ver)
            prefs.saveWorkspaceConfig(cfg)
            it.copy(workspaceConfig = cfg)
        }
    }

    fun selectScriptRuntime(runtime: ScriptRuntime) {
        sfx.play(SfxType.BUTTON_TAP)
        _uiState.update {
            val cfg = it.workspaceConfig.copy(scriptRuntime = runtime)
            prefs.saveWorkspaceConfig(cfg)
            it.copy(workspaceConfig = cfg)
        }
    }

    fun selectGodotPreset(preset: GodotGamePreset) {
        sfx.play(SfxType.BUTTON_TAP)
        _uiState.update {
            val cfg = it.workspaceConfig.copy(godotPreset = preset)
            prefs.saveWorkspaceConfig(cfg)
            it.copy(workspaceConfig = cfg)
        }
    }

    fun selectGodotGraphicsTier(tier: GodotGraphicsTier) {
        sfx.play(SfxType.BUTTON_TAP)
        _uiState.update {
            val cfg = it.workspaceConfig.copy(godotGraphicsTier = tier)
            prefs.saveWorkspaceConfig(cfg)
            it.copy(workspaceConfig = cfg)
        }
    }

    fun toggleGodotRealismFeature(feature: GodotRealismPreset) {
        sfx.play(SfxType.BUTTON_TAP)
        _uiState.update {
            val current = it.workspaceConfig.godotRealismFeatures.toMutableSet()
            if (current.contains(feature)) {
                current.remove(feature)
            } else {
                current.add(feature)
            }
            val cfg = it.workspaceConfig.copy(godotRealismFeatures = current)
            prefs.saveWorkspaceConfig(cfg)
            it.copy(workspaceConfig = cfg)
        }
    }

    fun applyStarterPrompt() {
        val preset = _uiState.value.workspaceConfig.godotPreset
        _uiState.update { it.copy(promptInput = preset.starterPrompt) }
        sfx.play(SfxType.BUTTON_TAP)
        addLog(LogLevel.INFO, "Applied starter prompt for Godot preset: ${preset.label}")
    }

    fun setActiveModel(model: String) {
        val sanitized = VortexDefaults.sanitizeModel(model)
        prefs.setActiveModel(sanitized)
        _uiState.update { it.copy(activeModel = sanitized) }
        sfx.play(SfxType.BUTTON_TAP)
        addLog(LogLevel.INFO, "Active AI model set to: $sanitized")
    }

    fun moveModelUp(model: String) {
        val current = _uiState.value.modelPriorityOrder.toMutableList()
        val idx = current.indexOf(model)
        if (idx > 0) {
            val temp = current[idx - 1]
            current[idx - 1] = current[idx]
            current[idx] = temp
            prefs.setModelPriorityOrder(current)
            _uiState.update { it.copy(modelPriorityOrder = current) }
            sfx.play(SfxType.BUTTON_TAP)
            addLog(LogLevel.INFO, "Moved $model up in priority order")
        }
    }

    fun moveModelDown(model: String) {
        val current = _uiState.value.modelPriorityOrder.toMutableList()
        val idx = current.indexOf(model)
        if (idx in 0 until current.lastIndex) {
            val temp = current[idx + 1]
            current[idx + 1] = current[idx]
            current[idx] = temp
            prefs.setModelPriorityOrder(current)
            _uiState.update { it.copy(modelPriorityOrder = current) }
            sfx.play(SfxType.BUTTON_TAP)
            addLog(LogLevel.INFO, "Moved $model down in priority order")
        }
    }

    fun resetModelOrder() {
        val def = VortexDefaults.availableModels
        prefs.setModelPriorityOrder(def)
        _uiState.update { it.copy(modelPriorityOrder = def, activeModel = def.first()) }
        prefs.setActiveModel(def.first())
        sfx.play(SfxType.BUTTON_TAP)
        addLog(LogLevel.INFO, "Reset AI model priority order to default queue")
    }

    fun toggleFallback() {
        val next = !_uiState.value.fallbackEnabled
        prefs.setFallbackEnabled(next)
        _uiState.update { it.copy(fallbackEnabled = next) }
        sfx.play(SfxType.BUTTON_TAP)
        addLog(LogLevel.INFO, "AI Auto-Fallback set to: ${if (next) "ENABLED (429/503 skip)" else "DISABLED"}")
    }

    fun toggleAutoFix() {
        val next = !_uiState.value.autoFixEnabled
        prefs.setAutoFixEnabled(next)
        _uiState.update { it.copy(autoFixEnabled = next) }
        sfx.play(SfxType.BUTTON_TAP)
        addLog(LogLevel.INFO, "AI Auto-Fix set to: ${if (next) "ENABLED" else "DISABLED"}")
    }

    fun toggleSfx() {
        val next = !_uiState.value.sfxEnabled
        prefs.setSfxEnabled(next)
        sfx.setUiSoundOptIn(next)
        _uiState.update { it.copy(sfxEnabled = next) }
        if (next) {
            sfx.play(SfxType.BUTTON_TAP, force = true)
        }
    }

    fun testSfx(type: SfxType = SfxType.BUTTON_TAP) {
        sfx.play(type, force = true)
    }

    fun selectTimeoutMode(mode: TimeoutMode) {
        prefs.setTimeoutMode(mode)
        _uiState.update { it.copy(timeoutMode = mode) }
        sfx.play(SfxType.BUTTON_TAP)
        addLog(LogLevel.INFO, "Global timeout set to: ${mode.label}")
    }

    fun cycleTimeout() {
        val current = _uiState.value.timeoutMode
        val next = if (current == TimeoutMode.STANDARD) TimeoutMode.EXTENDED_LAUNCHER else TimeoutMode.STANDARD
        selectTimeoutMode(next)
    }

    fun applyGradientTheme(primaryHex: String, secondaryHex: String) {
        val p = if (VortexDefaults.isValidHex(primaryHex)) VortexDefaults.normalizeHex(primaryHex) else "#00D4FF"
        val s = if (VortexDefaults.isValidHex(secondaryHex)) VortexDefaults.normalizeHex(secondaryHex) else "#9D4EDD"
        val config = GradientThemeConfig(primaryHex = p, secondaryHex = s)
        prefs.setGradientTheme(config)
        _uiState.update { it.copy(gradientTheme = config) }
        sfx.play(SfxType.BUILD_SUCCESS)
        addLog(LogLevel.OK, "Applied gradient theme: Left $p ➔ Right $s across app UI.")
    }

    fun saveCredentials(apiKey: String, githubToken: String) {
        val cleanApi = apiKey.trim()
        val cleanToken = githubToken.trim()
        prefs.setGeminiApiKey(cleanApi)
        prefs.setGitHubToken(cleanToken)
        _uiState.update {
            it.copy(
                geminiApiKey = cleanApi,
                githubToken = cleanToken,
                statusBanner = "Credentials saved and auto-trimmed."
            )
        }
        sfx.play(SfxType.BUTTON_TAP)
        addLog(LogLevel.OK, "Saved Gemini & GitHub credentials.")
    }

    fun testGeminiApiKey(candidateKey: String) {
        val key = candidateKey.trim().ifBlank { _uiState.value.geminiApiKey.trim() }
        if (key.isBlank()) {
            sfx.play(SfxType.WARNING_ERROR)
            _uiState.update {
                it.copy(
                    geminiTestResult = CredentialTestResult(false, "Please enter a Gemini API Key first.")
                )
            }
            return
        }

        _uiState.update { it.copy(isTestingGemini = true, geminiTestResult = null) }
        sfx.play(SfxType.BUTTON_TAP)
        viewModelScope.launch {
            val activeModel = _uiState.value.activeModel
            val result = networkClient.testGeminiConnection(key, activeModel)
            _uiState.update {
                it.copy(
                    isTestingGemini = false,
                    geminiTestResult = CredentialTestResult(
                        success = result.ok,
                        message = result.message,
                        latencyMs = result.latencyMs
                    )
                )
            }
            if (result.ok) {
                sfx.play(SfxType.BUILD_SUCCESS)
                addLog(LogLevel.OK, "Gemini API test OK (${result.latencyMs}ms): ${result.message}")
            } else {
                sfx.play(SfxType.WARNING_ERROR)
                addLog(LogLevel.ERR, "Gemini API test FAILED: ${result.message}")
            }
        }
    }

    fun testGitHubToken(candidateToken: String) {
        val token = candidateToken.trim().ifBlank { _uiState.value.githubToken.trim() }
        if (token.isBlank()) {
            sfx.play(SfxType.WARNING_ERROR)
            _uiState.update {
                it.copy(
                    githubTestResult = CredentialTestResult(false, "Please enter a GitHub Personal Access Token first.")
                )
            }
            return
        }

        _uiState.update { it.copy(isTestingGitHub = true, githubTestResult = null) }
        sfx.play(SfxType.BUTTON_TAP)
        viewModelScope.launch {
            val result = networkClient.testGitHubConnection(token)
            _uiState.update {
                it.copy(
                    isTestingGitHub = false,
                    githubTestResult = CredentialTestResult(
                        success = result.ok,
                        message = result.message,
                        latencyMs = result.latencyMs
                    ),
                    githubOwner = if (result.ok && !result.githubLogin.isNullOrBlank()) {
                        result.githubLogin
                    } else it.githubOwner
                )
            }
            if (result.ok) {
                if (!result.githubLogin.isNullOrBlank()) {
                    prefs.setGitHubOwner(result.githubLogin)
                }
                sfx.play(SfxType.BUILD_SUCCESS)
                addLog(LogLevel.OK, "GitHub PAT OK (${result.latencyMs}ms) User: ${result.githubLogin.orEmpty()}")
            } else {
                sfx.play(SfxType.WARNING_ERROR)
                addLog(LogLevel.ERR, "GitHub PAT test FAILED: ${result.message}")
            }
        }
    }

    fun clearBanner() {
        _uiState.update { it.copy(statusBanner = null) }
    }

    fun addLog(level: LogLevel, message: String, projectId: String? = null, model: String? = null, timeout: Long? = null) {
        val entry = LogEntry(
            id = logIdSeq.getAndIncrement(),
            timestamp = timeFormat.format(Date()),
            level = level,
            message = message,
            projectId = projectId,
            modelUsed = model,
            timeoutSeconds = timeout
        )
        _uiState.update { it.copy(logs = it.logs + entry) }
    }

    fun clearLogs() {
        _uiState.update { it.copy(logs = emptyList()) }
        sfx.play(SfxType.BUTTON_TAP)
    }

    fun setLogFilter(filter: LogFilter) {
        _uiState.update { it.copy(activeLogFilter = filter) }
        sfx.play(SfxType.BUTTON_TAP)
    }

    fun clearProjectFilter() {
        _uiState.update { it.copy(activeProjectLogFilterId = null) }
    }

    fun setProjectFilter(projectId: String) {
        _uiState.update { it.copy(activeProjectLogFilterId = projectId, selectedTab = VortexTab.LIVE) }
    }

    fun notifyBanner(msg: String) {
        _uiState.update { it.copy(statusBanner = msg) }
    }

    fun getCachedApk(repoName: String): File? = apkDownloader.getCachedApkForRepo(repoName)

    fun getPartialBytes(repoName: String): Long = apkDownloader.getPartialBytes(repoName)

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0) return "0 B"
        val units = arrayOf("B", "KB", "MB", "GB")
        val digitGroups = (Math.log10(bytes.toDouble()) / Math.log10(1024.0)).toInt().coerceIn(0, units.lastIndex)
        return String.format(Locale.US, "%.1f %s", bytes / Math.pow(1024.0, digitGroups.toDouble()), units[digitGroups])
    }

    fun resolveFullRepo(p: VortexProject): String {
        val owner = _uiState.value.githubOwner.ifBlank { "vortex-user" }
        return "$owner/${p.name}"
    }

    fun openInBuild(p: VortexProject) {
        _uiState.update {
            it.copy(
                selectedTab = VortexTab.BUILD,
                selectedMode = p.mode,
                repoNameInput = p.name,
                promptInput = p.prompt,
                editingProjectId = p.id
            )
        }
        sfx.play(SfxType.TAB_SWITCH)
    }

    fun deleteProject(id: String) {
        val list = _uiState.value.projects.filterNot { it.id == id }
        prefs.saveProjects(list)
        _uiState.update { it.copy(projects = list) }
        sfx.play(SfxType.BUTTON_TAP)
        addLog(LogLevel.INFO, "Deleted project $id")
    }

    fun startBuild() {
        val prompt = _uiState.value.promptInput.trim()
        val repo = _uiState.value.repoNameInput.trim().ifBlank { "VortexApp-" + System.currentTimeMillis() % 10000 }
        val apiKey = _uiState.value.geminiApiKey.trim()
        if (apiKey.isBlank()) {
            sfx.play(SfxType.WARNING_ERROR)
            notifyBanner("Gemini API key is required in Settings.")
            return
        }
        if (prompt.isBlank()) {
            sfx.play(SfxType.WARNING_ERROR)
            notifyBanner("Please provide a prompt description.")
            return
        }

        val mode = _uiState.value.selectedMode
        val config = _uiState.value.workspaceConfig
        val activeModel = _uiState.value.activeModel
        val priorityOrder = _uiState.value.modelPriorityOrder
        val fallback = _uiState.value.fallbackEnabled

        val projectId = _uiState.value.editingProjectId ?: UUID.randomUUID().toString()
        val newProject = VortexProject(
            id = projectId,
            name = repo,
            mode = mode,
            targetTag = mode.targetTag,
            prompt = prompt,
            lastUpdated = System.currentTimeMillis(),
            status = BuildStatus.GENERATING,
            statusDetail = "Generating architecture via $activeModel...",
            workspaceConfig = config
        )

        val currentProjects = _uiState.value.projects.filterNot { it.id == projectId } + newProject
        prefs.saveProjects(currentProjects)
        _uiState.update {
            it.copy(
                isBuilding = true,
                projects = currentProjects,
                selectedTab = VortexTab.LIVE
            )
        }

        sfx.play(SfxType.BUILD_START)
        addLog(LogLevel.BUILD, "=== STARTING BUILD FOR $repo [${mode.label}] ===", projectId)

        viewModelScope.launch {
            val result = networkClient.generateBuildPlan(
                apiKey = apiKey,
                model = activeModel,
                autoFallbackEnabled = fallback,
                mode = mode,
                repoName = repo,
                prompt = prompt,
                workspaceConfig = config,
                modelPriorityOrder = priorityOrder,
                onAttemptStart = { m, t, idx, total ->
                    addLog(LogLevel.API, "Attempt $idx/$total: Querying $m (Timeout: ${t}s)", projectId, m, t)
                },
                onModelFailed = { m, code, reason ->
                    addLog(LogLevel.WARN, "Model $m failed [HTTP $code]: $reason", projectId, m)
                },
                onModelSwitch = { from, to, reason ->
                    addLog(LogLevel.WARN, "Auto-fallback: Switching from $from to $to ($reason)", projectId)
                }
            )

            when (result) {
                is ApiResult.Success -> {
                    sfx.play(SfxType.BUILD_SUCCESS)
                    addLog(LogLevel.OK, "Generated project architecture successfully via ${result.modelUsed} (${result.latencyMs}ms)", projectId, result.modelUsed)
                    val updated = _uiState.value.projects.map {
                        if (it.id == projectId) it.copy(status = BuildStatus.COMPLETED, statusDetail = "Ready / Built via ${result.modelUsed}") else it
                    }
                    prefs.saveProjects(updated)
                    _uiState.update { it.copy(isBuilding = false, projects = updated, buildSuccessBadge = "Built with ${result.modelUsed}") }
                }
                is ApiResult.Failure -> {
                    sfx.play(SfxType.WARNING_ERROR)
                    addLog(LogLevel.ERR, "Build generation failed: ${result.message}", projectId, result.modelAttempted)
                    val updated = _uiState.value.projects.map {
                        if (it.id == projectId) it.copy(status = BuildStatus.FAILED, statusDetail = "Failed: ${result.message}", lastError = result.message) else it
                    }
                    prefs.saveProjects(updated)
                    _uiState.update { it.copy(isBuilding = false, projects = updated) }
                }
            }
        }
    }

    fun downloadApk(p: VortexProject, resume: Boolean) {
        // Handled via ApkDownloader
        val owner = _uiState.value.githubOwner.trim()
        val token = _uiState.value.githubToken.trim()
        if (owner.isBlank()) {
            notifyBanner("GitHub owner is required to download release APK.")
            return
        }
        _uiState.update {
            it.copy(
                apkDownloadState = ApkDownloadState(
                    projectId = p.id,
                    fileName = "${p.name}.apk",
                    isDownloading = true,
                    statusMessage = "Connecting to GitHub Releases..."
                )
            )
        }
        downloadJob = viewModelScope.launch {
            val result = apkDownloader.downloadLatestReleaseApk(
                owner = owner,
                repo = p.name,
                githubToken = token,
                resetPartial = !resume,
                onProgress = { prog ->
                    _uiState.update {
                        it.copy(
                            apkDownloadState = it.apkDownloadState.copy(
                                fileName = prog.fileName,
                                bytesDownloaded = prog.bytesDownloaded,
                                totalBytes = prog.totalBytes,
                                attempt = prog.attempt,
                                maxAttempts = prog.maxAttempts,
                                isResuming = prog.isResuming,
                                statusMessage = prog.statusMessage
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
                                completedFile = result.file,
                                statusMessage = "APK Downloaded!"
                            )
                        )
                    }
                }
                is ApkDownloadResult.Failure -> {
                    sfx.play(SfxType.WARNING_ERROR)
                    _uiState.update {
                        it.copy(
                            apkDownloadState = it.apkDownloadState.copy(
                                isDownloading = false,
                                error = result.message,
                                statusMessage = "Download failed"
                            )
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
            it.copy(apkDownloadState = it.apkDownloadState.copy(isDownloading = false, isPaused = true, statusMessage = "Download paused."))
        }
    }

    fun dismissDownload() {
        apkDownloader.cancel()
        downloadJob?.cancel()
        _uiState.update { it.copy(apkDownloadState = ApkDownloadState()) }
    }

    fun installApk(file: File) {
        try {
            val uri = FileProvider.getUriForFile(appContext, "${appContext.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            appContext.startActivity(intent)
        } catch (e: Exception) {
            notifyBanner("Failed to launch installer: ${e.message}")
        }
    }

    fun diagnoseEnvironment() {
        sfx.play(SfxType.BUTTON_TAP)
        _uiState.update { it.copy(isDiagnosing = true) }
        viewModelScope.launch {
            addLog(LogLevel.INFO, "--- SYSTEM DIAGNOSTICS ---")
            addLog(LogLevel.INFO, "App: Vortex Studio | SDK: ${Build.VERSION.SDK_INT} | Model: ${Build.MODEL}")
            addLog(LogLevel.INFO, "Active AI Model: ${_uiState.value.activeModel} (Fallback: ${_uiState.value.fallbackEnabled})")
            addLog(LogLevel.INFO, "Model Priority Queue: ${_uiState.value.modelPriorityOrder.joinToString(" ➔ ")}")
            addLog(LogLevel.INFO, "Active Gradient Theme: ${_uiState.value.gradientTheme.primaryHex} to ${_uiState.value.gradientTheme.secondaryHex}")
            val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            val net = cm?.activeNetwork
            val caps = cm?.getNetworkCapabilities(net)
            val isInternet = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
            addLog(if (isInternet) LogLevel.OK else LogLevel.ERR, "Internet Connectivity: ${if (isInternet) "ONLINE" else "OFFLINE"}")
            _uiState.update { it.copy(isDiagnosing = false) }
            sfx.play(SfxType.BUILD_SUCCESS)
        }
    }
}
