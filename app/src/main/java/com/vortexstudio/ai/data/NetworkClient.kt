package com.vortexstudio.ai.data

import android.util.Base64
import com.vortexstudio.ai.model.BuildMode
import com.vortexstudio.ai.model.MinecraftJavaMapper
import com.vortexstudio.ai.model.VortexDefaults
import com.vortexstudio.ai.model.WorkspaceBuildConfig
import kotlinx.coroutines.CancellationException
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
    val filesCommitted: Int = 0,
    val htmlUrl: String = ""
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

    private fun clientForTimeout(timeoutSeconds: Long): OkHttpClient {
        return baseClient.newBuilder()
            .connectTimeout(timeoutSeconds, TimeUnit.SECONDS)
            .readTimeout(timeoutSeconds, TimeUnit.SECONDS)
            .writeTimeout(timeoutSeconds, TimeUnit.SECONDS)
            .callTimeout(timeoutSeconds + 15L, TimeUnit.SECONDS)
            .build()
    }

    suspend fun testGeminiConnection(candidateKey: String, activeModel: String): PingResult = withContext(Dispatchers.IO) {
        val cleanKey = candidateKey.trim()
        if (cleanKey.isBlank()) {
            return@withContext PingResult(false, 400, "Gemini API key is blank. Enter a valid key and try again.", 0L)
        }

        val targetModel = VortexDefaults.sanitizeModel(activeModel)
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$targetModel:generateContent?key=$cleanKey"
        val bodyJson = JSONObject().apply {
            put(
                "contents",
                JSONArray().put(
                    JSONObject().apply {
                        put(
                            "parts",
                            JSONArray().put(JSONObject().put("text", "ping"))
                        )
                    }
                )
            )
            put(
                "generationConfig",
                JSONObject().put("maxOutputTokens", 4)
            )
        }

        val request = Request.Builder()
            .url(url)
            .post(bodyJson.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()

        val start = System.currentTimeMillis()
        val pingClient = clientForTimeout(15L)
        try {
            pingClient.newCall(request).execute().use { response ->
                val latency = System.currentTimeMillis() - start
                val bodyStr = response.body?.string().orEmpty()
                if (response.isSuccessful) {
                    PingResult(true, response.code, "Gemini active via $targetModel", latency)
                } else {
                    val rawError = try {
                        JSONObject(bodyStr).optJSONObject("error")?.optString("message")
                            ?.takeIf { it.isNotBlank() } ?: response.message.ifBlank { "HTTP ${response.code}" }
                    } catch (_: Exception) {
                        response.message.ifBlank { "HTTP ${response.code}" }
                    }
                    val hint = when (response.code) {
                        400 -> if (rawError.contains("API key", ignoreCase = true)) "Invalid API key — $rawError" else rawError
                        401 -> "Unauthorized — $rawError"
                        403 -> "Access denied — $rawError"
                        404 -> "Model '$targetModel' unavailable — $rawError"
                        429 -> "Quota/Rate limit exceeded — $rawError"
                        else -> rawError
                    }
                    PingResult(false, response.code, hint, latency)
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            val latency = System.currentTimeMillis() - start
            PingResult(false, 0, "Network error: ${e.message ?: "Unable to reach Gemini API"}", latency)
        }
    }

    suspend fun testGitHubConnection(candidateToken: String): PingResult = withContext(Dispatchers.IO) {
        val cleanToken = candidateToken.trim()
        if (cleanToken.isBlank()) {
            return@withContext PingResult(false, 400, "GitHub token (PAT) is blank. Enter a valid token and try again.", 0L)
        }

        val request = githubRequestBuilder("https://api.github.com/user", cleanToken)
            .get()
            .build()

        val start = System.currentTimeMillis()
        val pingClient = clientForTimeout(15L)
        try {
            pingClient.newCall(request).execute().use { response ->
                val latency = System.currentTimeMillis() - start
                val bodyStr = response.body?.string().orEmpty()
                if (response.isSuccessful) {
                    val login = try {
                        JSONObject(bodyStr).optString("login").takeIf { it.isNotBlank() }
                    } catch (_: Exception) {
                        null
                    }
                    val scopesHeader = response.header("X-OAuth-Scopes").orEmpty()
                    val scopeNote = if (scopesHeader.isNotBlank()) {
                        val hasRepo = scopesHeader.split(",").any { it.trim() == "repo" }
                        if (hasRepo) " (repo scope OK)" else " (scopes: $scopesHeader)"
                    } else {
                        ""
                    }
                    val msg = if (login != null) {
                        "Authenticated as @$login$scopeNote"
                    } else {
                        "GitHub PAT valid$scopeNote"
                    }
                    PingResult(true, response.code, msg, latency, githubLogin = login)
                } else {
                    val apiMsg = try {
                        JSONObject(bodyStr).optString("message").takeIf { it.isNotBlank() }
                            ?: response.message.ifBlank { "HTTP ${response.code}" }
                    } catch (_: Exception) {
                        response.message.ifBlank { "HTTP ${response.code}" }
                    }
                    val detail = when (response.code) {
                        401 -> "Invalid or expired token — $apiMsg"
                        403 -> "Permission denied / rate limited — $apiMsg"
                        else -> apiMsg
                    }
                    PingResult(false, response.code, detail, latency)
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            val latency = System.currentTimeMillis() - start
            PingResult(false, 0, "Network error: ${e.message ?: "Unable to reach GitHub API"}", latency)
        }
    }

    fun parseBuildPlan(rawContent: String): ParsedBuildPlan? {
        val trimmed = rawContent.trim()
        val cleaned = when {
            trimmed.startsWith("```") -> {
                trimmed
                    .removePrefix("```json")
                    .removePrefix("```")
                    .removeSuffix("```")
                    .trim()
            }
            else -> trimmed
        }

        val startIdx = cleaned.indexOf('{')
        val endIdx = cleaned.lastIndexOf('}')
        if (startIdx < 0 || endIdx <= startIdx) return null

        val jsonCandidate = cleaned.substring(startIdx, endIdx + 1)
        return try {
            val obj = JSONObject(jsonCandidate)
            val summary = obj.optString("summary", "Generated project files").trim()
            val arr = obj.optJSONArray("files") ?: return null
            val files = buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    val path = item.optString("path").trim().removePrefix("/")
                    val content = item.optString("content")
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

    fun enforceMinecraftWorkflowToolchain(
        files: List<GeneratedFileSpec>,
        mode: BuildMode,
        config: WorkspaceBuildConfig
    ): List<GeneratedFileSpec> {
        if (mode != BuildMode.PLUGIN && mode != BuildMode.MOD) return files
        val toolchain = MinecraftJavaMapper.resolveToolchain(
            minecraftVersion = config.minecraftVersion,
            javaRuntime = config.selectedJavaRuntime,
            universalMode = config.universalMode
        )
        val javaRegex = Regex("""(?m)^(\s*java-version:\s*)["']?[0-9]+["']?(\s*)$""")
        val gradleRegex = Regex("""(?m)^(\s*gradle-version:\s*)["']?[0-9.]+["']?(\s*)$""")
        val setupJavaHeaderRegex = Regex("""(?m)^(\s*-\s*name:\s*Set up JDK)\s+[0-9]+(\s*)$""")

        return files.map { spec ->
            val lowerPath = spec.path.lowercase()
            if (lowerPath.startsWith(".github/workflows/") && (lowerPath.endsWith(".yml") || lowerPath.endsWith(".yaml"))) {
                var updated = spec.content
                updated = javaRegex.replace(updated) { m ->
                    "${m.groupValues[1]}\"${toolchain.javaVersion}\"${m.groupValues[2]}"
                }
                updated = gradleRegex.replace(updated) { m ->
                    "${m.groupValues[1]}\"${toolchain.gradleVersion}\"${m.groupValues[2]}"
                }
                updated = setupJavaHeaderRegex.replace(updated) { m ->
                    val labelSuffix = if (config.universalMode) "${toolchain.javaVersion} (Universal)" else toolchain.javaVersion
                    "${m.groupValues[1]} $labelSuffix${m.groupValues[2]}"
                }
                if (config.universalMode && !updated.contains("UNIVERSAL_MODE")) {
                    updated = updated.replaceFirst(
                        "jobs:",
                        "env:\n  UNIVERSAL_MODE: \"true\"\n  MC_BYTECODE_TARGET: \"${toolchain.bytecodeTarget}\"\n\njobs:"
                    )
                } else if (!config.universalMode && !updated.contains("MC_TARGET_VERSION")) {
                    updated = updated.replaceFirst(
                        "jobs:",
                        "env:\n  MC_TARGET_VERSION: \"${config.minecraftVersion}\"\n  MC_JAVA_VERSION: \"${toolchain.javaVersion}\"\n  MC_GRADLE_VERSION: \"${toolchain.gradleVersion}\"\n\njobs:"
                    )
                }
                spec.copy(content = updated)
            } else {
                spec
            }
        }
    }

    suspend fun pushProjectToGitHub(
        token: String,
        owner: String,
        repoName: String,
        mode: BuildMode,
        workspaceConfig: WorkspaceBuildConfig,
        files: List<GeneratedFileSpec>,
        commitMessage: String
    ): GitHubPushResult = withContext(Dispatchers.IO) {
        val cleanToken = token.trim()
        val cleanRepo = repoName.trim().replace(Regex("[^a-zA-Z0-9._-]"), "-")
        if (cleanToken.isBlank()) {
            return@withContext GitHubPushResult(false, "GitHub token is missing. Configure it in Settings.", cleanRepo)
        }
        if (cleanRepo.isBlank()) {
            return@withContext GitHubPushResult(false, "Repository name is required.", "")
        }

        val client = clientForTimeout(45L)
        val resolvedOwner = owner.trim().removePrefix("@").ifBlank {
            val userCheck = testGitHubConnection(cleanToken)
            if (!userCheck.ok || userCheck.githubLogin.isNullOrBlank()) {
                return@withContext GitHubPushResult(false, "Unable to resolve GitHub owner: ${userCheck.message}", cleanRepo)
            }
            userCheck.githubLogin
        }
        val fullName = "$resolvedOwner/$cleanRepo"

        try {
            val ensureRepo = ensureRepositoryExists(client, cleanToken, resolvedOwner, cleanRepo)
            if (!ensureRepo.first) {
                return@withContext GitHubPushResult(false, ensureRepo.second, fullName)
            }
            val htmlUrl = "https://github.com/$fullName"
            val normalizedFiles = enforceMinecraftWorkflowToolchain(files, mode, workspaceConfig)
            var committedCount = 0

            for (fileSpec in normalizedFiles) {
                val safePath = fileSpec.path.trim().removePrefix("/")
                if (safePath.isBlank()) continue
                val existingSha = fetchFileSha(client, cleanToken, fullName, safePath)
                val encoded = Base64.encodeToString(
                    fileSpec.content.toByteArray(StandardCharsets.UTF_8),
                    Base64.NO_WRAP
                )
                val putBody = JSONObject().apply {
                    put("message", commitMessage)
                    put("content", encoded)
                    if (!existingSha.isNullOrBlank()) put("sha", existingSha)
                }
                val putReq = githubRequestBuilder("https://api.github.com/repos/$fullName/contents/$safePath", cleanToken)
                    .put(putBody.toString().toRequestBody(JSON_MEDIA_TYPE))
                    .build()

                client.newCall(putReq).execute().use { resp ->
                    if (resp.isSuccessful) {
                        committedCount++
                    } else {
                        val errBody = resp.body?.string().orEmpty()
                        val errMsg = runCatching { JSONObject(errBody).optString("message") }.getOrDefault("HTTP ${resp.code}")
                        return@withContext GitHubPushResult(
                            ok = false,
                            message = "Failed committing $safePath: $errMsg",
                            repoFullName = fullName,
                            filesCommitted = committedCount,
                            htmlUrl = htmlUrl
                        )
                    }
                }
            }

            GitHubPushResult(
                ok = true,
                message = "Committed $committedCount files to $fullName",
                repoFullName = fullName,
                filesCommitted = committedCount,
                htmlUrl = htmlUrl
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (io: IOException) {
            GitHubPushResult(false, "GitHub network error: ${io.message}", fullName)
        } catch (e: Exception) {
            GitHubPushResult(false, "GitHub push failed: ${e.message}", fullName)
        }
    }

    private fun ensureRepositoryExists(
        client: OkHttpClient,
        token: String,
        owner: String,
        repo: String
    ): Pair<Boolean, String> {
        val checkReq = githubRequestBuilder("https://api.github.com/repos/$owner/$repo", token)
            .get()
            .build()
        client.newCall(checkReq).execute().use { resp ->
            if (resp.isSuccessful) return true to "Exists"
            if (resp.code != 404) {
                val msg = runCatching { JSONObject(resp.body?.string().orEmpty()).optString("message") }.getOrDefault("HTTP ${resp.code}")
                return false to "Cannot access repository $owner/$repo: $msg"
            }
        }

        val createBody = JSONObject().apply {
            put("name", repo)
            put("private", false)
            put("auto_init", true)
            put("description", "Generated by Vortex Studio AI")
        }
        val createReq = githubRequestBuilder("https://api.github.com/user/repos", token)
            .post(createBody.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()
        client.newCall(createReq).execute().use { resp ->
            return if (resp.isSuccessful || resp.code == 422) {
                true to "Created"
            } else {
                val msg = runCatching { JSONObject(resp.body?.string().orEmpty()).optString("message") }.getOrDefault("HTTP ${resp.code}")
                false to "Failed creating repo $owner/$repo: $msg"
            }
        }
    }

    private fun fetchFileSha(
        client: OkHttpClient,
        token: String,
        fullName: String,
        path: String
    ): String? {
        val req = githubRequestBuilder("https://api.github.com/repos/$fullName/contents/$path", token)
            .get()
            .build()
        return client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@use null
            runCatching {
                JSONObject(resp.body?.string().orEmpty()).optString("sha").takeIf { it.isNotBlank() }
            }.getOrNull()
        }
    }

    suspend fun fetchLatestWorkflowRun(
        token: String,
        fullName: String
    ): WorkflowRunStatus? = withContext(Dispatchers.IO) {
        val cleanToken = token.trim()
        if (cleanToken.isBlank() || fullName.isBlank()) return@withContext null
        val client = clientForTimeout(20L)
        val req = githubRequestBuilder("https://api.github.com/repos/$fullName/actions/runs?per_page=1", cleanToken)
            .get()
            .build()
        runCatching {
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val root = JSONObject(resp.body?.string().orEmpty())
                val run = root.optJSONArray("workflow_runs")?.optJSONObject(0) ?: return@use null
                WorkflowRunStatus(
                    id = run.optLong("id"),
                    status = run.optString("status"),
                    conclusion = run.optString("conclusion").takeIf { it.isNotBlank() && it != "null" },
                    htmlUrl = run.optString("html_url")
                )
            }
        }.getOrNull()
    }

    private fun githubRequestBuilder(url: String, token: String): Request.Builder {
        return Request.Builder()
            .url(url)
            .header("Authorization", "Bearer ${token.trim()}")
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .header("User-Agent", "VortexStudio-Android")
    }

    companion object {
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
