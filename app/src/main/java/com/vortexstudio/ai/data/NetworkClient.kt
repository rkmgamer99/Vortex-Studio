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
                    val login = try { JSONObject(bodyStr).optString("login") } catch (_: Exception) { null }
                    PingResult(true, response.code, "Authenticated as @$login", latency, login)
                } else {
                    val errorMsg = try {
                        JSONObject(bodyStr).optString("message").takeIf { it.isNotBlank() } ?: "HTTP ${response.code}"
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

    suspend fun createOrUpdateRepoAndPushFiles(
        githubToken: String,
        owner: String,
        repoName: String,
        files: List<GeneratedFileSpec>,
        commitMessage: String
    ): GitHubPushResult = withContext(Dispatchers.IO) {
        val cleanToken = githubToken.trim()
        val cleanRepo = repoName.trim().replace(" ", "-")
        val cleanOwner = owner.trim().removePrefix("@")

        val client = clientForTimeout(60L)

        val repoCheckRequest = githubRequestBuilder("https://api.github.com/repos/$cleanOwner/$cleanRepo", cleanToken)
            .get()
            .build()

        var repoExists = false
        var defaultBranch = "main"
        var htmlUrl = "https://github.com/$cleanOwner/$cleanRepo"

        try {
            client.newCall(repoCheckRequest).execute().use { response ->
                if (response.isSuccessful) {
                    repoExists = true
                    val body = JSONObject(response.body?.string().orEmpty())
                    defaultBranch = body.optString("default_branch", "main")
                    htmlUrl = body.optString("html_url", htmlUrl)
                }
            }
        } catch (e: Exception) {
            // fallback
        }

        if (!repoExists) {
            val createRepoBody = JSONObject().apply {
                put("name", cleanRepo)
                put("description", "Generated with Vortex Studio AI Engine")
                put("private", false)
                put("auto_init", true)
            }
            val createRequest = githubRequestBuilder("https://api.github.com/user/repos", cleanToken)
                .post(createRepoBody.toString().toRequestBody(JSON_MEDIA_TYPE))
                .build()

            try {
                client.newCall(createRequest).execute().use { response ->
                    if (!response.isSuccessful && response.code != 422) {
                        return@withContext GitHubPushResult(false, "Failed to create repo: HTTP ${response.code}", "$cleanOwner/$cleanRepo")
                    }
                }
            } catch (e: Exception) {
                return@withContext GitHubPushResult(false, "Failed to create repo: ${e.message}", "$cleanOwner/$cleanRepo")
            }
        }

        var committedCount = 0
        for (file in files) {
            val pathClean = file.path.trim().removePrefix("/")
            val getFileUrl = "https://api.github.com/repos/$cleanOwner/$cleanRepo/contents/$pathClean"
            var sha: String? = null

            try {
                val getFileRequest = githubRequestBuilder(getFileUrl, cleanToken).get().build()
                client.newCall(getFileRequest).execute().use { res ->
                    if (res.isSuccessful) {
                        val obj = JSONObject(res.body?.string().orEmpty())
                        sha = obj.optString("sha").takeIf { it.isNotBlank() }
                    }
                }
            } catch (_: Exception) {}

            val base64Content = Base64.encodeToString(file.content.toByteArray(StandardCharsets.UTF_8), Base64.NO_WRAP)
            val putFileBody = JSONObject().apply {
                put("message", commitMessage)
                put("content", base64Content)
                sha?.let { put("sha", it) }
            }

            val putRequest = githubRequestBuilder(getFileUrl, cleanToken)
                .put(putFileBody.toString().toRequestBody(JSON_MEDIA_TYPE))
                .build()

            try {
                client.newCall(putRequest).execute().use { putRes ->
                    if (putRes.isSuccessful || putRes.code == 201 || putRes.code == 200) {
                        committedCount++
                    }
                }
            } catch (_: Exception) {}
        }

        GitHubPushResult(
            ok = true,
            message = "Pushed $committedCount files to $cleanOwner/$cleanRepo",
            repoFullName = "$cleanOwner/$cleanRepo",
            filesCommitted = committedCount,
            htmlUrl = htmlUrl
        )
    }

    fun parsePlan(jsonString: String): ParsedBuildPlan {
        val clean = jsonString.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        return try {
            val root = JSONObject(clean)
            val summary = root.optString("summary", "Project Plan Generated")
            val filesArr = root.optJSONArray("files") ?: JSONArray()
            val files = mutableListOf<GeneratedFileSpec>()
            for (i in 0 until filesArr.length()) {
                val fObj = filesArr.getJSONObject(i)
                files.add(
                    GeneratedFileSpec(
                        path = fObj.getString("path"),
                        content = fObj.getString("content")
                    )
                )
            }
            ParsedBuildPlan(summary, files)
        } catch (_: Exception) {
            ParsedBuildPlan("Raw AI Output", listOf(GeneratedFileSpec("README.md", jsonString)))
        }
    }

    private fun githubRequestBuilder(url: String, token: String): Request.Builder {
        return Request.Builder()
            .url(url)
            .addHeader("Authorization", "Bearer $token")
            .addHeader("Accept", "application/vnd.github+json")
            .addHeader("X-GitHub-Api-Version", "2022-11-28")
            .addHeader("User-Agent", "VortexStudio-Mobile")
    }

    companion object {
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
