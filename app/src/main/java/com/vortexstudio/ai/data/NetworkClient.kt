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
            return@withContext PingResult(false, 400, "Gemini API key is blank", 0L)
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
                    val errorMsg = try {
                        JSONObject(bodyStr).optJSONObject("error")?.optString("message")?.takeIf { it.isNotBlank() }
                            ?: "HTTP ${response.code}"
                    } catch (_: Exception) {
                        "HTTP ${response.code}"
                    }
                    PingResult(false, response.code, errorMsg, latency)
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            val latency = System.currentTimeMillis() - start
            PingResult(false, 0, e.message ?: "Network error", latency)
        }
    }

    suspend fun testGitHubConnection(candidateToken: String): PingResult = withContext(Dispatchers.IO) {
        val cleanToken = candidateToken.trim()
        if (cleanToken.isBlank()) {
            return@withContext PingResult(false, 400, "GitHub token is blank", 0L)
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
                        JSONObject(bodyStr).optString("login").ifBlank { null }
                    } catch (_: Exception) {
                        null
                    }
                    val msg = if (login != null) "Connected as @$login" else "GitHub token valid"
                    PingResult(true, response.code, msg, latency, githubLogin = login)
                } else {
                    val errorMsg = try {
                        JSONObject(bodyStr).optString("message").takeIf { it.isNotBlank() }
                            ?: "HTTP ${response.code}"
                    } catch (_: Exception) {
                        "HTTP ${response.code}"
                    }
                    PingResult(false, response.code, errorMsg, latency)
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            val latency = System.currentTimeMillis() - start
            PingResult(false, 0, e.message ?: "Network error", latency)
        }
    }

    fun parseBuildPlan(rawResponse: String): ParsedBuildPlan {
        val cleaned = extractJsonObject(rawResponse)
        val root = JSONObject(cleaned)
        val summary = root.optString("summary", "Generated project files").ifBlank { "Generated project files" }
        val filesArr = root.optJSONArray("files") ?: JSONArray()
        val files = buildList {
            for (i in 0 until filesArr.length()) {
                val obj = filesArr.optJSONObject(i) ?: continue
                val path = obj.optString("path").trim().removePrefix("/")
                val content = obj.optString("content", "")
                if (path.isNotBlank() && !path.contains("..")) {
                    add(GeneratedFileSpec(path = path, content = content))
                }
            }
        }
        if (files.isEmpty()) {
            throw IllegalStateException("AI returned JSON without any valid files.")
        }
        return ParsedBuildPlan(summary = summary, files = files)
    }

    suspend fun pushFilesToGitHub(
        token: String,
        owner: String,
        repoName: String,
        files: List<GeneratedFileSpec>,
        commitMessage: String,
        description: String = "Generated by Vortex Studio AI"
    ): GitHubPushResult = withContext(Dispatchers.IO) {
        val cleanToken = token.trim()
        val cleanOwner = owner.trim().removePrefix("@")
        val cleanRepo = repoName.trim().substringAfterLast("/")

        if (cleanToken.isBlank() || cleanRepo.isBlank()) {
            return@withContext GitHubPushResult(
                ok = false,
                message = "GitHub token and repository name are required.",
                repoFullName = if (cleanOwner.isNotBlank()) "$cleanOwner/$cleanRepo" else cleanRepo
            )
        }

        val client = clientForTimeout(30L)
        try {
            val resolvedOwner = if (cleanOwner.isNotBlank()) cleanOwner else {
                val userPing = testGitHubConnection(cleanToken)
                userPing.githubLogin ?: return@withContext GitHubPushResult(
                    ok = false,
                    message = "Could not resolve GitHub owner: ${userPing.message}",
                    repoFullName = cleanRepo
                )
            }

            val fullRepo = "$resolvedOwner/$cleanRepo"
            val repoExists = checkRepoExists(client, cleanToken, fullRepo)
            val htmlUrl = if (!repoExists) {
                val createdUrl = createRepo(client, cleanToken, cleanRepo, description)
                createdUrl ?: "https://github.com/$fullRepo"
            } else {
                "https://github.com/$fullRepo"
            }

            var committed = 0
            for (file in files) {
                val ok = putRepoFile(client, cleanToken, fullRepo, file, commitMessage)
                if (ok) {
                    committed += 1
                }
            }

            if (committed == 0) {
                return@withContext GitHubPushResult(
                    ok = false,
                    message = "Failed to commit files to $fullRepo. Check token repo permissions.",
                    repoFullName = fullRepo,
                    filesCommitted = 0,
                    htmlUrl = htmlUrl
                )
            }

            GitHubPushResult(
                ok = true,
                message = "Committed $committed/${files.size} files to $fullRepo",
                repoFullName = fullRepo,
                filesCommitted = committed,
                htmlUrl = htmlUrl
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: IOException) {
            GitHubPushResult(
                ok = false,
                message = e.message ?: "GitHub network error",
                repoFullName = if (cleanOwner.isNotBlank()) "$cleanOwner/$cleanRepo" else cleanRepo
            )
        } catch (e: Exception) {
            GitHubPushResult(
                ok = false,
                message = e.message ?: "GitHub push failed",
                repoFullName = if (cleanOwner.isNotBlank()) "$cleanOwner/$cleanRepo" else cleanRepo
            )
        }
    }

    suspend fun fetchLatestWorkflowRun(
        token: String,
        owner: String,
        repoName: String
    ): WorkflowRunStatus? = withContext(Dispatchers.IO) {
        val cleanToken = token.trim()
        val fullRepo = "${owner.trim().removePrefix("@")}/${repoName.trim().substringAfterLast("/")}"
        if (cleanToken.isBlank() || fullRepo.startsWith("/") || fullRepo.endsWith("/")) {
            return@withContext null
        }

        val client = clientForTimeout(20L)
        val request = githubRequestBuilder(
            "https://api.github.com/repos/$fullRepo/actions/runs?per_page=1",
            cleanToken
        ).get().build()

        try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext null
                val root = JSONObject(response.body?.string().orEmpty())
                val runs = root.optJSONArray("workflow_runs") ?: return@withContext null
                if (runs.length() == 0) return@withContext null
                val run = runs.optJSONObject(0) ?: return@withContext null
                val conclusion = if (run.isNull("conclusion")) null else run.optString("conclusion")
                WorkflowRunStatus(
                    id = run.optLong("id"),
                    status = run.optString("status", "queued"),
                    conclusion = conclusion,
                    htmlUrl = run.optString("html_url", "https://github.com/$fullRepo/actions")
                )
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Exception) {
            null
        }
    }

    private fun checkRepoExists(client: OkHttpClient, token: String, fullRepo: String): Boolean {
        val req = githubRequestBuilder("https://api.github.com/repos/$fullRepo", token).get().build()
        return client.newCall(req).execute().use { it.isSuccessful }
    }

    private fun createRepo(
        client: OkHttpClient,
        token: String,
        repoName: String,
        description: String
    ): String? {
        val payload = JSONObject().apply {
            put("name", repoName)
            put("description", description)
            put("private", false)
            put("auto_init", true)
        }
        val req = githubRequestBuilder("https://api.github.com/user/repos", token)
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()
        return client.newCall(req).execute().use { response ->
            if (response.isSuccessful) {
                JSONObject(response.body?.string().orEmpty()).optString("html_url").ifBlank { null }
            } else {
                null
            }
        }
    }

    private fun putRepoFile(
        client: OkHttpClient,
        token: String,
        fullRepo: String,
        file: GeneratedFileSpec,
        commitMessage: String
    ): Boolean {
        val encodedPath = file.path.trim().removePrefix("/")
        val url = "https://api.github.com/repos/$fullRepo/contents/$encodedPath"

        val existingSha = try {
            val getReq = githubRequestBuilder(url, token).get().build()
            client.newCall(getReq).execute().use { resp ->
                if (resp.isSuccessful) {
                    JSONObject(resp.body?.string().orEmpty()).optString("sha").ifBlank { null }
                } else {
                    null
                }
            }
        } catch (_: Exception) {
            null
        }

        val base64Content = Base64.encodeToString(
            file.content.toByteArray(StandardCharsets.UTF_8),
            Base64.NO_WRAP
        )

        val payload = JSONObject().apply {
            put("message", commitMessage)
            put("content", base64Content)
            if (existingSha != null) {
                put("sha", existingSha)
            }
        }

        val putReq = githubRequestBuilder(url, token)
            .put(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()
        return client.newCall(putReq).execute().use { it.isSuccessful }
    }

    private fun githubRequestBuilder(url: String, token: String): Request.Builder {
        return Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $token")
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .header("User-Agent", "VortexStudio-Android")
    }

    private fun extractJsonObject(raw: String): String {
        val trimmed = raw.trim()
            .removePrefix("```json")
            .removePrefix("```JSON")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val start = trimmed.indexOf('{')
        val end = trimmed.lastIndexOf('}')
        if (start < 0 || end <= start) {
            throw IllegalStateException("Response did not contain a valid JSON object.")
        }
        return trimmed.substring(start, end + 1)
    }

    companion object {
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
