package com.vortexstudio.ai.state

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vortexstudio.ai.data.ApiResult
import com.vortexstudio.ai.data.NetworkClient
import com.vortexstudio.ai.data.VortexPreferences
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong

data class VortexUiState(
    val selectedTab: VortexTab = VortexTab.BUILD,
    val selectedMode: BuildMode = BuildMode.APP_GAME,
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
    val activeModel: String = "gemini-2.5-flash",
    val fallbackModel: String = "gemini-2.0-flash",
    val fallbackEnabled: Boolean = true,
    val timeoutMode: TimeoutMode = TimeoutMode.BALANCED,
    val geminiApiKey: String = "",
    val githubToken: String = "",
    val gradientTheme: GradientThemeConfig = GradientThemeConfig(),
    val statusBanner: String? = null
)

class VortexViewModel(
    private val appContext: Context,
    private val prefs: VortexPreferences
) : ViewModel() {

    private val networkClient = NetworkClient()
    private val logIdSeq = AtomicLong(1L)
    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.US)

    private val _uiState = MutableStateFlow(
        VortexUiState(
            projects = prefs.loadProjects(),
            activeModel = prefs.getActiveModel(),
            fallbackModel = prefs.getFallbackModel(),
            fallbackEnabled = prefs.isFallbackEnabled(),
            timeoutMode = prefs.getTimeoutMode(),
            geminiApiKey = prefs.getGeminiApiKey(),
            githubToken = prefs.getGitHubToken(),
            gradientTheme = prefs.getGradientTheme()
        )
    )
    val uiState: StateFlow<VortexUiState> = _uiState.asStateFlow()

    init {
        appendLog(LogLevel.INFO, "Vortex Studio initialized (com.vortexstudio.ai)")
        appendLog(
            LogLevel.INFO,
            "Active model: ${_uiState.value.activeModel} | Fallback: ${if (_uiState.value.fallbackEnabled) _uiState.value.fallbackModel else "OFF"} | Timeout: ${_uiState.value.timeoutMode.label}"
        )
        if (_uiState.value.geminiApiKey.isBlank()) {
            appendLog(LogLevel.WARN, "Gemini API key missing — add it in Settings to enable live AI builds.")
        } else {
            appendLog(LogLevel.OK, "Gemini API key loaded (${maskSecret(_uiState.value.geminiApiKey)})")
        }
        if (_uiState.value.githubToken.isNotBlank()) {
            appendLog(LogLevel.OK, "GitHub token loaded (${maskSecret(_uiState.value.githubToken)})")
        }
    }

    fun selectTab(tab: VortexTab) {
        _uiState.update {
            it.copy(
                selectedTab = tab,
                activeProjectLogFilterId = if (tab != VortexTab.LIVE) null else it.activeProjectLogFilterId
            )
        }
    }

    fun selectMode(mode: BuildMode) {
        _uiState.update { it.copy(selectedMode = mode) }
    }

    fun updateRepoName(value: String) {
        _uiState.update { it.copy(repoNameInput = value) }
    }

    fun updatePrompt(value: String) {
        _uiState.update { it.copy(promptInput = value) }
    }

    fun clearBuildForm() {
        _uiState.update {
            it.copy(
                repoNameInput = "",
                promptInput = "",
                editingProjectId = null
            )
        }
        showBanner("Build form cleared")
    }

    fun showBanner(message: String) {
        _uiState.update { it.copy(statusBanner = message) }
    }

    fun clearBanner() {
        _uiState.update { it.copy(statusBanner = null) }
    }

    fun startBuild() {
        val current = _uiState.value
        if (current.isBuilding) return

        val repoName = current.repoNameInput.trim().ifBlank {
            "vortex-${current.selectedMode.name.lowercase(Locale.US).replace("_", "-")}"
        }
        val prompt = current.promptInput.trim()
        if (prompt.isBlank()) {
            showBanner("Describe what you want to build first.")
            appendLog(LogLevel.WARN, "Build aborted: empty prompt.")
            return
        }

        val projectId = current.editingProjectId ?: UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        val initialStatus = if (current.geminiApiKey.isBlank()) BuildStatus.NEEDS_KEY else BuildStatus.BUILDING

        val buildingProject = VortexProject(
            id = projectId,
            repoName = repoName,
            mode = current.selectedMode,
            prompt = prompt,
            status = initialStatus,
            updatedAt = now,
            lastSummary = if (initialStatus == BuildStatus.NEEDS_KEY) "Waiting for Gemini API key in Settings." else "Generating build architecture...",
            lastError = "",
            lastModel = current.activeModel
        )

        upsertProject(buildingProject)

        if (current.geminiApiKey.isBlank()) {
            appendLog(LogLevel.ERR, "[$repoName] Missing Gemini API key. Add key in Settings.", projectId)
            showBanner("Gemini API key required in Settings")
            return
        }

        _uiState.update { it.copy(isBuilding = true, editingProjectId = projectId) }
        appendLog(LogLevel.BUILD, "[$repoName] Starting ${current.selectedMode.label} build (${current.selectedMode.targetTag})", projectId)

        viewModelScope.launch {
            val primaryModel = _uiState.value.activeModel
            val timeoutSec = _uiState.value.timeoutMode.seconds
            appendLog(LogLevel.API, "[$repoName] Requesting $primaryModel (timeout ${timeoutSec}s)...", projectId)

            var result = networkClient.generateBuildPlan(
                apiKey = _uiState.value.geminiApiKey,
                model = primaryModel,
                repoName = repoName,
                modeLabel = current.selectedMode.label,
                targetTag = current.selectedMode.targetTag,
                prompt = prompt,
                timeoutSeconds = timeoutSec
            )

            if (result is ApiResult.Failure && _uiState.value.fallbackEnabled) {
                val fbModel = _uiState.value.fallbackModel
                if (fbModel != primaryModel) {
                    appendLog(
                        LogLevel.WARN,
                        "[$repoName] Primary $primaryModel failed (${result.message}); falling back to $fbModel...",
                        projectId
                    )
                    result = networkClient.generateBuildPlan(
                        apiKey = _uiState.value.geminiApiKey,
                        model = fbModel,
                        repoName = repoName,
                        modeLabel = current.selectedMode.label,
                        targetTag = current.selectedMode.targetTag,
                        prompt = prompt,
                        timeoutSeconds = timeoutSec
                    )
                }
            }

            when (result) {
                is ApiResult.Success -> {
                    val summary = result.content.lineSequence().firstOrNull { it.isNotBlank() }?.take(180)
                        ?: "Build plan generated successfully."
                    upsertProject(
                        buildingProject.copy(
                            status = BuildStatus.READY,
                            updatedAt = System.currentTimeMillis(),
                            lastSummary = summary,
                            lastError = "",
                            lastModel = result.modelUsed
                        )
                    )
                    appendLog(
                        LogLevel.OK,
                        "[$repoName] Plan ready via ${result.modelUsed} in ${result.latencyMs}ms",
                        projectId
                    )
                    result.content.lineSequence().filter { it.isNotBlank() }.take(8).forEach { line ->
                        appendLog(LogLevel.BUILD, "[$repoName] $line", projectId)
                    }
                    _uiState.update { it.copy(isBuilding = false, statusBanner = "$repoName ready (${result.modelUsed})") }
                }
                is ApiResult.Failure -> {
                    upsertProject(
                        buildingProject.copy(
                            status = BuildStatus.FAILED,
                            updatedAt = System.currentTimeMillis(),
                            lastSummary = "",
                            lastError = "${result.modelAttempted}: ${result.message}",
                            lastModel = result.modelAttempted
                        )
                    )
                    appendLog(
                        LogLevel.ERR,
                        "[$repoName] Build failed (${result.code}): ${result.message}",
                        projectId
                    )
                    _uiState.update { it.copy(isBuilding = false, statusBanner = "Build failed: ${result.message}") }
                }
            }
        }
    }

    fun viewProjectLogs(project: VortexProject) {
        _uiState.update {
            it.copy(
                activeProjectLogFilterId = project.id,
                selectedTab = VortexTab.LIVE
            )
        }
    }

    fun openProjectInBuild(project: VortexProject) {
        _uiState.update {
            it.copy(
                selectedMode = project.mode,
                repoNameInput = project.repoName,
                promptInput = project.prompt,
                editingProjectId = project.id,
                selectedTab = VortexTab.BUILD
            )
        }
    }

    fun rebuildProject(project: VortexProject) {
        _uiState.update {
            it.copy(
                selectedMode = project.mode,
                repoNameInput = project.repoName,
                promptInput = project.prompt,
                editingProjectId = project.id
            )
        }
        startBuild()
    }

    fun deleteProject(projectId: String) {
        val updated = _uiState.value.projects.filterNot { it.id == projectId }
        prefs.saveProjects(updated)
        _uiState.update { it.copy(projects = updated, statusBanner = "Project deleted") }
        appendLog(LogLevel.INFO, "Deleted project $projectId")
    }

    fun setLogFilter(filter: LogFilter) {
        _uiState.update { it.copy(activeLogFilter = filter) }
    }

    fun clearProjectLogFilter() {
        _uiState.update { it.copy(activeProjectLogFilterId = null) }
    }

    fun clearLogs() {
        _uiState.update { it.copy(logs = emptyList(), statusBanner = "Logs cleared") }
    }

    fun saveCredentials(geminiKey: String, githubToken: String) {
        val cleanGemini = geminiKey.trim()
        val cleanGithub = githubToken.trim()
        prefs.setGeminiApiKey(cleanGemini)
        prefs.setGitHubToken(cleanGithub)
        _uiState.update {
            it.copy(
                geminiApiKey = cleanGemini,
                githubToken = cleanGithub,
                statusBanner = "Credentials saved locally"
            )
        }
        appendLog(LogLevel.OK, "Credentials saved (Gemini: ${if (cleanGemini.isBlank()) "empty" else maskSecret(cleanGemini)}, GitHub: ${if (cleanGithub.isBlank()) "empty" else maskSecret(cleanGithub)})")
    }

    fun testGeminiConnection(apiKey: String) {
        val clean = apiKey.trim()
        if (clean.isBlank()) {
            showBanner("Enter a Gemini API key to test")
            return
        }
        _uiState.update { it.copy(isTestingGemini = true) }
        appendLog(LogLevel.API, "Testing Gemini API connectivity...")
        viewModelScope.launch {
            val res = networkClient.verifyGeminiKey(clean, _uiState.value.timeoutMode.seconds)
            if (res.ok) {
                appendLog(LogLevel.OK, "Gemini check passed (${res.latencyMs}ms): ${res.message}")
            } else {
                appendLog(LogLevel.ERR, "Gemini check failed (${res.statusCode}): ${res.message}")
            }
            _uiState.update {
                it.copy(
                    isTestingGemini = false,
                    statusBanner = if (res.ok) "Gemini OK (${res.latencyMs}ms)" else "Gemini error: ${res.message}"
                )
            }
        }
    }

    fun testGitHubConnection(token: String) {
        val clean = token.trim()
        if (clean.isBlank()) {
            showBanner("Enter a GitHub token to test")
            return
        }
        _uiState.update { it.copy(isTestingGitHub = true) }
        appendLog(LogLevel.API, "Testing GitHub API connectivity...")
        viewModelScope.launch {
            val res = networkClient.verifyGitHubToken(clean, _uiState.value.timeoutMode.seconds)
            if (res.ok) {
                appendLog(LogLevel.OK, "GitHub check passed (${res.latencyMs}ms): ${res.message}")
            } else {
                appendLog(LogLevel.ERR, "GitHub check failed (${res.statusCode}): ${res.message}")
            }
            _uiState.update {
                it.copy(
                    isTestingGitHub = false,
                    statusBanner = if (res.ok) res.message else "GitHub error: ${res.message}"
                )
            }
        }
    }

    fun selectActiveModel(model: String) {
        prefs.setActiveModel(model)
        _uiState.update { it.copy(activeModel = model, statusBanner = "Active model: $model") }
        appendLog(LogLevel.INFO, "Primary model switched to $model")
    }

    fun selectFallbackModel(model: String) {
        prefs.setFallbackModel(model)
        _uiState.update { it.copy(fallbackModel = model, statusBanner = "Fallback model: $model") }
        appendLog(LogLevel.INFO, "Fallback model switched to $model")
    }

    fun toggleFallback() {
        val next = !_uiState.value.fallbackEnabled
        prefs.setFallbackEnabled(next)
        _uiState.update { it.copy(fallbackEnabled = next) }
        appendLog(LogLevel.INFO, "Model fallback ${if (next) "enabled" else "disabled"}")
    }

    fun selectTimeoutMode(mode: TimeoutMode) {
        prefs.setTimeoutMode(mode)
        _uiState.update { it.copy(timeoutMode = mode, statusBanner = "Timeout: ${mode.label}") }
        appendLog(LogLevel.INFO, "Request timeout set to ${mode.label}")
    }

    fun cycleTimeoutMode() {
        val entries = TimeoutMode.entries
        val next = entries[(entries.indexOf(_uiState.value.timeoutMode) + 1) % entries.size]
        selectTimeoutMode(next)
    }

    fun updateGradientTheme(primaryHex: String, secondaryHex: String) {
        val config = GradientThemeConfig(
            primaryHex = if (VortexDefaults.isValidHex(primaryHex)) VortexDefaults.normalizeHex(primaryHex) else _uiState.value.gradientTheme.primaryHex,
            secondaryHex = if (VortexDefaults.isValidHex(secondaryHex)) VortexDefaults.normalizeHex(secondaryHex) else _uiState.value.gradientTheme.secondaryHex
        )
        prefs.setGradientTheme(config)
        _uiState.update { it.copy(gradientTheme = config) }
    }

    fun runDiagnostics() {
        if (_uiState.value.isDiagnosing) return
        _uiState.update { it.copy(isDiagnosing = true) }
        appendLog(LogLevel.INFO, "Running environment diagnostics...")
        viewModelScope.launch {
            val online = isNetworkOnline()
            appendLog(
                if (online) LogLevel.OK else LogLevel.ERR,
                "Network transport: ${if (online) "CONNECTED" else "OFFLINE"}"
            )
            val geminiKey = _uiState.value.geminiApiKey
            if (geminiKey.isBlank()) {
                appendLog(LogLevel.WARN, "Gemini diagnostics skipped: no API key configured.")
            } else {
                val ping = networkClient.verifyGeminiKey(geminiKey, _uiState.value.timeoutMode.seconds)
                appendLog(
                    if (ping.ok) LogLevel.OK else LogLevel.ERR,
                    "Gemini endpoint: ${ping.message} (${ping.latencyMs}ms)"
                )
            }
            val ghToken = _uiState.value.githubToken
            if (ghToken.isBlank()) {
                appendLog(LogLevel.INFO, "GitHub token not configured (optional).")
            } else {
                val ping = networkClient.verifyGitHubToken(ghToken, _uiState.value.timeoutMode.seconds)
                appendLog(
                    if (ping.ok) LogLevel.OK else LogLevel.ERR,
                    "GitHub endpoint: ${ping.message} (${ping.latencyMs}ms)"
                )
            }
            _uiState.update { it.copy(isDiagnosing = false, statusBanner = "Diagnostics complete") }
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
            val nextLogs = (state.logs + entry).takeLast(300)
            state.copy(logs = nextLogs)
        }
    }

    private fun isNetworkOnline(): Boolean {
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun maskSecret(secret: String): String {
        if (secret.length <= 8) return "****"
        return "${secret.take(4)}...${secret.takeLast(4)}"
    }
}
