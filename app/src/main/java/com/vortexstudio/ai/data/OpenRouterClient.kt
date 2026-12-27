package com.vortexstudio.ai.data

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
import java.io.InterruptedIOException
import java.net.SocketTimeoutException
import java.util.concurrent.TimeUnit

sealed class OpenRouterResult {
    data class Success(
        val modelUsed: String,
        val content: String,
        val latencyMs: Long
    ) : OpenRouterResult()

    data class Failure(
        val code: Int,
        val message: String,
        val modelAttempted: String,
        val isTimeout: Boolean = false
    ) : OpenRouterResult()
}

class OpenRouterClient(
    private val baseClient: OkHttpClient = OkHttpClient.Builder()
        .retryOnConnectionFailure(false)
        .build()
) {

    private fun clientForTimeout(timeoutSeconds: Long): OkHttpClient {
        val safeTimeout = timeoutSeconds.coerceAtLeast(10L)
        return baseClient.newBuilder()
            .connectTimeout(minOf(safeTimeout, 60L), TimeUnit.SECONDS)
            .readTimeout(safeTimeout, TimeUnit.SECONDS)
            .writeTimeout(safeTimeout, TimeUnit.SECONDS)
            .callTimeout(safeTimeout + 30L, TimeUnit.SECONDS)
            .retryOnConnectionFailure(false)
            .build()
    }

    suspend fun generateCompletion(
        modelId: String,
        prompt: String,
        systemPrompt: String = "",
        apiKey: String,
        timeoutSeconds: Long = DEFAULT_TIMEOUT_SECONDS,
        maxTokens: Int? = null
    ): OpenRouterResult = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        val cleanModel = modelId.trim()
        val cleanPrompt = prompt.trim()
        val cleanSystem = systemPrompt.trim()

        if (cleanKey.isBlank()) {
            return@withContext OpenRouterResult.Failure(
                code = 401,
                message = "HTTP 401 Unauthorized: OpenRouter API key is empty. Configure it in Settings.",
                modelAttempted = cleanModel
            )
        }
        if (cleanModel.isBlank()) {
            return@withContext OpenRouterResult.Failure(
                code = 400,
                message = "HTTP 400 Bad Request: Model ID is empty.",
                modelAttempted = cleanModel
            )
        }
        if (cleanPrompt.isBlank()) {
            return@withContext OpenRouterResult.Failure(
                code = 400,
                message = "HTTP 400 Bad Request: Prompt cannot be empty.",
                modelAttempted = cleanModel
            )
        }

        val messages = JSONArray().apply {
            if (cleanSystem.isNotEmpty()) {
                put(
                    JSONObject().apply {
                        put("role", "system")
                        put("content", cleanSystem)
                    }
                )
            }
            put(
                JSONObject().apply {
                    put("role", "user")
                    put("content", cleanPrompt)
                }
            )
        }

        val payload = JSONObject().apply {
            put("model", cleanModel)
            put("messages", messages)
            if (maxTokens != null && maxTokens > 0) {
                put("max_tokens", maxTokens)
            }
        }

        val request = Request.Builder()
            .url(OPENROUTER_CHAT_COMPLETIONS_URL)
            .addHeader("Authorization", "Bearer $cleanKey")
            .addHeader("Content-Type", "application/json")
            .addHeader("HTTP-Referer", HTTP_REFERER)
            .addHeader("X-Title", APP_TITLE)
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()

        val client = clientForTimeout(timeoutSeconds)
        val startTime = System.currentTimeMillis()

        try {
            client.newCall(request).execute().use { response ->
                val latencyMs = System.currentTimeMillis() - startTime
                val bodyString = response.body?.string().orEmpty()

                if (!response.isSuccessful) {
                    return@withContext OpenRouterResult.Failure(
                        code = response.code,
                        message = formatHttpError(response.code, response.message, bodyString, cleanModel),
                        modelAttempted = cleanModel
                    )
                }

                if (bodyString.isBlank()) {
                    return@withContext OpenRouterResult.Failure(
                        code = 502,
                        message = "HTTP 502 Bad Gateway: OpenRouter returned an empty response body for '$cleanModel'.",
                        modelAttempted = cleanModel
                    )
                }

                val json = try {
                    JSONObject(bodyString)
                } catch (e: Exception) {
                    return@withContext OpenRouterResult.Failure(
                        code = 502,
                        message = "HTTP 502 Bad Gateway: Failed to parse OpenRouter JSON response: ${e.message ?: "invalid JSON"}",
                        modelAttempted = cleanModel
                    )
                }

                val embeddedError = json.optJSONObject("error")
                if (embeddedError != null) {
                    val errCode = embeddedError.optInt("code", 502).takeIf { it > 0 } ?: 502
                    val errMsg = embeddedError.optString("message").ifBlank { "Unknown OpenRouter provider error." }
                    return@withContext OpenRouterResult.Failure(
                        code = errCode,
                        message = formatHttpError(errCode, "", bodyString, cleanModel, fallbackDetail = errMsg),
                        modelAttempted = cleanModel
                    )
                }

                val assistantText = extractAssistantText(json)
                if (assistantText.isNullOrBlank()) {
                    return@withContext OpenRouterResult.Failure(
                        code = 502,
                        message = "HTTP 502 Bad Gateway: Model '$cleanModel' returned no assistant text content.",
                        modelAttempted = cleanModel
                    )
                }

                val resolvedModel = json.optString("model").takeIf { it.isNotBlank() } ?: cleanModel
                OpenRouterResult.Success(
                    modelUsed = resolvedModel,
                    content = assistantText,
                    latencyMs = latencyMs
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: SocketTimeoutException) {
            OpenRouterResult.Failure(
                code = 408,
                message = "HTTP 408 Request Timeout: Timed out after ${timeoutSeconds}s waiting for OpenRouter ($cleanModel).",
                modelAttempted = cleanModel,
                isTimeout = true
            )
        } catch (_: InterruptedIOException) {
            OpenRouterResult.Failure(
                code = 408,
                message = "HTTP 408 Request Timeout: Request interrupted or timed out after ${timeoutSeconds}s ($cleanModel).",
                modelAttempted = cleanModel,
                isTimeout = true
            )
        } catch (e: IOException) {
            OpenRouterResult.Failure(
                code = -1,
                message = "Network error connecting to OpenRouter: ${e.message ?: "I/O failure"}",
                modelAttempted = cleanModel
            )
        } catch (e: Exception) {
            OpenRouterResult.Failure(
                code = -1,
                message = "Unexpected OpenRouter client error: ${e.message ?: e::class.simpleName}",
                modelAttempted = cleanModel
            )
        }
    }

    suspend fun testConnection(
        apiKey: String,
        modelId: String
    ): OpenRouterResult {
        return generateCompletion(
            modelId = modelId,
            prompt = "Reply with OK.",
            systemPrompt = "Respond concisely.",
            apiKey = apiKey,
            timeoutSeconds = 20L,
            maxTokens = 8
        )
    }

    private fun extractAssistantText(root: JSONObject): String? {
        val choices = root.optJSONArray("choices") ?: return null
        if (choices.length() == 0) return null
        val firstChoice = choices.optJSONObject(0) ?: return null
        val message = firstChoice.optJSONObject("message") ?: return null

        val rawContent = message.opt("content")
        val parsedContent = when (rawContent) {
            is String -> rawContent
            is JSONArray -> buildString {
                for (i in 0 until rawContent.length()) {
                    val part = rawContent.opt(i)
                    when (part) {
                        is String -> append(part)
                        is JSONObject -> {
                            val text = part.optString("text")
                            if (text.isNotEmpty()) append(text)
                        }
                    }
                }
            }
            else -> null
        }

        if (!parsedContent.isNullOrBlank()) {
            return parsedContent
        }
        val deltaText = firstChoice.optJSONObject("delta")?.optString("content")
        return deltaText?.takeIf { it.isNotBlank() }
    }

    private fun formatHttpError(
        statusCode: Int,
        statusMessage: String,
        bodyString: String,
        modelId: String,
        fallbackDetail: String = ""
    ): String {
        val parsedDetail = parseErrorDetail(bodyString).ifBlank { fallbackDetail }.ifBlank { statusMessage }
        val detailSuffix = if (parsedDetail.isNotBlank()) " — $parsedDetail" else ""

        return when (statusCode) {
            400 -> "HTTP 400 Bad Request$detailSuffix"
            401 -> "HTTP 401 Unauthorized: Invalid or missing OpenRouter API key$detailSuffix"
            402 -> "HTTP 402 Payment Required: Insufficient OpenRouter credits$detailSuffix"
            403 -> "HTTP 403 Forbidden: Access denied for OpenRouter request$detailSuffix"
            404 -> "HTTP 404 Not Found: Model '$modelId' was not found or is unavailable$detailSuffix"
            408 -> "HTTP 408 Request Timeout: OpenRouter timed out$detailSuffix"
            429 -> "HTTP 429 Rate Limit Exceeded: Too many requests or quota exhausted$detailSuffix"
            500 -> "HTTP 500 Internal Server Error: OpenRouter server failure$detailSuffix"
            502 -> "HTTP 502 Bad Gateway: Upstream provider returned an error$detailSuffix"
            503 -> "HTTP 503 Service Unavailable: Model '$modelId' or upstream provider is temporarily unavailable$detailSuffix"
            504 -> "HTTP 504 Gateway Timeout: Upstream provider timed out$detailSuffix"
            else -> "HTTP $statusCode$detailSuffix"
        }
    }

    private fun parseErrorDetail(bodyString: String): String {
        if (bodyString.isBlank()) return ""
        return try {
            val root = JSONObject(bodyString)
            val errorObj = root.optJSONObject("error")
            if (errorObj != null) {
                val msg = errorObj.optString("message").trim()
                val metadata = errorObj.optJSONObject("metadata")
                val raw = metadata?.optString("raw")?.trim().orEmpty()
                val provider = metadata?.optString("provider_name")?.trim().orEmpty()
                buildString {
                    if (msg.isNotEmpty()) append(msg)
                    if (provider.isNotEmpty()) {
                        if (isNotEmpty()) append(" ")
                        append("[provider: $provider]")
                    }
                    if (raw.isNotEmpty() && !msg.contains(raw, ignoreCase = true)) {
                        if (isNotEmpty()) append(" ")
                        append("($raw)")
                    }
                }.trim()
            } else {
                root.optString("message").trim()
            }
        } catch (_: Exception) {
            bodyString.take(300).trim()
        }
    }

    companion object {
        const val OPENROUTER_CHAT_COMPLETIONS_URL = "https://openrouter.ai/api/v1/chat/completions"
        const val HTTP_REFERER = "https://vortex.studio"
        const val APP_TITLE = "Vortex Studio"
        const val DEFAULT_TIMEOUT_SECONDS = 180L
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
