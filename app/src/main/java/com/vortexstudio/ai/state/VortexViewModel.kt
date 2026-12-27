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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit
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
    val activeModel: String = VortexDefaults.DEFAULT_MODEL,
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
    private val ghClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()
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
        appendLog(LogLevel.INFO, "Vortex Studio initialized • Engine ${prefs.getActiveModel()} ready")
        sfx.play(SfxType.APP_LAUNCH)
    }

    fun playSfx(type: SfxType) {
        sfx.play(type)
    }

    fun clearBanner() {
        _uiState.update { it.copy(statusBanner = null) }
    }

    fun selectTab(tab: VortexTab) {
        if (_uiState.value.selectedTab != tab) {
            sfx.play(SfxType.TAB_SWITCH)
            _uiState.update { it.copy(selectedTab = tab) }
        }
    }

    fun selectWorkspaceGroup(group: WorkspaceGroup) {
        sfx.play(SfxType.BUTTON_TAP)
        val defaultMode = BuildMode.entries.firstOrNull { it.workspaceGroup == group } ?: BuildMode.ANDROID_APP
        _uiState.update { it.copy(selectedMode = defaultMode) }
    }

    fun selectMode(mode: BuildMode) {
        sfx.play(SfxType.BUTTON_TAP)
        _uiState.update { it.copy(selectedMode = mode) }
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
        val mappedVersions = MinecraftJavaMapper.versionsForJava(runtime)
        updateWorkspaceConfig {
            it.copy(
                selectedJavaRuntime = runtime,
                minecraftVersion = mappedVersions.firstOrNull() ?: it.minecraftVersion
            )
        }
    }

    fun selectMinecraftVersion(version: String) {
        sfx.play(SfxType.BUTTON_TAP)
        val mappedRuntime = MinecraftJavaMapper.javaForMinecraftVersion(version)
        updateWorkspaceConfig {
            it.copy(
                minecraftVersion = version,
                selectedJavaRuntime = mappedRuntime
            )
        }
    }

    fun toggleUniversalMode() {
        sfx.play(SfxType.BUTTON_TAP)
        updateWorkspaceConfig { it.copy(universalMode = !it.universalMode) }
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

    private fun updateWorkspaceConfig(transform: (WorkspaceBuildConfig) -> WorkspaceBuildConfig) {
        _uiState.update { state ->
            val updated = transform(state.workspaceConfig)
            prefs.saveWorkspaceConfig(updated)
            state.copy(workspaceConfig = updated)
        }
    }

    fun applyStarterPrompt() {
        sfx.play(SfxType.BUTTON_TAP)
        val state = _uiState.value
        val starter = VortexDefaults.starterPromptFor(state.selectedMode, state.workspaceConfig)
        _uiState.update { it.copy(promptInput = starter) }
    }

    fun updateRepoName(name: String) {
        _uiState.update { it.copy(repoNameInput = name) }
    }

    fun updatePrompt(prompt: String) {
        _uiState.update { it.copy(promptInput = prompt) }
    }

    fun cancelEditingProject() {
        sfx.play(SfxType.BUTTON_TAP)
        _uiState.update { it.copy(editingProjectId = null, repoNameInput = "", promptInput = "") }
    }

    fun selectActiveModel(model: String) {
        val sanitized = VortexDefaults.sanitizeModel(model)
        prefs.setActiveModel(sanitized)
        sfx.play(SfxType.BUTTON_TAP)
        _uiState.update { it.copy(activeModel = sanitized) }
        appendLog(LogLevel.API, "Active AI model switched to $sanitized", model = sanitized)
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
        prefs.setActiveModel(VortexDefaults.DEFAULT_MODEL)
        sfx.play(SfxType.BUTTON_TAP)
        _uiState.update {
            it.copy(
                modelPriorityOrder = defaults,
                activeModel = VortexDefaults.DEFAULT_MODEL
            )
        }
    }

    fun toggleFallback() {
        val next = !_uiState.value.fallbackEnabled
        prefs.setFallbackEnabled(next)
        sfx.play(SfxType.BUTTON_TAP)
        _uiState.update { it.copy(fallbackEnabled = next) }
        appendLog(
            LogLevel.INFO,
            "Auto-Fallback (429 / 503 Skip) ${if (next) "enabled" else "disabled"}"
        )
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
        _uiState.update { it.copy(sfxEnabled = next) }
        if (next) {
            sfx.play(SfxType.BUTTON_TAP, force = true)
        }
    }

    fun selectTimeoutMode(mode: TimeoutMode) {
        prefs.setTimeoutMode(mode)
        sfx.play(SfxType.BUTTON_TAP)
        _uiState.update { it.copy(timeoutMode = mode) }
    }

    fun applyGradientTheme(leftHex: String, rightHex: String) {
        val applied = prefs.setGradientTheme(leftHex, rightHex)
        sfx.play(SfxType.BUILD_SUCCESS)
        _uiState.update {
            it.copy(
                gradientTheme = applied,
                statusBanner = "Gradient theme applied (${applied.primaryHex} → ${applied.secondaryHex})"
            )
        }
    }

    fun saveCredentials(geminiKey: String, githubToken: String, githubOwner: String) {
        val saved = prefs.saveCredentials(geminiKey, githubToken, githubOwner)
        sfx.play(if (saved) SfxType.BUILD_SUCCESS else SfxType.WARNING_ERROR)
        _uiState.update {
            it.copy(
                geminiApiKey = geminiKey.trim(),
                githubToken = githubToken.trim(),
                githubOwner = githubOwner.trim().removePrefix("@"),
                statusBanner = if (saved) "Credentials saved securely." else "Failed to persist credentials."
            )
        }
    }

    fun testGeminiConnection(candidateKey: String) {
        val state = _uiState.value
        sfx.play(SfxType.BUTTON_TAP)
        _uiState.update { it.copy(isTestingGemini = true, geminiTestResult = null) }
        viewModelScope.launch {
            val res = networkClient.testGeminiConnection(candidateKey, state.activeModel)
            sfx.play(if (res.ok) SfxType.BUILD_SUCCESS else SfxType.WARNING_ERROR)
            _uiState.update {
                it.copy(
                    isTestingGemini = false,
                    geminiTestResult = CredentialTestResult(
                        ok = res.ok,
                        statusCode = res.statusCode,
                        message = res.message,
                        latencyMs = res.latencyMs
                    )
                )
            }
            appendLog(
                level = if (res.ok) LogLevel.OK else LogLevel.ERR,
                message = "Gemini test (${res.statusCode}): ${res.message} (${res.latencyMs}ms)",
                model = state.activeModel
            )
        }
    }

    fun testGitHubConnection(candidateToken: String, candidateOwner: String) {
        val token = candidateToken.trim()
        val owner = candidateOwner.trim().removePrefix("@")
        if (token.isBlank()) {
            sfx.play(SfxType.WARNING_ERROR)
            _uiState.update {
                it.copy(
                    githubTestResult = CredentialTestResult(
                        ok = false,
                        statusCode = 400,
                        message = "GitHub token is blank.",
                        latencyMs = 0L
                    )
                )
            }
            return
        }
        sfx.play(SfxType.BUTTON_TAP)
        _uiState.update { it.copy(isTestingGitHub = true, githubTestResult = null) }
        viewModelScope.launch {
            val start = System.currentTimeMillis()
            val result = withContext(Dispatchers.IO) {
                try {
                    val req = Request.Builder()
                        .url("https://api.github.com/user")
                        .header("Authorization", "Bearer $token")
                        .header("Accept", "application/vnd.github+json")
                        .get()
                        .build()
                    ghClient.newCall(req).execute().use { resp ->
                        val latency = System.currentTimeMillis() - start
                        val body = resp.body?.string().orEmpty()
                        if (resp.isSuccessful) {
                            val login = JSONObject(body).optString("login").ifBlank { owner }
                            CredentialTestResult(true, resp.code, "GitHub authenticated as @$login", latency)
                        } else {
                            val msg = try {
                                JSONObject(body).optString("message").ifBlank { resp.message }
                            } catch (_: Exception) {
                                resp.message.ifBlank { "HTTP ${resp.code}" }
                            }
                            CredentialTestResult(false, resp.code, "GitHub error: $msg", latency)
                        }
                    }
                } catch (e: Exception) {
                    CredentialTestResult(false, -1, e.message ?: "Network failure", System.currentTimeMillis() - start)
                }
            }
            sfx.play(if (result.ok) SfxType.BUILD_SUCCESS else SfxType.WARNING_ERROR)
            _uiState.update { it.copy(isTestingGitHub = false, githubTestResult = result) }
            appendLog(
                level = if (result.ok) LogLevel.OK else LogLevel.ERR,
                message = "GitHub test (${result.statusCode}): ${result.message} (${result.latencyMs}ms)"
            )
        }
    }

    fun selectLogFilter(filter: LogFilter) {
        sfx.play(SfxType.BUTTON_TAP)
        _uiState.update { it.copy(activeLogFilter = filter) }
    }

    fun clearLogs() {
        sfx.play(SfxType.BUTTON_TAP)
        _uiState.update { it.copy(logs = emptyList(), activeProjectLogFilterId = null) }
    }

    fun setProjectLogFilter(projectId: String?) {
        sfx.play(SfxType.BUTTON_TAP)
        _uiState.update {
            it.copy(
                activeProjectLogFilterId = projectId,
                selectedTab = if (projectId != null) VortexTab.LIVE else it.selectedTab
            )
        }
    }

    fun editProject(project: VortexProject) {
        sfx.play(SfxType.BUTTON_TAP)
        _uiState.update {
            it.copy(
                editingProjectId = project.id,
                selectedMode = project.mode,
                repoNameInput = project.name,
                promptInput = project.prompt,
                workspaceConfig = project.workspaceConfig,
                selectedTab = VortexTab.BUILD
            )
        }
    }

    fun deleteProject(projectId: String) {
        sfx.play(SfxType.BUTTON_TAP)
        _uiState.update { state ->
            val remaining = state.projects.filterNot { it.id == projectId }
            prefs.saveProjects(remaining)
            state.copy(projects = remaining)
        }
    }

    fun startBuild() {
        val state = _uiState.value
        if (state.isBuilding) return

        val repoName = state.repoNameInput.trim().ifBlank { "VortexProject-${System.currentTimeMillis() % 10000}" }
        val prompt = state.promptInput.trim()
        if (prompt.isBlank()) {
            sfx.play(SfxType.WARNING_ERROR)
            _uiState.update { it.copy(statusBanner = "Enter a build prompt first.") }
            return
        }
        if (state.geminiApiKey.isBlank()) {
            sfx.play(SfxType.WARNING_ERROR)
            _uiState.update {
                it.copy(
                    statusBanner = "Add your Gemini API key in Settings before building.",
                    selectedTab = VortexTab.SETTINGS
                )
            }
            return
        }

        val projectId = state.editingProjectId ?: UUID.randomUUID().toString()
        val existing = state.projects.firstOrNull { it.id == projectId }
        val project = (existing ?: VortexProject(
            id = projectId,
            name = repoName,
            mode = state.selectedMode,
            prompt = prompt
        )).copy(
            name = repoName,
            mode = state.selectedMode,
            prompt = prompt,
            repoOwner = state.githubOwner,
            status = BuildStatus.GENERATING,
            lastModelUsed = state.activeModel,
            workspaceConfig = state.workspaceConfig,
            updatedAtMs = System.currentTimeMillis()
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

        appendLog(LogLevel.BUILD, "Starting build for $repoName (${state.selectedMode.label})", projectId, state.activeModel)

        viewModelScope.launch {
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
                onAttemptStart = { model, timeoutSec, idx, total ->
                    appendLog(
                        LogLevel.API,
                        "[$idx/$total] Calling $model (timeout ${timeoutSec}s)...",
                        projectId,
                        model
                    )
                },
                onModelFailed = { model, code, reason ->
                    appendLog(LogLevel.WARN, "$model failed ($code): $reason", projectId, model)
                },
                onModelSwitch = { fromModel, toModel, reason ->
                    appendLog(LogLevel.WARN, "Fallback: $fromModel → $toModel ($reason)", projectId, toModel)
                    _uiState.update { it.copy(activeModel = toModel) }
                    prefs.setActiveModel(toModel)
                }
            )

            when (apiResult) {
                is ApiResult.Success -> {
                    val parsed = parseGeneratedFiles(apiResult.content)
                    val files = parsed.first
                    val summary = parsed.second
                    appendLog(
                        LogLevel.OK,
                        "Generated ${files.size} file(s) via ${apiResult.modelUsed} in ${apiResult.latencyMs}ms",
                        projectId,
                        apiResult.modelUsed
                    )

                    val updated = project.copy(
                        status = BuildStatus.SUCCESS,
                        lastModelUsed = apiResult.modelUsed,
                        filesCount = files.size,
                        generatedSummary = summary,
                        lastError = "",
                        updatedAtMs = System.currentTimeMillis()
                    )
                    upsertProject(updated)
                    sfx.play(SfxType.BUILD_SUCCESS)
                    _uiState.update {
                        it.copy(
                            isBuilding = false,
                            activeModel = apiResult.modelUsed,
                            editingProjectId = null,
                            buildSuccessBadge = "Built ${files.size} files via ${apiResult.modelUsed}",
                            statusBanner = "Build complete! ${files.size} files generated."
                        )
                    }
                }
                is ApiResult.Failure -> {
                    appendLog(
                        LogLevel.ERR,
                        "Build failed (${apiResult.code}): ${apiResult.message}",
                        projectId,
                        apiResult.modelAttempted
                    )
                    val failed = project.copy(
                        status = BuildStatus.FAILED,
                        lastModelUsed = apiResult.modelAttempted,
                        lastError = apiResult.message,
                        updatedAtMs = System.currentTimeMillis()
                    )
                    upsertProject(failed)
                    sfx.play(SfxType.WARNING_ERROR)
                    _uiState.update {
                        it.copy(
                            isBuilding = false,
                            statusBanner = "Build failed: ${apiResult.message}"
                        )
                    }
                }
            }
        }
    }

    fun diagnoseAndFix() {
        val state = _uiState.value
        val lastErrorLog = state.logs.lastOrNull { it.level == LogLevel.ERR }?.message ?: return
        val targetProject = state.projects.firstOrNull { it.id == state.activeProjectLogFilterId }
            ?: state.projects.firstOrNull()
            ?: return

        sfx.play(SfxType.BUILD_START)
        _uiState.update { it.copy(isDiagnosing = true) }
        appendLog(LogLevel.API, "Running AI Auto-Fix diagnostics via ${state.activeModel}...", targetProject.id, state.activeModel)

        viewModelScope.launch {
            val res = networkClient.geminiClient.generateWithFallback(
                apiKey = state.geminiApiKey,
                startingModel = state.activeModel,
                autoFallbackEnabled = state.fallbackEnabled,
                mode = targetProject.mode,
                repoName = targetProject.name,
                prompt = targetProject.prompt,
                workspaceConfig = targetProject.workspaceConfig,
                isAutoFix = true,
                errorContext = lastErrorLog,
                modelPriorityOrder = state.modelPriorityOrder,
                timeoutOverrideSeconds = state.timeoutMode.seconds
            )
            when (res) {
                is ApiResult.Success -> {
                    sfx.play(SfxType.BUILD_SUCCESS)
                    appendLog(LogLevel.OK, "Diagnostics completed via ${res.modelUsed}", targetProject.id, res.modelUsed)
                }
                is ApiResult.Failure -> {
                    sfx.play(SfxType.WARNING_ERROR)
                    appendLog(LogLevel.ERR, "Diagnostics failed: ${res.message}", targetProject.id, res.modelAttempted)
                }
            }
            _uiState.update { it.copy(isDiagnosing = false) }
        }
    }

    fun downloadApk(owner: String, repo: String, resetPartial: Boolean = false) {
        val state = _uiState.value
        downloadJob?.cancel()
        sfx.play(SfxType.BUILD_START)
        downloadJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    apkDownloadState = ApkDownloadState(
                        isDownloading = true,
                        repoName = repo,
                        statusMessage = "Preparing download..."
                    )
                )
            }
            when (
                val result = apkDownloader.downloadLatestReleaseApk(
                    owner = owner,
                    repo = repo,
                    githubToken = state.githubToken,
                    resetPartial = resetPartial
                ) { progress ->
                    _uiState.update {
                        it.copy(
                            apkDownloadState = ApkDownloadState(
                                isDownloading = true,
                                repoName = repo,
                                fileName = progress.fileName,
                                bytesDownloaded = progress.bytesDownloaded,
                                totalBytes = progress.totalBytes,
                                statusMessage = progress.statusMessage
                            )
                        )
                    }
                }
            ) {
                is ApkDownloadResult.Success -> {
                    sfx.play(SfxType.BUILD_SUCCESS)
                    _uiState.update {
                        it.copy(
                            apkDownloadState = ApkDownloadState(
                                isDownloading = false,
                                repoName = repo,
                                fileName = result.file.name,
                                downloadedFilePath = result.file.absolutePath,
                                releaseTag = result.releaseTag,
                                statusMessage = "Downloaded ${result.file.name}"
                            ),
                            statusBanner = "APK downloaded (${result.releaseTag})"
                        )
                    }
                }
                is ApkDownloadResult.Failure -> {
                    sfx.play(SfxType.WARNING_ERROR)
                    _uiState.update {
                        it.copy(
                            apkDownloadState = ApkDownloadState(
                                isDownloading = false,
                                repoName = repo,
                                statusMessage = result.message,
                                error = result.message
                            )
                        )
                    }
                }
            }
        }
    }

    fun cancelApkDownload() {
        apkDownloader.cancel()
        downloadJob?.cancel()
        sfx.play(SfxType.BUTTON_TAP)
        _uiState.update {
            it.copy(apkDownloadState = it.apkDownloadState.copy(isDownloading = false, statusMessage = "Download cancelled"))
        }
    }

    fun installApk(filePath: String) {
        val file = File(filePath)
        if (!file.exists()) return
        try {
            val uri: Uri = FileProvider.getUriForFile(
                appContext,
                "${appContext.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            appContext.startActivity(intent)
        } catch (e: Exception) {
            sfx.play(SfxType.WARNING_ERROR)
            _uiState.update { it.copy(statusBanner = "Install failed: ${e.message}") }
        }
    }

    private fun upsertProject(project: VortexProject) {
        _uiState.update { state ->
            val next = listOf(project) + state.projects.filterNot { it.id == project.id }
            prefs.saveProjects(next)
            state.copy(projects = next)
        }
    }

    private fun appendLog(
        level: LogLevel,
        message: String,
        projectId: String? = null,
        model: String? = null
    ) {
        val entry = LogEntry(
            id = logIdSeq.getAndIncrement(),
            timestamp = timeFormat.format(Date()),
            level = level,
            message = message,
            projectId = projectId,
            model = model
        )
        _uiState.update { state ->
            val updated = (state.logs + entry).takeLast(500)
            state.copy(logs = updated)
        }
    }

    private fun parseGeneratedFiles(rawContent: String): Pair<List<Pair<String, String>>, String> {
        val cleaned = rawContent
            .trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        return try {
            val startIdx = cleaned.indexOf('{')
            val endIdx = cleaned.lastIndexOf('}')
            val jsonStr = if (startIdx >= 0 && endIdx > startIdx) {
                cleaned.substring(startIdx, endIdx + 1)
            } else {
                cleaned
            }
            val root = JSONObject(jsonStr)
            val summary = root.optString("summary", "Generated project files")
            val arr = root.optJSONArray("files") ?: JSONArray()
            val files = buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    val path = item.optString("path").trim()
                    val content = item.optString("content")
                    if (path.isNotBlank()) add(path to content)
                }
            }
            files to summary
        } catch (_: Exception) {
            emptyList<Pair<String, String>>() to "Raw response received"
        }
    }

    override fun onCleared() {
        apkDownloader.cancel()
        downloadJob?.cancel()
        super.onCleared()
    }
}
