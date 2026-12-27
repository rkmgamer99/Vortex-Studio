package com.vortexstudio.ai.data

import com.vortexstudio.ai.model.BuildMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

data class PingResult(
    val ok: Boolean,
    val statusCode: Int,
    val message: String,
    val latencyMs: Long,
    val githubLogin: String? = null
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
        onAttemptStart: (model: String, timeoutSeconds: Long, attemptIndex: Int, total: Int) -> Unit = { _, _, _, _ -> },
        onModelSwitch: (fromModel: String, toModel: String, reason: String) -> Unit = { _, _, _ -> }
    ): ApiResult {
        return geminiClient.generateWithFallback(
            apiKey = apiKey,
            startingModel = model,
            autoFallbackEnabled = autoFallbackEnabled,
            mode = mode,
            repoName = repoName,
            prompt = prompt,
            isAutoFix = false,
            onAttemptStart = onAttemptStart,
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
        onAttemptStart: (model: String, timeoutSeconds: Long, attemptIndex: Int, total: Int) -> Unit = { _, _, _, _ -> },
        onModelSwitch: (fromModel: String, toModel: String, reason: String) -> Unit = { _, _, _ -> }
    ): ApiResult {
        return geminiClient.generateWithFallback(
            apiKey = apiKey,
            startingModel = model,
            autoFallbackEnabled = autoFallbackEnabled,
            mode = mode,
            repoName = repoName,
            prompt = prompt,
            isAutoFix = true,
            errorContext = errorContext,
            onAttemptStart = onAttemptStart,
            onModelSwitch = onModelSwitch
        )
    }

    suspend fun verifyGeminiKey(apiKey: String, timeoutSeconds: Long = 25L): PingResult =
        withContext(Dispatchers.IO) {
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
                        val errMsg = extractJsonError(raw).ifBlank { "HTTP ${response.code}" }
                        PingResult(false, response.code, errMsg, latency)
                    }
                }
            } catch (e: IOException) {
                PingResult(false, -1, e.message ?: "Network I/O error", System.currentTimeMillis() - start)
            } catch (e: Exception) {
                PingResult(false, -2, e.message ?: "Unexpected error", System.currentTimeMillis() - start)
            }
        }

    suspend fun verifyGitHubToken(token: String, timeoutSeconds: Long = 20L): PingResult =
        withContext(Dispatchers.IO) {
            val start = System.currentTimeMillis()
            val request = Request.Builder()
                .url("https://api.github.com/user")
                .header("Accept", "application/vnd.github+json")
                .header("Authorization", "Bearer $token")
                .header("User-Agent", "VortexStudio-Android")
                .get()
                .build()
            return@withContext try {
                clientForPing(timeoutSeconds).newCall(request).execute().use { response ->
                    val latency = System.currentTimeMillis() - start
                    val raw = response.body?.string().orEmpty()
                    if (response.isSuccessful) {
                        val login = try {
                            JSONObject(raw).optString("login").ifBlank { null }
                        } catch (_: Exception) {
                            null
                        }
                        PingResult(
                            ok = true,
                            statusCode = response.code,
                            message = if (login != null) "Connected as @$login" else "GitHub token verified",
                            latencyMs = latency,
                            githubLogin = login
                        )
                    } else {
                        val errMsg = extractJsonError(raw).ifBlank { "HTTP ${response.code}" }
                        PingResult(false, response.code, errMsg, latency)
                    }
                }
            } catch (e: IOException) {
                PingResult(false, -1, e.message ?: "Network I/O error", System.currentTimeMillis() - start)
            } catch (e: Exception) {
                PingResult(false, -2, e.message ?: "Unexpected error", System.currentTimeMillis() - start)
            }
        }

    private fun extractJsonError(rawJson: String): String {
        return try {
            val obj = JSONObject(rawJson)
            obj.optJSONObject("error")?.optString("message")?.takeIf { it.isNotBlank() }
                ?: obj.optString("message").orEmpty()
        } catch (_: Exception) {
            ""
        }
    }
}
