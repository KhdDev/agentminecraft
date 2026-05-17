package com.music.claude.api

import com.music.claude.ClaudeCompanionMod
import com.music.claude.config.ModConfig
import kotlinx.coroutines.*
import kotlinx.serialization.json.*
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException

class ClaudeApiClient(private val config: ModConfig) {

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
        .readTimeout(60, java.util.concurrent.TimeUnit.SECONDS)
        .build()

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val json = Json { ignoreUnknownKeys = true }

    private val API_URL = "https://api.anthropic.com/v1/messages"

    var totalTokensUsed: Long = 0
        private set

    fun sendMessage(
        userMessage: String,
        systemPrompt: String,
        tools: List<JsonObject> = emptyList(),
        model: ModelTier = ModelTier.SONNET,
        onResponse: (ClaudeResponse) -> Unit,
        onError: (String) -> Unit
    ) {
        if (!config.hasApiKey()) {
            onError("API key not configured. Press K to open settings.")
            return
        }

        scope.launch {
            try {
                val response = callApi(userMessage, systemPrompt, tools, model)
                withContext(Dispatchers.Default) {
                    onResponse(response)
                }
            } catch (e: Exception) {
                ClaudeCompanionMod.logger.error("API call failed", e)
                withContext(Dispatchers.Default) {
                    onError("API error: ${e.message}")
                }
            }
        }
    }

    private suspend fun callApi(
        userMessage: String,
        systemPrompt: String,
        tools: List<JsonObject>,
        model: ModelTier
    ): ClaudeResponse {
        val requestBody = buildJsonObject {
            put("model", model.modelId)
            put("max_tokens", 1024)
            put("system", systemPrompt)
            putJsonArray("messages") {
                addJsonObject {
                    put("role", "user")
                    put("content", userMessage)
                }
            }
            if (tools.isNotEmpty()) {
                put("tools", JsonArray(tools))
            }
        }

        val request = Request.Builder()
            .url(API_URL)
            .addHeader("x-api-key", config.apiKey)
            .addHeader("anthropic-version", "2023-06-01")
            .addHeader("content-type", "application/json")
            .post(requestBody.toString().toRequestBody("application/json".toMediaType()))
            .build()

        return suspendCancellableCoroutine { continuation ->
            val call = httpClient.newCall(request)
            continuation.invokeOnCancellation { call.cancel() }

            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    continuation.resumeWith(Result.failure(e))
                }

                override fun onResponse(call: Call, response: Response) {
                    response.use { resp ->
                        if (!resp.isSuccessful) {
                            continuation.resumeWith(
                                Result.failure(Exception("API returned ${resp.code}: ${resp.body?.string()}"))
                            )
                            return
                        }

                        val body = resp.body?.string() ?: ""
                        val parsed = json.parseToJsonElement(body).jsonObject
                        val result = parseResponse(parsed)
                        totalTokensUsed += result.inputTokens + result.outputTokens
                        continuation.resumeWith(Result.success(result))
                    }
                }
            })
        }
    }

    private fun parseResponse(json: JsonObject): ClaudeResponse {
        val content = json["content"]?.jsonArray ?: JsonArray(emptyList())
        val usage = json["usage"]?.jsonObject

        val textBlocks = mutableListOf<String>()
        val toolCalls = mutableListOf<ToolCall>()

        for (block in content) {
            val obj = block.jsonObject
            when (obj["type"]?.jsonPrimitive?.content) {
                "text" -> textBlocks.add(obj["text"]?.jsonPrimitive?.content ?: "")
                "tool_use" -> {
                    toolCalls.add(
                        ToolCall(
                            id = obj["id"]?.jsonPrimitive?.content ?: "",
                            name = obj["name"]?.jsonPrimitive?.content ?: "",
                            input = obj["input"]?.jsonObject ?: JsonObject(emptyMap())
                        )
                    )
                }
            }
        }

        return ClaudeResponse(
            text = textBlocks.joinToString("\n"),
            toolCalls = toolCalls,
            inputTokens = usage?.get("input_tokens")?.jsonPrimitive?.long ?: 0,
            outputTokens = usage?.get("output_tokens")?.jsonPrimitive?.long ?: 0
        )
    }

    fun shutdown() {
        scope.cancel()
        httpClient.dispatcher.executorService.shutdown()
    }
}

data class ClaudeResponse(
    val text: String,
    val toolCalls: List<ToolCall>,
    val inputTokens: Long,
    val outputTokens: Long
)

data class ToolCall(
    val id: String,
    val name: String,
    val input: JsonObject
)

enum class ModelTier(val modelId: String) {
    HAIKU("claude-haiku-4-5-20251001"),
    SONNET("claude-sonnet-4-6-20250514"),
    OPUS("claude-opus-4-6-20250514")
}
