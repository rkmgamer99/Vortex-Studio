package com.vortexstudio.ai.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

sealed class ApiResult {
    data class Success(val modelUsed: String, val content: String, val latencyMs: Long) : ApiResult()
    data class Failure(val code: Int, val message: String, val modelAttempted: String) : ApiResult()
}

data class PingResult(
    val ok: Boolean,
    val statusCode: Int,
    val message: String,
    val latencyMs: Long
)

class NetworkClient {

    private val baseClient: OkHttpClient = OkHttpClient.Builder()
        .retryOnConnectionFailure(true)
        .build()

    private fun clientForTimeout(timeoutSeconds: Long): OkHttpClient {
        return baseClient.newBuilder()
            .connectTimeout(timeoutSeconds.coerceAtMost(30L), TimeUnit.SECONDS)
            .readTimeout(timeoutSeconds, TimeUnit.SECONDS)
            .writeTimeout(timeoutSeconds, TimeUnit.SECONDS)
            .callTimeout(timeoutSeconds + 10L, TimeUnit.SECONDS)
            .build()
    }

    suspend fun generateBuildPlan(
        apiKey: String,
        model: String,
        repoName: String,
        modeLabel: String,
        targetTag: String,
        prompt: String,
        timeoutSeconds: Long
    ): ApiResult = withContext(Dispatchers.IO) {
        val start = System.currentTimeMillis()
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$apiKey"

        val instructionText = buildString {
            append("You are Vortex Studio autonomous build architect. ")
            append("Produce a concise, actionable architecture and CI build plan (max 10 bullet points).\n")
            append("Repository: ").append(repoName).append("\n")
            append("Mode: ").append(modeLabel).append(" (").append(targetTag).append(")\n")
            append("User Build Prompt: ").append(prompt)
        }

        val bodyJson = JSONObject().apply {
            put(
                "contents",
                JSONArray().put(
                    JSONObject().put(
                        "parts",
                        JSONArray().put(JSONObject().put("text", instructionText))
                    )
                )
            )
            put(
                "generationConfig",
                JSONObject()
                    .put("temperature", 0.35)
                    .put("maxOutputTokens", 512)
            )
        }

        val request = Request.Builder()
            .url(url)
            .post(bodyJson.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        return@withContext try {
            clientForTimeout(timeoutSeconds).newCall(request).execute().use { response ->
                val latency = System.currentTimeMillis() - start
                val rawBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val apiMsg = extractErrorMessage(rawBody).ifBlank { "HTTP ${response.code}" }
                    ApiResult.Failure(response.code, apiMsg, model)
                } else {
                    val text = extractGeminiText(rawBody)
                    if (text.isBlank()) {
                        ApiResult.Failure(response.code, "Empty response body from Gemini", model)
                    } else {
                        ApiResult.Success(model, text.trim(), latency)
                    }
                }
            }
        } catch (e: IOException) {
            ApiResult.Failure(-1, e.message ?: "Network I/O error", model)
        } catch (e: Exception) {
            ApiResult.Failure(-2, e.message ?: "Unexpected JSON/client error", model)
        }
    }

    suspend fun verifyGeminiKey(apiKey: String, timeoutSeconds: Long = 20L): PingResult =
        withContext(Dispatchers.IO) {
            val start = System.currentTimeMillis()
            val url = "https://generativelanguage.googleapis.com/v1beta/models?key=$apiKey"
            val request = Request.Builder().url(url).get().build()
            return@withContext try {
                clientForTimeout(timeoutSeconds).newCall(request).execute().use { response ->
                    val latency = System.currentTimeMillis() - start
                    val rawBody = response.body?.string().orEmpty()
                    if (response.isSuccessful) {
                        PingResult(true, response.code, "Gemini API reachable & key authorized", latency)
                    } else {
                        val err = extractErrorMessage(rawBody).ifBlank { "HTTP ${response.code}" }
                        PingResult(false, response.code, err, latency)
                    }
                }
            } catch (e: IOException) {
                PingResult(false, -1, e.message ?: "Network I/O error", System.currentTimeMillis() - start)
            } catch (e: Exception) {
                PingResult(false, -2, e.message ?: "Client error", System.currentTimeMillis() - start)
            }
        }

    suspend fun verifyGitHubToken(token: String, timeoutSeconds: Long = 20L): PingResult =
        withContext(Dispatchers.IO) {
            val start = System.currentTimeMillis()
            val request = Request.Builder()
                .url("https://api.github.com/user")
                .header("Authorization", "Bearer $token")
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "Vortex-Studio-Android")
                .get()
                .build()
            return@withContext try {
                clientForTimeout(timeoutSeconds).newCall(request).execute().use { response ->
                    val latency = System.currentTimeMillis() - start
                    val rawBody = response.body?.string().orEmpty()
                    if (response.isSuccessful) {
                        val login = try {
                            JSONObject(rawBody).optString("login", "authenticated")
                        } catch (_: Exception) {
                            "authenticated"
                        }
                        PingResult(true, response.code, "Authenticated as @$login", latency)
                    } else {
                        val err = try {
                            JSONObject(rawBody).optString("message", "HTTP ${response.code}")
                        } catch (_: Exception) {
                            "HTTP ${response.code}"
                        }
                        PingResult(false, response.code, err, latency)
                    }
                }
            } catch (e: IOException) {
                PingResult(false, -1, e.message ?: "Network I/O error", System.currentTimeMillis() - start)
            } catch (e: Exception) {
                PingResult(false, -2, e.message ?: "Client error", System.currentTimeMillis() - start)
            }
        }

    private fun extractGeminiText(rawBody: String): String {
        return try {
            val root = JSONObject(rawBody)
            val candidates = root.optJSONArray("candidates") ?: return ""
            if (candidates.length() == 0) return ""
            val content = candidates.optJSONObject(0)?.optJSONObject("content") ?: return ""
            val parts = content.optJSONArray("parts") ?: return ""
            buildString {
                for (i in 0 until parts.length()) {
                    val partText = parts.optJSONObject(i)?.optString("text", "").orEmpty()
                    if (partText.isNotBlank()) {
                        if (isNotEmpty()) append("\n")
                        append(partText)
                    }
                }
            }
        } catch (_: Exception) {
            ""
        }
    }

    private fun extractErrorMessage(rawBody: String): String {
        return try {
            val root = JSONObject(rawBody)
            root.optJSONObject("error")?.optString("message", "").orEmpty()
        } catch (_: Exception) {
            ""
        }
    }
}
