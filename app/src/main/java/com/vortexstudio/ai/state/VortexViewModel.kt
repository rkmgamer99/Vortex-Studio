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

    fun setLogFilter(filter: LogFilter) {
        _uiState.update { it.copy(activeLogFilter = filter) }
    }

    fun clearProjectLogFilter() {
        _uiState.update { it.copy(activeProjectLogFilterId = null) }
    }

    fun clearBanner() {
        _uiState.update { it.copy(statusBanner = null) }
    }

    fun clearBuildForm() {
        _uiState.update {
            it.copy(
                repoNameInput = "",
                promptInput = "",
                editingProjectId = null
            )
        }
    }

    fun openProjectInBuild(project: VortexProject) {
        _uiState.update {
            it.copy(
                selectedTab = VortexTab.BUILD,
                selectedMode = project.mode,
                repoNameInput = project.repoName,
                promptInput = project.prompt,
                editingProjectId = project.id,
                statusBanner = "Loaded ${project.repoName} into Build"
            )
        }
        appendLog(LogLevel.INFO, "Opened '${project.repoName}' in Build tab for update", project.id)
    }

    fun viewProjectLogs(project: VortexProject) {
        _uiState.update {
            it.copy(
                selectedTab = VortexTab.LIVE,
                activeLogFilter = if (project.status == BuildStatus.FAILED) LogFilter.ERR else LogFilter.ALL,
                activeProjectLogFilterId = project.id
            )
        }
        val hasExisting = _uiState.value.logs.any { it.projectId == project.id }
        if (!hasExisting) {
            appendLog(LogLevel.INFO, "Project: ${project.repoName} [${project.mode.label}] — Status: ${project.status.label}", project.id)
            if (project.lastSummary.isNotBlank()) {
                appendLog(LogLevel.BUILD, project.lastSummary, project.id)
            }
            if (project.lastError.isNotBlank()) {
                appendLog(LogLevel.ERR, project.lastError, project.id)
            }
        }
    }

    fun deleteProject(projectId: String) {
        val target = _uiState.value.projects.firstOrNull { it.id == projectId }
        val updated = _uiState.value.projects.filterNot { it.id == projectId }
        prefs.saveProjects(updated)
        _uiState.update {
            it.copy(
                projects = updated,
                editingProjectId = if (it.editingProjectId == projectId) null else it.editingProjectId,
                statusBanner = target?.let { t -> "Removed ${t.repoName}" }
            )
        }
        if (target != null) {
            appendLog(LogLevel.WARN, "Deleted project '${target.repoName}'")
        }
    }

    fun startBuild(overrideProject: VortexProject? = null) {
        if (_uiState.value.isBuilding) {
            _uiState.update { it.copy(statusBanner = "A build task is already running") }
            return
        }

        val state = _uiState.value
        val repoRaw = (overrideProject?.repoName ?: state.repoNameInput).trim()
        val promptText = (overrideProject?.prompt ?: state.promptInput).trim()
        val mode = overrideProject?.mode ?: state.selectedMode

        if (repoRaw.isBlank()) {
            _uiState.update { it.copy(statusBanner = "Enter a Repository Name first") }
            appendLog(LogLevel.WARN, "Build blocked: Repository Name is empty")
            return
        }
        if (promptText.isBlank()) {
            _uiState.update { it.copy(statusBanner = "Enter an AI Build Prompt first") }
            appendLog(LogLevel.WARN, "Build blocked: AI Build Prompt is empty")
            return
        }

        val sanitizedRepo = sanitizeRepoName(repoRaw)
        val projectId = overrideProject?.id
            ?: state.editingProjectId
            ?: UUID.randomUUID().toString()
        val now = System.currentTimeMillis()

        val buildingProject = VortexProject(
            id = projectId,
            repoName = sanitizedRepo,
            mode = mode,
            prompt = promptText,
            status = BuildStatus.BUILDING,
            updatedAt = now,
            lastSummary = "Preparing ${mode.label} build pipeline...",
            lastError = "",
            lastModel = state.activeModel
        )

        upsertProject(buildingProject)
        _uiState.update {
            it.copy(
                isBuilding = true,
                editingProjectId = projectId,
                repoNameInput = sanitizedRepo,
                statusBanner = "Building $sanitizedRepo..."
            )
        }

        appendLog(LogLevel.BUILD, "Starting ${mode.label} build for '$sanitizedRepo' (${mode.targetTag})", projectId)

        val apiKey = state.geminiApiKey.trim()
        if (apiKey.isBlank()) {
            val needsKey = buildingProject.copy(
                status = BuildStatus.NEEDS_KEY,
                updatedAt = System.currentTimeMillis(),
                lastSummary = "Saved locally. Add Gemini API Key in Settings to run live AI generation.",
                lastError = "AUTH_MISSING: Gemini API Key is not configured."
            )
            upsertProject(needsKey)
            appendLog(LogLevel.WARN, "Gemini API key missing — saved '$sanitizedRepo' as KEY REQUIRED", projectId)
            _uiState.update {
                it.copy(
                    isBuilding = false,
                    statusBanner = "Saved! Add Gemini API Key in Settings to run AI build."
                )
            }
            return
        }

        viewModelScope.launch {
            val activeModel = _uiState.value.activeModel
            val fallbackModel = _uiState.value.fallbackModel
            val fallbackEnabled = _uiState.value.fallbackEnabled
            val timeoutSec = _uiState.value.timeoutMode.seconds

            appendLog(
                LogLevel.API,
                "Dispatching request -> $activeModel (timeout ${timeoutSec}s)",
                projectId
            )

            var result = networkClient.generateBuildPlan(
                apiKey = apiKey,
                model = activeModel,
                repoName = sanitizedRepo,
                modeLabel = mode.label,
                targetTag = mode.targetTag,
                prompt = promptText,
                timeoutSeconds = timeoutSec
            )

            if (result is ApiResult.Failure && fallbackEnabled && fallbackModel != activeModel) {
                appendLog(
                    LogLevel.WARN,
                    "Primary model $activeModel failed (${result.message}). Trying fallback -> $fallbackModel",
                    projectId
                )
                appendLog(LogLevel.API, "Fallback request -> $fallbackModel", projectId)
                result = networkClient.generateBuildPlan(
                    apiKey = apiKey,
                    model = fallbackModel,
                    repoName = sanitizedRepo,
                    modeLabel = mode.label,
                    targetTag = mode.targetTag,
                    prompt = promptText,
                    timeoutSeconds = timeoutSec
                )
            }

            when (result) {
                is ApiResult.Success -> {
                    val summarySnippet = result.content
                        .lineSequence()
                        .map { it.trim() }
                        .firstOrNull { it.isNotBlank() }
                        ?.take(140)
                        ?: "Build plan ready"
                    val done = buildingProject.copy(
                        status = BuildStatus.READY,
                        updatedAt = System.currentTimeMillis(),
                        lastSummary = summarySnippet,
                        lastError = "",
                        lastModel = result.modelUsed
                    )
                    upsertProject(done)
                    appendLog(
                        LogLevel.OK,
                        "Build plan generated via ${result.modelUsed} in ${result.latencyMs}ms",
                        projectId
                    )
                    result.content.lineSequence()
                        .map { it.trim() }
                        .filter { it.isNotBlank() }
                        .take(8)
                        .forEach { line -> appendLog(LogLevel.BUILD, line.take(180), projectId) }
                    _uiState.update {
                        it.copy(
                            isBuilding = false,
                            statusBanner = "Build plan ready for $sanitizedRepo"
                        )
                    }
                }
                is ApiResult.Failure -> {
                    val failed = buildingProject.copy(
                        status = BuildStatus.FAILED,
                        updatedAt = System.currentTimeMillis(),
                        lastSummary = "Build request failed on ${result.modelAttempted}",
                        lastError = "HTTP ${result.code}: ${result.message}",
                        lastModel = result.modelAttempted
                    )
                    upsertProject(failed)
                    appendLog(
                        LogLevel.ERR,
                        "Build failed (${result.modelAttempted}): ${result.message}",
                        projectId
                    )
                    _uiState.update {
                        it.copy(
                            isBuilding = false,
                            statusBanner = "Build failed — inspect Live terminal"
                        )
                    }
                }
            }
        }
    }

    fun saveCredentials(geminiKey: String, githubToken: String) {
        val trimmedGemini = geminiKey.trim()
        val trimmedGh = githubToken.trim()
        prefs.setGeminiApiKey(trimmedGemini)
        prefs.setGitHubToken(trimmedGh)
        _uiState.update {
            it.copy(
                geminiApiKey = trimmedGemini,
                githubToken = trimmedGh,
                statusBanner = "Credentials saved securely"
            )
        }
        appendLog(
            LogLevel.OK,
            "Saved credentials | Gemini: ${if (trimmedGemini.isBlank()) "cleared" else maskSecret(trimmedGemini)} | GitHub: ${if (trimmedGh.isBlank()) "cleared" else maskSecret(trimmedGh)}"
        )
    }

    fun testGeminiConnection(keyOverride: String? = null) {
        val key = (keyOverride ?: _uiState.value.geminiApiKey).trim()
        if (key.isBlank()) {
            appendLog(LogLevel.WARN, "Gemini test skipped: API key is empty")
            _uiState.update { it.copy(statusBanner = "Enter a Gemini API Key first") }
            return
        }
        if (_uiState.value.isTestingGemini) return
        _uiState.update { it.copy(isTestingGemini = true) }
        appendLog(LogLevel.API, "Testing Gemini API connectivity...")
        viewModelScope.launch {
            val res = networkClient.verifyGeminiKey(key, _uiState.value.timeoutMode.seconds)
            appendLog(
                if (res.ok) LogLevel.OK else LogLevel.ERR,
                "Gemini check (${res.latencyMs}ms): ${res.message}"
            )
            _uiState.update {
                it.copy(
                    isTestingGemini = false,
                    statusBanner = res.message
                )
            }
        }
    }

    fun testGitHubConnection(tokenOverride: String? = null) {
        val token = (tokenOverride ?: _uiState.value.githubToken).trim()
        if (token.isBlank()) {
            appendLog(LogLevel.WARN, "GitHub test skipped: Token is empty")
            _uiState.update { it.copy(statusBanner = "Enter a GitHub Token first") }
            return
        }
        if (_uiState.value.isTestingGitHub) return
        _uiState.update { it.copy(isTestingGitHub = true) }
        appendLog(LogLevel.API, "Testing GitHub token...")
        viewModelScope.launch {
            val res = networkClient.verifyGitHubToken(token, _uiState.value.timeoutMode.seconds)
            appendLog(
                if (res.ok) LogLevel.OK else LogLevel.ERR,
                "GitHub check (${res.latencyMs}ms): ${res.message}"
            )
            _uiState.update {
                it.copy(
                    isTestingGitHub = false,
                    statusBanner = res.message
                )
            }
        }
    }

    fun setActiveModel(model: String) {
        prefs.setActiveModel(model)
        _uiState.update { it.copy(activeModel = model) }
        appendLog(LogLevel.INFO, "Active model switched to $model")
    }

    fun setFallbackModel(model: String) {
        prefs.setFallbackModel(model)
        _uiState.update { it.copy(fallbackModel = model) }
        appendLog(LogLevel.INFO, "Fallback model set to $model")
    }

    fun toggleFallbackEnabled() {
        val next = !_uiState.value.fallbackEnabled
        prefs.setFallbackEnabled(next)
        _uiState.update { it.copy(fallbackEnabled = next) }
        appendLog(LogLevel.INFO, "Fallback mode: ${if (next) "ENABLED (${_uiState.value.fallbackModel})" else "DISABLED"}")
    }

    fun cycleTimeoutMode() {
        val values = TimeoutMode.entries
        val next = values[(values.indexOf(_uiState.value.timeoutMode) + 1) % values.size]
        setTimeoutMode(next)
    }

    fun setTimeoutMode(mode: TimeoutMode) {
        prefs.setTimeoutMode(mode)
        _uiState.update { it.copy(timeoutMode = mode) }
        appendLog(LogLevel.INFO, "Timeout mode set to ${mode.label}")
    }

    fun updateGradientTheme(primaryHex: String, secondaryHex: String) {
        if (!VortexDefaults.isValidHex(primaryHex) || !VortexDefaults.isValidHex(secondaryHex)) return
        val config = GradientThemeConfig(
            primaryHex = VortexDefaults.normalizeHex(primaryHex),
            secondaryHex = VortexDefaults.normalizeHex(secondaryHex)
        )
        prefs.setGradientTheme(config)
        _uiState.update { it.copy(gradientTheme = config) }
    }

    fun runDiagnostics() {
        if (_uiState.value.isDiagnosing) return
        _uiState.update { it.copy(isDiagnosing = true) }
        appendLog(LogLevel.BUILD, "--- Starting Vortex Diagnostics ---")

        viewModelScope.launch {
            val online = hasInternetConnection()
            appendLog(
                if (online) LogLevel.OK else LogLevel.ERR,
                "Network transport: ${if (online) "CONNECTED" else "OFFLINE"}"
            )

            val state = _uiState.value
            val hasGemini = state.geminiApiKey.isNotBlank()
            appendLog(
                if (hasGemini) LogLevel.OK else LogLevel.WARN,
                "Gemini API Key: ${if (hasGemini) "CONFIGURED (${maskSecret(state.geminiApiKey)})" else "MISSING"}"
            )

            val hasGh = state.githubToken.isNotBlank()
            appendLog(
                if (hasGh) LogLevel.OK else LogLevel.WARN,
                "GitHub Token: ${if (hasGh) "CONFIGURED (${maskSecret(state.githubToken)})" else "OPTIONAL / NOT SET"}"
            )

            appendLog(
                LogLevel.INFO,
                "Pipeline: model=${state.activeModel}, fallback=${if (state.fallbackEnabled) state.fallbackModel else "OFF"}, timeout=${state.timeoutMode.label}"
            )

            val errCount = state.logs.count { it.level == LogLevel.ERR }
            if (errCount > 0) {
                appendLog(LogLevel.WARN, "Detected $errCount error log(s) in current session.")
            } else {
                appendLog(LogLevel.OK, "Zero session error logs detected.")
            }

            if (online && hasGemini) {
                val ping = networkClient.verifyGeminiKey(state.geminiApiKey, state.timeoutMode.seconds)
                appendLog(
                    if (ping.ok) LogLevel.OK else LogLevel.ERR,
                    "Live Gemini probe (${ping.latencyMs}ms): ${ping.message}"
                )
            }

            appendLog(LogLevel.BUILD, "--- Diagnostics Complete ---")
            _uiState.update {
                it.copy(
                    isDiagnosing = false,
                    statusBanner = "Diagnostics complete"
                )
            }
        }
    }

    fun clearLogs() {
        _uiState.update { it.copy(logs = emptyList(), activeProjectLogFilterId = null) }
        appendLog(LogLevel.INFO, "Terminal cleared")
    }

    fun appendLog(level: LogLevel, message: String, projectId: String? = null) {
        val entry = LogEntry(
            id = logIdSeq.getAndIncrement(),
            timestamp = timeFormat.format(Date()),
            level = level,
            message = message,
            projectId = projectId
        )
        _uiState.update { current ->
            val next = (current.logs + entry).takeLast(MAX_LOG_ENTRIES)
            current.copy(logs = next)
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

    private fun hasInternetConnection(): Boolean {
        return try {
            val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } catch (_: Exception) {
            false
        }
    }

    private fun sanitizeRepoName(raw: String): String {
        val cleaned = raw.lowercase(Locale.US)
            .replace(Regex("[^a-z0-9._-]+"), "-")
            .trim('-', '.')
        return cleaned.ifBlank { "vortex-project" }
    }

    private fun maskSecret(secret: String): String {
        if (secret.length <= 8) return "****"
        return "${secret.take(4)}...${secret.takeLast(4)}"
    }

    companion object {
        private const val MAX_LOG_ENTRIES = 250
    }
}
