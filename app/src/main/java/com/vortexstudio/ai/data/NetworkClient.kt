package com.vortexstudio.ai.data

import android.util.Base64
import com.vortexstudio.ai.model.VortexDefaults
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

    val openRouterClient: OpenRouterClient = OpenRouterClient(baseClient)

    private fun clientForTimeout(timeoutSeconds: Long): OkHttpClient {
        return baseClient.newBuilder()
            .connectTimeout(timeoutSeconds, TimeUnit.SECONDS)
            .readTimeout(timeoutSeconds, TimeUnit.SECONDS)
            .writeTimeout(timeoutSeconds, TimeUnit.SECONDS)
            .callTimeout(timeoutSeconds + 15L, TimeUnit.SECONDS)
            .build()
    }

    suspend fun testOpenRouterConnection(
        candidateKey: String,
        activeModel: String
    ): PingResult = withContext(Dispatchers.IO) {
        val cleanKey = candidateKey.trim()
        if (cleanKey.isBlank()) {
            return@withContext PingResult(
                ok = false,
                statusCode = 401,
                message = "OpenRouter API key is blank. Enter a valid key and try again.",
                latencyMs = 0L
            )
        }

        val logicalModel = VortexDefaults.sanitizeModel(activeModel)
        val apiModelId = VortexDefaults.resolveOpenRouterApiModelId(logicalModel)
        val start = System.currentTimeMillis()

        val result = openRouterClient.generateCompletion(
            modelId = logicalModel,
            userPrompt = "Reply with OK",
            systemPrompt = "Respond with only the word OK.",
            apiKey = cleanKey,
            timeoutSeconds = 25L,
            maxTokens = 8
        )
        val latency = System.currentTimeMillis() - start

        when (result) {
            is OpenRouterResult.Success -> PingResult(
                ok = true,
                statusCode = 200,
                message = "OpenRouter active via $logicalModel ($apiModelId)",
                latencyMs = result.latencyMs
            )

            is OpenRouterResult.Failure -> PingResult(
                ok = false,
                statusCode = result.code,
                message = result.message,
                latencyMs = latency
            )
        }
    }

    suspend fun testGitHubConnection(
        candidateToken: String,
        candidateOwner: String
    ): PingResult = withContext(Dispatchers.IO) {
        val cleanToken = candidateToken.trim()
        if (cleanToken.isBlank()) {
            return@withContext PingResult(
                ok = false,
                statusCode = 401,
                message = "GitHub token is blank. Add a Personal Access Token with repo & workflow scopes.",
                latencyMs = 0L
            )
        }

        val request = Request.Builder()
            .url("https://api.github.com/user")
            .addHeader("Authorization", "Bearer $cleanToken")
            .addHeader("Accept", "application/vnd.github+json")
            .addHeader("X-GitHub-Api-Version", "2022-11-28")
            .build()

        val start = System.currentTimeMillis()
        try {
            clientForTimeout(20L).newCall(request).execute().use { response ->
                val latency = System.currentTimeMillis() - start
                val body = response.body?.string().orEmpty()
                if (response.isSuccessful) {
                    val login = JSONObject(body).optString("login").ifBlank { candidateOwner.trim() }
                    PingResult(
                        ok = true,
                        statusCode = response.code,
                        message = "GitHub connected as @$login",
                        latencyMs = latency,
                        githubLogin = login
                    )
                } else {
                    val errMsg = try {
                        JSONObject(body).optString("message").ifBlank { response.message }
                    } catch (_: Exception) {
                        response.message.ifBlank { "HTTP ${response.code}" }
                    }
                    PingResult(
                        ok = false,
                        statusCode = response.code,
                        message = "GitHub error (${response.code}): $errMsg",
                        latencyMs = latency
                    )
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: IOException) {
            PingResult(
                ok = false,
                statusCode = -1,
                message = "Network error connecting to GitHub: ${e.message ?: "I/O error"}",
                latencyMs = System.currentTimeMillis() - start
            )
        }
    }

    fun parseBuildPlan(
        rawContent: String,
        fallbackSummary: String = "Generated Vortex Studio project"
    ): ParsedBuildPlan? {
        val cleaned = extractJsonObject(rawContent) ?: return null
        return try {
            val root = JSONObject(cleaned)
            val summary = root.optString("summary").ifBlank { fallbackSummary }
            val filesArray = root.optJSONArray("files") ?: return null
            val parsedFiles = mutableListOf<GeneratedFileSpec>()
            for (i in 0 until filesArray.length()) {
                val item = filesArray.optJSONObject(i) ?: continue
                val path = item.optString("path").trim().removePrefix("/")
                if (path.isBlank() || path.contains("..")) continue
                val content = item.optString("content")
                parsedFiles.add(GeneratedFileSpec(path = path, content = content))
            }
            if (parsedFiles.isEmpty()) null else ParsedBuildPlan(summary = summary, files = parsedFiles)
        } catch (_: Exception) {
            null
        }
    }

    private fun extractJsonObject(raw: String): String? {
        var text = raw.trim()
        if (text.startsWith("```")) {
            text = text.removePrefix("```json").removePrefix("```JSON").removePrefix("```").trim()
            if (text.endsWith("```")) {
                text = text.removeSuffix("```").trim()
            }
        }
        val start = text.indexOf('{')
        val end = text.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        return text.substring(start, end + 1)
    }

    suspend fun createOrUpdateRepoAndPush(
        owner: String,
        repoName: String,
        description: String,
        token: String,
        files: List<GeneratedFileSpec>,
        commitMessage: String = "feat: generated by Vortex Studio OpenRouter AI"
    ): GitHubPushResult = withContext(Dispatchers.IO) {
        val cleanOwner = owner.trim().removePrefix("@")
        val cleanRepo = repoName.trim().substringAfterLast("/")
        val cleanToken = token.trim()
        val fullName = "$cleanOwner/$cleanRepo"

        if (cleanOwner.isBlank() || cleanRepo.isBlank() || cleanToken.isBlank()) {
            return@withContext GitHubPushResult(
                ok = false,
                message = "GitHub owner, repository name, and token are required.",
                repoFullName = fullName
            )
        }

        val http = clientForTimeout(60L)

        try {
            val checkReq = Request.Builder()
                .url("https://api.github.com/repos/$cleanOwner/$cleanRepo")
                .addHeader("Authorization", "Bearer $cleanToken")
                .addHeader("Accept", "application/vnd.github+json")
                .build()
            val repoExists = http.newCall(checkReq).execute().use { it.isSuccessful }

            if (!repoExists) {
                val createBody = JSONObject().apply {
                    put("name", cleanRepo)
                    put("description", description.take(250))
                    put("private", false)
                    put("auto_init", true)
                }
                val createReq = Request.Builder()
                    .url("https://api.github.com/user/repos")
                    .addHeader("Authorization", "Bearer $cleanToken")
                    .addHeader("Accept", "application/vnd.github+json")
                    .post(createBody.toString().toRequestBody(JSON_MEDIA_TYPE))
                    .build()
                http.newCall(createReq).execute().use { resp ->
                    if (!resp.isSuccessful && resp.code != 422) {
                        val err = resp.body?.string().orEmpty()
                        return@withContext GitHubPushResult(
                            ok = false,
                            message = "Failed to create repo $fullName (HTTP ${resp.code}): ${err.take(240)}",
                            repoFullName = fullName
                        )
                    }
                }
            }

            var committed = 0
            for (file in files) {
                val encodedPath = file.path.split("/").joinToString("/") { it }
                val url = "https://api.github.com/repos/$cleanOwner/$cleanRepo/contents/$encodedPath"
                val existingSha = http.newCall(
                    Request.Builder()
                        .url(url)
                        .addHeader("Authorization", "Bearer $cleanToken")
                        .addHeader("Accept", "application/vnd.github+json")
                        .build()
                ).execute().use { resp ->
                    if (resp.isSuccessful) {
                        runCatching { JSONObject(resp.body?.string().orEmpty()).optString("sha") }.getOrNull()
                            ?.takeIf { it.isNotBlank() }
                    } else null
                }

                val base64Content = Base64.encodeToString(
                    file.content.toByteArray(StandardCharsets.UTF_8),
                    Base64.NO_WRAP
                )
                val putBody = JSONObject().apply {
                    put("message", commitMessage)
                    put("content", base64Content)
                    if (existingSha != null) put("sha", existingSha)
                }
                val putReq = Request.Builder()
                    .url(url)
                    .addHeader("Authorization", "Bearer $cleanToken")
                    .addHeader("Accept", "application/vnd.github+json")
                    .put(putBody.toString().toRequestBody(JSON_MEDIA_TYPE))
                    .build()
                http.newCall(putReq).execute().use { resp ->
                    if (resp.isSuccessful) {
                        committed++
                    }
                }
            }

            if (committed == 0) {
                return@withContext GitHubPushResult(
                    ok = false,
                    message = "No files could be committed to $fullName. Check token repo permissions.",
                    repoFullName = fullName
                )
            }

            GitHubPushResult(
                ok = true,
                message = "Pushed $committed/${files.size} files to $fullName",
                repoFullName = fullName,
                filesCommitted = committed,
                htmlUrl = "https://github.com/$fullName"
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            GitHubPushResult(
                ok = false,
                message = "GitHub push failed: ${e.message ?: e.javaClass.simpleName}",
                repoFullName = fullName
            )
        }
    }

    suspend fun pollLatestWorkflowRun(
        owner: String,
        repoName: String,
        token: String
    ): WorkflowRunStatus? = withContext(Dispatchers.IO) {
        val cleanOwner = owner.trim().removePrefix("@")
        val cleanRepo = repoName.trim().substringAfterLast("/")
        val cleanToken = token.trim()
        if (cleanOwner.isBlank() || cleanRepo.isBlank() || cleanToken.isBlank()) return@withContext null

        val req = Request.Builder()
            .url("https://api.github.com/repos/$cleanOwner/$cleanRepo/actions/runs?per_page=1")
            .addHeader("Authorization", "Bearer $cleanToken")
            .addHeader("Accept", "application/vnd.github+json")
            .build()

        try {
            clientForTimeout(20L).newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext null
                val root = JSONObject(resp.body?.string().orEmpty())
                val runs = root.optJSONArray("workflow_runs") ?: return@withContext null
                val latest = runs.optJSONObject(0) ?: return@withContext null
                WorkflowRunStatus(
                    id = latest.optLong("id", 0L),
                    status = latest.optString("status"),
                    conclusion = latest.optString("conclusion").takeIf { it.isNotBlank() && it != "null" },
                    htmlUrl = latest.optString("html_url"),
                    failureSummary = if (latest.optString("conclusion") == "failure") {
                        "Workflow run #${latest.optLong("run_number", 0L)} failed"
                    } else ""
                )
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
