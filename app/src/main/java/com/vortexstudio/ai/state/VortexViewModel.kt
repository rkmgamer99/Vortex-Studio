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
        appendLog(LogLevel.INFO, "Vortex Studio ready • Primary model: ${_uiState.value.activeModel}")
        appendLog(
            LogLevel.API,
            "Priority queue (${_uiState.value.modelPriorityOrder.size}): ${_uiState.value.modelPriorityOrder.joinToString(" -> ")}"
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
        val current = _uiState.value.selectedMode
        val targetMode = when (group) {
            WorkspaceGroup.MINECRAFT_PLUGIN -> BuildMode.PLUGIN
            WorkspaceGroup.MINECRAFT_MOD -> BuildMode.MOD
            WorkspaceGroup.APP_GAME -> if (current == BuildMode.GODOT_GAME) BuildMode.GODOT_GAME else BuildMode.ANDROID_APP
            WorkspaceGroup.SCRIPT_AUTOMATION -> BuildMode.SCRIPT
            WorkspaceGroup.MY_EDITION -> BuildMode.MY_EDITION
        }
        _uiState.update { it.copy(selectedMode = targetMode) }
    }

    fun selectMode(mode: BuildMode) {
        sfx.play(SfxType.BUTTON_TAP)
        _uiState.update { it.copy(selectedMode = mode) }
    }

    fun selectPluginPlatform(platform: PluginPlatform) {
        updateWorkspaceConfig { it.copy(pluginPlatform = platform) }
    }

    fun selectModLoader(loader: ModLoader) {
        updateWorkspaceConfig { it.copy(modLoader = loader) }
    }

    fun selectMinecraftVersion(version: String) {
        updateWorkspaceConfig { it.copy(minecraftVersion = version) }
    }

    fun selectScriptRuntime(runtime: ScriptRuntime) {
        updateWorkspaceConfig { it.copy(scriptRuntime = runtime) }
    }

    fun selectGodotPreset(preset: GodotGamePreset) {
        updateWorkspaceConfig { it.copy(godotPreset = preset) }
    }

    fun selectGodotGraphicsTier(tier: GodotGraphicsTier) {
        updateWorkspaceConfig { it.copy(godotGraphicsTier = tier) }
    }

    fun toggleGodotRealismPreset(preset: GodotRealismPreset) {
        updateWorkspaceConfig { current ->
            val next = current.godotRealismPresets.toMutableSet()
            if (!next.add(preset)) next.remove(preset)
            current.copy(godotRealismPresets = next)
        }
    }

    fun applyStarterPrompt() {
        sfx.play(SfxType.BUTTON_TAP)
        val state = _uiState.value
        val starter = when (state.selectedMode) {
            BuildMode.GODOT_GAME -> state.workspaceConfig.godotPreset.starterPrompt
            BuildMode.PLUGIN -> "Create a ${state.workspaceConfig.pluginPlatform.label} plugin for Minecraft ${state.workspaceConfig.minecraftVersion} with /vortex GUI menu, permissions, config.yml, and clean async listeners."
            BuildMode.MOD -> "Create a ${state.workspaceConfig.modLoader.label} mod for Minecraft ${state.workspaceConfig.minecraftVersion} adding custom glowing ore, craftable Vortex toolset, and balanced worldgen."
            BuildMode.SCRIPT -> "Write a robust ${state.workspaceConfig.scriptRuntime.label} automation script with CLI argument parsing, structured logging, retries, and unit tests."
            BuildMode.MY_EDITION -> "Create a custom Minecraft Java launcher APK in Jetpack Compose with profile manager, modpack presets, Java runtime selector, and sleek glass HUD."
            BuildMode.ANDROID_APP -> "Build a sleek dark glassmorphism Android app in Kotlin + Jetpack Compose with persistent storage, smooth animations, and Material 3 navigation."
        }
        _uiState.update { it.copy(promptInput = starter) }
        showBanner("Applied starter prompt for ${state.selectedMode.shortLabel}")
    }

    private fun updateWorkspaceConfig(transform: (WorkspaceBuildConfig) -> WorkspaceBuildConfig) {
        sfx.play(SfxType.BUTTON_TAP)
        _uiState.update { state ->
            val updated = transform(state.workspaceConfig)
            prefs.saveWorkspaceConfig(updated)
            state.copy(workspaceConfig = updated)
        }
    }

    fun updateRepoName(name: String) {
        _uiState.update { it.copy(repoNameInput = name) }
    }

    fun updatePrompt(prompt: String) {
        _uiState.update { it.copy(promptInput = prompt) }
    }

    fun clearEditingProject() {
        _uiState.update { it.copy(editingProjectId = null) }
    }

    fun selectActiveModel(model: String) {
        val sanitized = VortexDefaults.sanitizeModel(model)
        prefs.setActiveModel(sanitized)
        sfx.play(SfxType.BUTTON_TAP)
        _uiState.update { it.copy(activeModel = sanitized) }
        appendLog(LogLevel.API, "Active AI model switched to $sanitized")
    }

    fun moveModelInPriorityOrder(fromIndex: Int, toIndex: Int) {
        val current = _uiState.value.modelPriorityOrder.toMutableList()
        if (fromIndex !in current.indices || toIndex !in current.indices || fromIndex == toIndex) return
        val item = current.removeAt(fromIndex)
        current.add(toIndex, item)
        val sanitized = VortexDefaults.sanitizeModelOrder(current)
        prefs.setModelPriorityOrder(sanitized)
        sfx.play(SfxType.BUTTON_TAP)
        _uiState.update { state ->
            state.copy(modelPriorityOrder = sanitized)
        }
        appendLog(LogLevel.API, "Updated model priority: #${toIndex + 1} $item")
    }

    fun resetModelPriorityOrder() {
        val defaults = VortexDefaults.availableModels
        prefs.setModelPriorityOrder(defaults)
        prefs.setActiveModel(defaults.first())
        sfx.play(SfxType.BUTTON_TAP)
        _uiState.update {
            it.copy(
                modelPriorityOrder = defaults,
                activeModel = defaults.first(),
                statusBanner = "Model priority order reset to default"
            )
        }
        appendLog(LogLevel.INFO, "Reset model priority order to ${defaults.first()} -> ...")
    }

    fun toggleFallback() {
        val next = !_uiState.value.fallbackEnabled
        prefs.setFallbackEnabled(next)
        sfx.play(SfxType.BUTTON_TAP)
        _uiState.update { it.copy(fallbackEnabled = next) }
        appendLog(LogLevel.INFO, "Auto-Fallback (429 / 503 Skip): ${if (next) "ON" else "OFF"}")
    }

    fun toggleAutoFix() {
        val next = !_uiState.value.autoFixEnabled
        prefs.setAutoFixEnabled(next)
        sfx.play(SfxType.BUTTON_TAP)
        _uiState.update { it.copy(autoFixEnabled = next) }
        appendLog(LogLevel.INFO, "Auto-Fix CI Repair: ${if (next) "ON" else "OFF"}")
    }

    fun toggleSfx() {
        val next = !_uiState.value.sfxEnabled
        prefs.setSfxEnabled(next)
        sfx.setUiSoundOptIn(next)
        if (next) sfx.play(SfxType.BUTTON_TAP, force = true)
        _uiState.update { it.copy(sfxEnabled = next) }
    }

    fun previewSfx(type: SfxType) {
        sfx.play(type, force = true)
    }

    fun cycleTimeoutMode() {
        val next = _uiState.value.timeoutMode.next()
        prefs.setTimeoutMode(next)
        sfx.play(SfxType.BUTTON_TAP)
        _uiState.update { it.copy(timeoutMode = next) }
        appendLog(LogLevel.INFO, "Build timeout mode set to ${next.label}")
    }

    fun setTimeoutMode(mode: TimeoutMode) {
        prefs.setTimeoutMode(mode)
        sfx.play(SfxType.BUTTON_TAP)
        _uiState.update { it.copy(timeoutMode = mode) }
    }

    fun saveCredentials(geminiKey: String, githubToken: String, githubOwner: String) {
        val cleanKey = geminiKey.trim()
        val cleanToken = githubToken.trim()
        val cleanOwner = githubOwner.trim().removePrefix("@")
        prefs.setGeminiApiKey(cleanKey)
        prefs.setGitHubToken(cleanToken)
        prefs.setGitHubOwner(cleanOwner)
        sfx.play(SfxType.BUILD_SUCCESS)
        _uiState.update {
            it.copy(
                geminiApiKey = cleanKey,
                githubToken = cleanToken,
                githubOwner = cleanOwner,
                statusBanner = "Credentials saved securely"
            )
        }
        appendLog(LogLevel.OK, "Credentials updated locally")
    }

    fun applyGradientTheme(primaryHex: String, secondaryHex: String) {
        if (!VortexDefaults.isValidHex(primaryHex) || !VortexDefaults.isValidHex(secondaryHex)) {
            sfx.play(SfxType.WARNING_ERROR)
            showBanner("Enter valid #RRGGBB hex codes for both colors")
            return
        }
        val config = GradientThemeConfig(
            primaryHex = VortexDefaults.normalizeHex(primaryHex),
            secondaryHex = VortexDefaults.normalizeHex(secondaryHex)
        )
        prefs.setGradientTheme(config)
        sfx.play(SfxType.BUILD_SUCCESS)
        _uiState.update {
            it.copy(
                gradientTheme = config,
                statusBanner = "Gradient theme applied: ${config.primaryHex} -> ${config.secondaryHex}"
            )
        }
        appendLog(LogLevel.OK, "Theme updated: ${config.primaryHex} -> ${config.secondaryHex}")
    }

    fun testGeminiConnection(candidateKey: String) {
        if (_uiState.value.isTestingGemini) return
        sfx.play(SfxType.BUTTON_TAP)
        viewModelScope.launch {
            _uiState.update { it.copy(isTestingGemini = true, geminiTestResult = null) }
            val res = networkClient.testGeminiConnection(candidateKey, _uiState.value.activeModel)
            val mapped = CredentialTestResult(
                ok = res.ok,
                statusCode = res.statusCode,
                message = res.message,
                latencyMs = res.latencyMs
            )
            _uiState.update { it.copy(isTestingGemini = false, geminiTestResult = mapped) }
            appendLog(if (res.ok) LogLevel.OK else LogLevel.ERR, "Gemini test (${res.latencyMs}ms): ${res.message}")
        }
    }

    fun testGitHubConnection(candidateToken: String) {
        if (_uiState.value.isTestingGitHub) return
        sfx.play(SfxType.BUTTON_TAP)
        viewModelScope.launch {
            _uiState.update { it.copy(isTestingGitHub = true, githubTestResult = null) }
            val res = networkClient.testGitHubConnection(candidateToken)
            val mapped = CredentialTestResult(
                ok = res.ok,
                statusCode = res.statusCode,
                message = res.message,
                latencyMs = res.latencyMs,
                detail = res.githubLogin.orEmpty()
            )
            _uiState.update { state ->
                val nextOwner = if (res.ok && state.githubOwner.isBlank() && !res.githubLogin.isNullOrBlank()) {
                    prefs.setGitHubOwner(res.githubLogin)
                    res.githubLogin
                } else {
                    state.githubOwner
                }
                state.copy(
                    isTestingGitHub = false,
                    githubTestResult = mapped,
                    githubOwner = nextOwner
                )
            }
            appendLog(if (res.ok) LogLevel.OK else LogLevel.ERR, "GitHub test (${res.latencyMs}ms): ${res.message}")
        }
    }

    fun startBuild() {
        val state = _uiState.value
        if (state.isBuilding) return

        val repoName = state.repoNameInput.trim().replace(" ", "-")
        val prompt = state.promptInput.trim()
        if (repoName.isBlank() || prompt.isBlank()) {
            sfx.play(SfxType.WARNING_ERROR)
            showBanner("Enter both a repository name and a build prompt")
            return
        }
        if (state.geminiApiKey.isBlank()) {
            sfx.play(SfxType.WARNING_ERROR)
            showBanner("Add your Gemini API key in Settings first")
            _uiState.update { it.copy(selectedTab = VortexTab.SETTINGS) }
            return
        }

        val projectId = state.editingProjectId ?: UUID.randomUUID().toString()
        val existing = state.projects.firstOrNull { it.id == projectId }
        val project = VortexProject(
            id = projectId,
            name = existing?.name ?: repoName,
            repoName = repoName,
            fullRepoName = existing?.fullRepoName.orEmpty(),
            mode = state.selectedMode,
            prompt = prompt,
            status = BuildStatus.GENERATING,
            modelUsed = state.activeModel,
            workspaceConfig = state.workspaceConfig,
            updatedAt = System.currentTimeMillis()
        )
        upsertProject(project)

        sfx.play(SfxType.BUILD_START)
        _uiState.update {
            it.copy(
                isBuilding = true,
                selectedTab = VortexTab.LIVE,
                activeProjectLogFilterId = projectId,
                buildSuccessBadge = null
            )
        }

        viewModelScope.launch {
            appendLog(LogLevel.BUILD, "Starting ${state.selectedMode.label} build for '$repoName'", projectId)
            val apiResult = networkClient.geminiClient.generateWithFallback(
                apiKey = state.geminiApiKey,
                startingModel = state.activeModel,
                autoFallbackEnabled = state.fallbackEnabled,
                mode = state.selectedMode,
                repoName = repoName,
                prompt = prompt,
                workspaceConfig = state.workspaceConfig,
                modelPriorityOrder = state.modelPriorityOrder,
                timeoutOverrideSeconds = state.timeoutMode.seconds,
                onAttemptStart = { model, timeoutSec, attemptIdx, total ->
                    appendLog(LogLevel.API, "Calling $model ($attemptIdx/$total • timeout ${timeoutSec}s)...", projectId)
                },
                onModelFailed = { model, code, reason ->
                    appendLog(LogLevel.WARN, "$model failed [$code]: $reason", projectId)
                },
                onModelSwitch = { fromModel, toModel, reason ->
                    appendLog(LogLevel.WARN, "Auto-Fallback: $fromModel -> $toModel ($reason)", projectId)
                }
            )

            when (apiResult) {
                is ApiResult.Failure -> {
                    sfx.play(SfxType.WARNING_ERROR)
                    upsertProject(project.copy(status = BuildStatus.FAILED, updatedAt = System.currentTimeMillis()))
                    appendLog(LogLevel.ERR, "Generation failed: ${apiResult.message}", projectId)
                    _uiState.update {
                        it.copy(
                            isBuilding = false,
                            statusBanner = "Build failed: ${apiResult.message}"
                        )
                    }
                }

                is ApiResult.Success -> {
                    appendLog(
                        LogLevel.OK,
                        "Generated via ${apiResult.modelUsed} in ${apiResult.latencyMs}ms (switches: ${apiResult.fallbackSwitches})",
                        projectId
                    )
                    val parsedPlan = try {
                        networkClient.parseBuildPlan(apiResult.content)
                    } catch (e: Exception) {
                        sfx.play(SfxType.WARNING_ERROR)
                        upsertProject(project.copy(status = BuildStatus.FAILED, updatedAt = System.currentTimeMillis()))
                        appendLog(LogLevel.ERR, "JSON parse error: ${e.message}", projectId)
                        _uiState.update { it.copy(isBuilding = false, statusBanner = "Invalid JSON returned by AI") }
                        return@launch
                    }

                    val workflowYaml = ProjectTemplateGenerator.generatePersistentSigningWorkflowYaml(
                        mode = state.selectedMode,
                        repoName = repoName,
                        config = state.workspaceConfig
                    )
                    val finalFiles = parsedPlan.files.toMutableList()
                    if (finalFiles.none { it.path == ".github/workflows/build.yml" }) {
                        finalFiles.add(GeneratedFileSpec(".github/workflows/build.yml", workflowYaml))
                    }

                    if (state.githubToken.isNotBlank()) {
                        upsertProject(
                            project.copy(
                                status = BuildStatus.PUSHING,
                                modelUsed = apiResult.modelUsed,
                                summary = parsedPlan.summary,
                                filesCount = finalFiles.size,
                                updatedAt = System.currentTimeMillis()
                            )
                        )
                        appendLog(LogLevel.BUILD, "Pushing ${finalFiles.size} files to GitHub...", projectId)
                        val pushRes = networkClient.pushFilesToGitHub(
                            token = state.githubToken,
                            owner = state.githubOwner,
                            repoName = repoName,
                            files = finalFiles,
                            commitMessage = "feat: ${parsedPlan.summary}"
                        )
                        if (pushRes.ok) {
                            sfx.play(SfxType.BUILD_SUCCESS)
                            upsertProject(
                                project.copy(
                                    status = BuildStatus.SUCCESS,
                                    fullRepoName = pushRes.repoFullName,
                                    modelUsed = apiResult.modelUsed,
                                    summary = parsedPlan.summary,
                                    filesCount = finalFiles.size,
                                    githubUrl = pushRes.htmlUrl,
                                    updatedAt = System.currentTimeMillis()
                                )
                            )
                            appendLog(LogLevel.OK, pushRes.message, projectId)
                            _uiState.update {
                                it.copy(
                                    isBuilding = false,
                                    editingProjectId = null,
                                    buildSuccessBadge = "${finalFiles.size} files pushed",
                                    statusBanner = "Build pushed to ${pushRes.repoFullName}"
                                )
                            }
                        } else {
                            sfx.play(SfxType.WARNING_ERROR)
                            upsertProject(
                                project.copy(
                                    status = BuildStatus.FAILED,
                                    modelUsed = apiResult.modelUsed,
                                    summary = parsedPlan.summary,
                                    filesCount = finalFiles.size,
                                    updatedAt = System.currentTimeMillis()
                                )
                            )
                            appendLog(LogLevel.ERR, pushRes.message, projectId)
                            _uiState.update { it.copy(isBuilding = false, statusBanner = pushRes.message) }
                        }
                    } else {
                        sfx.play(SfxType.BUILD_SUCCESS)
                        upsertProject(
                            project.copy(
                                status = BuildStatus.SUCCESS,
                                modelUsed = apiResult.modelUsed,
                                summary = parsedPlan.summary,
                                filesCount = finalFiles.size,
                                updatedAt = System.currentTimeMillis()
                            )
                        )
                        appendLog(LogLevel.OK, "Plan ready (${finalFiles.size} files). Add GitHub token to auto-push.", projectId)
                        _uiState.update {
                            it.copy(
                                isBuilding = false,
                                editingProjectId = null,
                                buildSuccessBadge = "${finalFiles.size} files ready",
                                statusBanner = "Generated ${finalFiles.size} files via ${apiResult.modelUsed}"
                            )
                        }
                    }
                }
            }
        }
    }

    fun openProjectInBuild(project: VortexProject) {
        sfx.play(SfxType.BUTTON_TAP)
        _uiState.update {
            it.copy(
                selectedTab = VortexTab.BUILD,
                selectedMode = project.mode,
                workspaceConfig = project.workspaceConfig,
                repoNameInput = project.repoName,
                promptInput = project.prompt,
                editingProjectId = project.id
            )
        }
    }

    fun rebuildProject(project: VortexProject) {
        openProjectInBuild(project)
        startBuild()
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

    fun deleteProject(projectId: String) {
        sfx.play(SfxType.BUTTON_TAP)
        _uiState.update { state ->
            val remaining = state.projects.filterNot { it.id == projectId }
            prefs.saveProjects(remaining)
            state.copy(projects = remaining, statusBanner = "Project removed")
        }
    }

    fun downloadApk(project: VortexProject, resetPartial: Boolean = false) {
        val state = _uiState.value
        val fullRepo = resolveFullRepo(project)
        val owner = fullRepo.substringBefore("/", state.githubOwner).trim()
        val repo = fullRepo.substringAfter("/", project.repoName).trim()

        downloadJob?.cancel()
        downloadJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    apkDownloadState = ApkDownloadState(
                        activeProjectId = project.id,
                        repoName = repo,
                        isDownloading = true,
                        statusMessage = "Starting download..."
                    )
                )
            }
            val result = apkDownloader.downloadLatestReleaseApk(
                owner = owner,
                repo = repo,
                githubToken = state.githubToken,
                resetPartial = resetPartial,
                onProgress = { progress ->
                    _uiState.update {
                        it.copy(
                            apkDownloadState = ApkDownloadState(
                                activeProjectId = project.id,
                                repoName = repo,
                                fileName = progress.fileName,
                                isDownloading = true,
                                isResuming = progress.isResuming,
                                bytesDownloaded = progress.bytesDownloaded,
                                totalBytes = progress.totalBytes,
                                attempt = progress.attempt,
                                maxAttempts = progress.maxAttempts,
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
                                isPaused = false,
                                downloadedFilePath = result.file.absolutePath,
                                releaseTag = result.releaseTag,
                                statusMessage = "Downloaded ${result.file.name}"
                            ),
                            statusBanner = "APK ready to install"
                        )
                    }
                }
                is ApkDownloadResult.Failure -> {
                    sfx.play(SfxType.WARNING_ERROR)
                    _uiState.update {
                        it.copy(
                            apkDownloadState = it.apkDownloadState.copy(
                                isDownloading = false,
                                isPaused = result.partialBytes > 0L,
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
                    isPaused = true,
                    statusMessage = "Download paused"
                )
            )
        }
    }

    fun dismissDownload() {
        apkDownloader.cancel()
        downloadJob?.cancel()
        _uiState.update { it.copy(apkDownloadState = ApkDownloadState()) }
    }

    fun installApk(file: File) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !appContext.packageManager.canRequestPackageInstalls()) {
                val settingsIntent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${appContext.packageName}")
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                appContext.startActivity(settingsIntent)
                showBanner("Allow APK installs from Vortex Studio, then tap Install again")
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
            showBanner("Could not launch installer: ${e.message}")
        }
    }

    fun getCachedApk(repoName: String): File? = apkDownloader.getCachedApkForRepo(repoName)

    fun getPartialBytes(repoName: String): Long = apkDownloader.getPartialBytes(repoName)

    fun resolveFullRepo(project: VortexProject): String {
        if (project.fullRepoName.isNotBlank()) return project.fullRepoName
        val owner = _uiState.value.githubOwner.trim()
        return if (owner.isNotBlank()) "$owner/${project.repoName}" else project.repoName
    }

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        return when {
            mb >= 1.0 -> String.format(Locale.US, "%.2f MB", mb)
            kb >= 1.0 -> String.format(Locale.US, "%.1f KB", kb)
            else -> "$bytes B"
        }
    }

    fun setLogFilter(filter: LogFilter) {
        _uiState.update { it.copy(activeLogFilter = filter) }
    }

    fun clearProjectLogFilter() {
        _uiState.update { it.copy(activeProjectLogFilterId = null) }
    }

    fun clearLogs() {
        _uiState.update { it.copy(logs = emptyList()) }
        appendLog(LogLevel.INFO, "Logs cleared")
    }

    fun runDiagnostics() {
        if (_uiState.value.isDiagnosing) return
        sfx.play(SfxType.BUTTON_TAP)
        viewModelScope.launch {
            _uiState.update { it.copy(isDiagnosing = true) }
            val online = hasInternetConnection()
            appendLog(if (online) LogLevel.OK else LogLevel.ERR, "Network: ${if (online) "Online" else "Offline"}")
            val state = _uiState.value
            if (state.geminiApiKey.isNotBlank()) {
                val g = networkClient.testGeminiConnection(state.geminiApiKey, state.activeModel)
                appendLog(if (g.ok) LogLevel.OK else LogLevel.WARN, "Gemini (${state.activeModel}): ${g.message} (${g.latencyMs}ms)")
            } else {
                appendLog(LogLevel.WARN, "Gemini API key missing")
            }
            if (state.githubToken.isNotBlank()) {
                val gh = networkClient.testGitHubConnection(state.githubToken)
                appendLog(if (gh.ok) LogLevel.OK else LogLevel.WARN, "GitHub: ${gh.message} (${gh.latencyMs}ms)")
            } else {
                appendLog(LogLevel.WARN, "GitHub token missing (optional for plan-only)")
            }
            _uiState.update { it.copy(isDiagnosing = false) }
        }
    }

    fun showBanner(message: String) {
        _uiState.update { it.copy(statusBanner = message) }
    }

    fun clearBanner() {
        _uiState.update { it.copy(statusBanner = null) }
    }

    private fun upsertProject(project: VortexProject) {
        _uiState.update { state ->
            val existingIdx = state.projects.indexOfFirst { it.id == project.id }
            val updatedList = state.projects.toMutableList()
            if (existingIdx >= 0) {
                updatedList[existingIdx] = project
            } else {
                updatedList.add(0, project)
            }
            prefs.saveProjects(updatedList)
            state.copy(projects = updatedList)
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
            val capped = (state.logs + entry).takeLast(400)
            state.copy(logs = capped)
        }
    }

    private fun hasInternetConnection(): Boolean {
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }
}
