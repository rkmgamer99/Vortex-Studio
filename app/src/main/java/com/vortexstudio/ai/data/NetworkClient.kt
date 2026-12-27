package com.vortexstudio.ai.data

import android.util.Base64
import com.vortexstudio.ai.model.BuildMode
import com.vortexstudio.ai.model.VortexDefaults
import com.vortexstudio.ai.model.WorkspaceBuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.nio.charset.StandardCharsets
import java.util.concurrent.TimeUnit

data class PingResult(
    val ok: Boolean,
    val statusCode: Int,
    val message: String,
    val latencyMs: Long,
    val githubLogin: String? = null
)

data class GeneratedFileSpec(
    val path: String,
    val content: String
)

data class ParsedBuildPlan(
    val summary: String,
    val files: List<GeneratedFileSpec>
)

data class GitHubPushResult(
    val ok: Boolean,
    val message: String,
    val repoFullName: String,
    val filesCommitted: Int = 0
)

data class WorkflowRunStatus(
    val id: Long,
    val status: String,
    val conclusion: String?,
    val htmlUrl: String,
    val failureSummary: String = ""
)

class NetworkClient {

    private val baseClient: OkHttpClient = OkHttpClient.Builder()
        .retryOnConnectionFailure(true)
        .build()

    val geminiClient: GeminiClient = GeminiClient(baseClient)

    private fun clientForPing(timeoutSeconds: Long): OkHttpClient {
        return baseClient.newBuilder()
            .connectTimeout(timeoutSeconds, TimeUnit.SECONDS)
            .readTimeout(timeoutSeconds, TimeUnit.SECONDS)
            .writeTimeout(timeoutSeconds, TimeUnit.SECONDS)
            .callTimeout(timeoutSeconds + 10L, TimeUnit.SECONDS)
            .build()
    }

    suspend fun generateBuildPlan(
        apiKey: String,
        model: String,
        autoFallbackEnabled: Boolean,
        mode: BuildMode,
        repoName: String,
        prompt: String,
        workspaceConfig: WorkspaceBuildConfig = WorkspaceBuildConfig(),
        modelPriorityOrder: List<String> = VortexDefaults.availableModels,
        onAttemptStart: (model: String, timeoutSeconds: Long, attemptIndex: Int, total: Int) -> Unit = { _, _, _, _ -> },
        onModelFailed: (model: String, code: Int, reason: String) -> Unit = { _, _, _ -> },
        onModelSwitch: (fromModel: String, toModel: String, reason: String) -> Unit = { _, _, _ -> }
    ): ApiResult {
        return geminiClient.generateWithFallback(
            apiKey = apiKey,
            startingModel = model,
            autoFallbackEnabled = autoFallbackEnabled,
            mode = mode,
            repoName = repoName,
            prompt = prompt,
            workspaceConfig = workspaceConfig,
            isAutoFix = false,
            modelPriorityOrder = modelPriorityOrder,
            onAttemptStart = onAttemptStart,
            onModelFailed = onModelFailed,
            onModelSwitch = onModelSwitch
        )
    }

    suspend fun generateAutoFix(
        apiKey: String,
        model: String,
        autoFallbackEnabled: Boolean,
        mode: BuildMode,
        repoName: String,
        prompt: String,
        errorContext: String,
        workspaceConfig: WorkspaceBuildConfig = WorkspaceBuildConfig(),
        modelPriorityOrder: List<String> = VortexDefaults.availableModels,
        onAttemptStart: (model: String, timeoutSeconds: Long, attemptIndex: Int, total: Int) -> Unit = { _, _, _, _ -> },
        onModelFailed: (model: String, code: Int, reason: String) -> Unit = { _, _, _ -> },
        onModelSwitch: (fromModel: String, toModel: String, reason: String) -> Unit = { _, _, _ -> }
    ): ApiResult {
        return geminiClient.generateWithFallback(
            apiKey = apiKey,
            startingModel = model,
            autoFallbackEnabled = autoFallbackEnabled,
            mode = mode,
            repoName = repoName,
            prompt = prompt,
            workspaceConfig = workspaceConfig,
            isAutoFix = true,
            errorContext = errorContext,
            modelPriorityOrder = modelPriorityOrder,
            onAttemptStart = onAttemptStart,
            onModelFailed = onModelFailed,
            onModelSwitch = onModelSwitch
        )
    }

    fun parseBuildPlanJson(rawContent: String): ParsedBuildPlan? {
        val cleaned = extractJsonObjectString(rawContent)
        if (cleaned.isBlank()) return null
        return try {
            val root = JSONObject(cleaned)
            val summary = root.optString("summary", "Generated project files").trim()
            val arr = root.optJSONArray("files") ?: return null
            val files = buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val path = obj.optString("path").trim().removePrefix("/")
                    val content = obj.optString("content")
                    if (path.isNotBlank()) {
                        add(GeneratedFileSpec(path = path, content = content))
                    }
                }
            }
            if (files.isEmpty()) null else ParsedBuildPlan(summary = summary, files = files)
        } catch (_: Exception) {
            null
        }
    }

    private fun extractJsonObjectString(raw: String): String {
        var text = raw.trim()
        if (text.startsWith("```")) {
            text = text.removePrefix("```json").removePrefix("```JSON").removePrefix("```")
            val endFence = text.lastIndexOf("```")
            if (endFence >= 0) {
                text = text.substring(0, endFence)
            }
            text = text.trim()
        }
        val firstBrace = text.indexOf('{')
        val lastBrace = text.lastIndexOf('}')
        return if (firstBrace in 0..lastBrace) {
            text.substring(firstBrace, lastBrace + 1)
        } else {
            ""
        }
    }

    suspend fun verifyGeminiKey(apiKey: String, timeoutSeconds: Long = 25L): PingResult = withContext(Dispatchers.IO) {
        val start = System.currentTimeMillis()
        val url = "https://generativelanguage.googleapis.com/v1beta/models?key=$apiKey"
        val request = Request.Builder().url(url).get().build()
        return@withContext try {
            clientForPing(timeoutSeconds).newCall(request).execute().use { response ->
                val latency = System.currentTimeMillis() - start
                if (response.isSuccessful) {
                    PingResult(true, response.code, "Gemini API key verified", latency)
                } else {
                    val raw = response.body?.string().orEmpty()
                    val msg = extractJsonMessage(raw).ifBlank { "HTTP ${response.code}" }
                    PingResult(false, response.code, msg, latency)
                }
            }
        } catch (e: IOException) {
            PingResult(false, -1, e.message ?: "Network error", System.currentTimeMillis() - start)
        }
    }

    suspend fun verifyGitHubToken(token: String, timeoutSeconds: Long = 25L): PingResult = withContext(Dispatchers.IO) {
        val start = System.currentTimeMillis()
        val request = Request.Builder()
            .url("https://api.github.com/user")
            .header("Accept", "application/vnd.github+json")
            .header("Authorization", "Bearer $token")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .get()
            .build()

        return@withContext try {
            clientForPing(timeoutSeconds).newCall(request).execute().use { response ->
                val latency = System.currentTimeMillis() - start
                val raw = response.body?.string().orEmpty()
                if (response.isSuccessful) {
                    val login = try {
                        JSONObject(raw).optString("login").takeIf { it.isNotBlank() }
                    } catch (_: Exception) {
                        null
                    }
                    PingResult(true, response.code, "Authenticated as @${login ?: "github-user"}", latency, login)
                } else {
                    val msg = extractJsonMessage(raw).ifBlank { "HTTP ${response.code}" }
                    PingResult(false, response.code, msg, latency)
                }
            }
        } catch (e: IOException) {
            PingResult(false, -1, e.message ?: "Network error", System.currentTimeMillis() - start)
        }
    }

    suspend fun pushFilesToGitHub(
        token: String,
        ownerHint: String,
        repoInput: String,
        files: List<GeneratedFileSpec>,
        commitMessage: String,
        description: String = "Generated by Vortex Studio"
    ): GitHubPushResult = withContext(Dispatchers.IO) {
        val client = clientForPing(60L)
        val trimmedRepo = repoInput.trim()
        val explicitOwner = if ("/" in trimmedRepo) trimmedRepo.substringBefore("/").trim() else ""
        val repoName = trimmedRepo.substringAfterLast("/").trim().replace(Regex("[^A-Za-z0-9._-]"), "-")
        if (repoName.isBlank()) {
            return@withContext GitHubPushResult(false, "Invalid repository name", trimmedRepo)
        }

        val resolvedOwner = explicitOwner.ifBlank { ownerHint.trim() }.ifBlank {
            val userPing = verifyGitHubToken(token)
            userPing.githubLogin.orEmpty()
        }
        if (resolvedOwner.isBlank()) {
            return@withContext GitHubPushResult(false, "Unable to resolve GitHub username/owner from token", repoName)
        }

        val fullRepo = "$resolvedOwner/$repoName"
        val ensureOk = ensureRepositoryExists(client, token, resolvedOwner, repoName, description)
        if (!ensureOk.first) {
            return@withContext GitHubPushResult(false, ensureOk.second, fullRepo)
        }

        var branchInfo = resolveDefaultBranchAndHead(client, token, fullRepo)
        if (branchInfo == null) {
            val bootOk = bootstrapEmptyRepo(client, token, fullRepo, repoName, description)
            if (!bootOk.first) {
                return@withContext GitHubPushResult(false, bootOk.second, fullRepo)
            }
            branchInfo = resolveDefaultBranchAndHead(client, token, fullRepo)
                ?: return@withContext GitHubPushResult(false, "Failed to resolve default branch after init", fullRepo)
        }

        val (branchName, headCommitSha) = branchInfo
        val baseTreeSha = fetchCommitTreeSha(client, token, fullRepo, headCommitSha)
            ?: return@withContext GitHubPushResult(false, "Unable to resolve base Git tree", fullRepo)

        val treeEntries = JSONArray()
        for (file in files) {
            val blobSha = createBlob(client, token, fullRepo, file.content)
                ?: return@withContext GitHubPushResult(false, "Failed creating blob for ${file.path}", fullRepo)
            treeEntries.put(JSONObject().apply {
                put("path", file.path)
                put("mode", if (file.path.endsWith(".sh") || file.path == "gradlew") "100755" else "100644")
                put("type", "blob")
                put("sha", blobSha)
            })
        }

        val newTreeSha = createTree(client, token, fullRepo, baseTreeSha, treeEntries)
            ?: return@withContext GitHubPushResult(false, "Failed creating Git tree", fullRepo)

        val newCommitSha = createCommit(client, token, fullRepo, commitMessage, newTreeSha, headCommitSha)
            ?: return@withContext GitHubPushResult(false, "Failed creating Git commit", fullRepo)

        val updated = updateBranchRef(client, token, fullRepo, branchName, newCommitSha)
        if (!updated) {
            return@withContext GitHubPushResult(false, "Failed updating branch refs/heads/$branchName", fullRepo)
        }

        GitHubPushResult(
            ok = true,
            message = "Committed ${files.size} files to $fullRepo ($branchName)",
            repoFullName = fullRepo,
            filesCommitted = files.size
        )
    }

    suspend fun fetchLatestWorkflowRun(
        token: String,
        repoFullName: String
    ): WorkflowRunStatus? = withContext(Dispatchers.IO) {
        val client = clientForPing(30L)
        val req = Request.Builder()
            .url("https://api.github.com/repos/$repoFullName/actions/runs?per_page=1")
            .header("Accept", "application/vnd.github+json")
            .header("Authorization", "Bearer $token")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .get()
            .build()

        return@withContext try {
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return@use null
                val root = JSONObject(res.body?.string().orEmpty())
                val runs = root.optJSONArray("workflow_runs") ?: return@use null
                if (runs.length() == 0) return@use null
                val run = runs.getJSONObject(0)
                val runId = run.optLong("id")
                val status = run.optString("status")
                val conclusion = run.optString("conclusion").takeIf { it.isNotBlank() && it != "null" }
                val htmlUrl = run.optString("html_url")
                val failMsg = if (conclusion == "failure") {
                    fetchFailedStepSummary(client, token, repoFullName, runId)
                } else {
                    ""
                }
                WorkflowRunStatus(runId, status, conclusion, htmlUrl, failMsg)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun fetchFailedStepSummary(
        client: OkHttpClient,
        token: String,
        repoFullName: String,
        runId: Long
    ): String {
        val req = Request.Builder()
            .url("https://api.github.com/repos/$repoFullName/actions/runs/$runId/jobs")
            .header("Accept", "application/vnd.github+json")
            .header("Authorization", "Bearer $token")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .get()
            .build()
        return try {
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return@use "Workflow failed"
                val jobs = JSONObject(res.body?.string().orEmpty()).optJSONArray("jobs") ?: return@use "Workflow failed"
                val failedSteps = mutableListOf<String>()
                for (i in 0 until jobs.length()) {
                    val job = jobs.getJSONObject(i)
                    val steps = job.optJSONArray("steps") ?: continue
                    for (j in 0 until steps.length()) {
                        val step = steps.getJSONObject(j)
                        if (step.optString("conclusion") == "failure") {
                            failedSteps.add("${job.optString("name")} -> ${step.optString("name")}")
                        }
                    }
                }
                failedSteps.joinToString("; ").ifBlank { "GitHub Actions workflow failed" }
            }
        } catch (_: Exception) {
            "Workflow failed"
        }
    }

    private fun ensureRepositoryExists(
        client: OkHttpClient,
        token: String,
        owner: String,
        repoName: String,
        description: String
    ): Pair<Boolean, String> {
        val checkReq = githubRequestBuilder("https://api.github.com/repos/$owner/$repoName", token).get().build()
        client.newCall(checkReq).execute().use { res ->
            if (res.isSuccessful) return true to "Repository exists"
            if (res.code != 404) {
                return false to "GitHub repo check failed (${res.code}): ${extractJsonMessage(res.body?.string().orEmpty())}"
            }
        }

        val payload = JSONObject().apply {
            put("name", repoName)
            put("description", description)
            put("private", false)
            put("auto_init", true)
        }
        val createReq = githubRequestBuilder("https://api.github.com/user/repos", token)
            .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        client.newCall(createReq).execute().use { res ->
            if (res.isSuccessful || res.code == 201) return true to "Created repository $owner/$repoName"
            return false to "Failed creating repo (${res.code}): ${extractJsonMessage(res.body?.string().orEmpty())}"
        }
    }

    private fun resolveDefaultBranchAndHead(
        client: OkHttpClient,
        token: String,
        fullRepo: String
    ): Pair<String, String>? {
        val repoReq = githubRequestBuilder("https://api.github.com/repos/$fullRepo", token).get().build()
        val defaultBranch = client.newCall(repoReq).execute().use { res ->
            if (!res.isSuccessful) return null
            JSONObject(res.body?.string().orEmpty()).optString("default_branch", "main")
        }
        val refReq = githubRequestBuilder("https://api.github.com/repos/$fullRepo/git/ref/heads/$defaultBranch", token).get().build()
        return client.newCall(refReq).execute().use { res ->
            if (!res.isSuccessful) return null
            val sha = JSONObject(res.body?.string().orEmpty()).optJSONObject("object")?.optString("sha").orEmpty()
            if (sha.isBlank()) null else defaultBranch to sha
        }
    }

    private fun bootstrapEmptyRepo(
        client: OkHttpClient,
        token: String,
        fullRepo: String,
        repoName: String,
        description: String
    ): Pair<Boolean, String> {
        val readmeBytes = "# $repoName\n\n$description\n".toByteArray(StandardCharsets.UTF_8)
        val encoded = Base64.encodeToString(readmeBytes, Base64.NO_WRAP)
        val payload = JSONObject().apply {
            put("message", "chore: initialize repository")
            put("content", encoded)
        }
        val req = githubRequestBuilder("https://api.github.com/repos/$fullRepo/contents/README.md", token)
            .put(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()
        return client.newCall(req).execute().use { res ->
            if (res.isSuccessful || res.code == 201) {
                true to "Initialized README.md"
            } else {
                false to "Failed initializing empty repo (${res.code}): ${extractJsonMessage(res.body?.string().orEmpty())}"
            }
        }
    }

    private fun fetchCommitTreeSha(client: OkHttpClient, token: String, fullRepo: String, commitSha: String): String? {
        val req = githubRequestBuilder("https://api.github.com/repos/$fullRepo/git/commits/$commitSha", token).get().build()
        return client.newCall(req).execute().use { res ->
            if (!res.isSuccessful) return null
            JSONObject(res.body?.string().orEmpty()).optJSONObject("tree")?.optString("sha")?.takeIf { it.isNotBlank() }
        }
    }

    private fun createBlob(client: OkHttpClient, token: String, fullRepo: String, content: String): String? {
        val encoded = Base64.encodeToString(content.toByteArray(StandardCharsets.UTF_8), Base64.NO_WRAP)
        val payload = JSONObject().apply {
            put("content", encoded)
            put("encoding", "base64")
        }
        val req = githubRequestBuilder("https://api.github.com/repos/$fullRepo/git/blobs", token)
            .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()
        return client.newCall(req).execute().use { res ->
            if (!res.isSuccessful) return null
            JSONObject(res.body?.string().orEmpty()).optString("sha").takeIf { it.isNotBlank() }
        }
    }

    private fun createTree(
        client: OkHttpClient,
        token: String,
        fullRepo: String,
        baseTreeSha: String,
        entries: JSONArray
    ): String? {
        val payload = JSONObject().apply {
            put("base_tree", baseTreeSha)
            put("tree", entries)
        }
        val req = githubRequestBuilder("https://api.github.com/repos/$fullRepo/git/trees", token)
            .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()
        return client.newCall(req).execute().use { res ->
            if (!res.isSuccessful) return null
            JSONObject(res.body?.string().orEmpty()).optString("sha").takeIf { it.isNotBlank() }
        }
    }

    private fun createCommit(
        client: OkHttpClient,
        token: String,
        fullRepo: String,
        message: String,
        treeSha: String,
        parentSha: String
    ): String? {
        val payload = JSONObject().apply {
            put("message", message)
            put("tree", treeSha)
            put("parents", JSONArray().put(parentSha))
        }
        val req = githubRequestBuilder("https://api.github.com/repos/$fullRepo/git/commits", token)
            .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()
        return client.newCall(req).execute().use { res ->
            if (!res.isSuccessful) return null
            JSONObject(res.body?.string().orEmpty()).optString("sha").takeIf { it.isNotBlank() }
        }
    }

    private fun updateBranchRef(
        client: OkHttpClient,
        token: String,
        fullRepo: String,
        branch: String,
        commitSha: String
    ): Boolean {
        val payload = JSONObject().apply {
            put("sha", commitSha)
            put("force", true)
        }
        val req = githubRequestBuilder("https://api.github.com/repos/$fullRepo/git/refs/heads/$branch", token)
            .patch(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()
        return client.newCall(req).execute().use { res -> res.isSuccessful }
    }

    private fun githubRequestBuilder(url: String, token: String): Request.Builder {
        return Request.Builder()
            .url(url)
            .header("Accept", "application/vnd.github+json")
            .header("Authorization", "Bearer $token")
            .header("X-GitHub-Api-Version", "2022-11-28")
    }

    private fun extractJsonMessage(raw: String): String {
        return try {
            JSONObject(raw).optString("message")
        } catch (_: Exception) {
            raw.take(160)
        }
    }
}
