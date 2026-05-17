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

    var totalTokensUsed: Long = 0
        private set

    fun sendMessage(
        userMessage: String,
        systemPrompt: String,
        tools: List<JsonObject> = emptyList(),
        model: ModelTier = ModelTier.FLASH,
        onResponse: (ClaudeResponse) -> Unit,
        onError: (String) -> Unit
    ) {
        if (!config.hasApiKey()) {
            onError("Clé API non configurée. Appuie sur K pour ouvrir les paramètres.")
            return
        }

        scope.launch {
            try {
                val response = callGeminiApi(userMessage, systemPrompt, tools, model)
                withContext(Dispatchers.Default) {
                    onResponse(response)
                }
            } catch (e: Exception) {
                ClaudeCompanionMod.logger.error("API call failed", e)
                withContext(Dispatchers.Default) {
                    onError("Erreur API : ${e.message}")
                }
            }
        }
    }

    private suspend fun callGeminiApi(
        userMessage: String,
        systemPrompt: String,
        tools: List<JsonObject>,
        model: ModelTier
    ): ClaudeResponse {
        val apiUrl = "https://generativelanguage.googleapis.com/v1beta/models/${model.modelId}:generateContent?key=${config.apiKey}"

        val requestBody = buildJsonObject {
            // System instruction
            putJsonObject("system_instruction") {
                putJsonArray("parts") {
                    addJsonObject { put("text", systemPrompt) }
                }
            }

            // User message
            putJsonArray("contents") {
                addJsonObject {
                    put("role", "user")
                    putJsonArray("parts") {
                        addJsonObject { put("text", userMessage) }
                    }
                }
            }

            // Tools (convert from Claude format to Gemini format)
            if (tools.isNotEmpty()) {
                putJsonArray("tools") {
                    addJsonObject {
                        putJsonArray("function_declarations") {
                            for (tool in tools) {
                                addJsonObject {
                                    put("name", tool["name"]?.jsonPrimitive?.content ?: "")
                                    put("description", tool["description"]?.jsonPrimitive?.content ?: "")
                                    val inputSchema = tool["input_schema"]?.jsonObject
                                    if (inputSchema != null) {
                                        put("parameters", inputSchema)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Generation config
            putJsonObject("generation_config") {
                put("max_output_tokens", 1024)
                put("temperature", 0.7)
            }
        }

        val request = Request.Builder()
            .url(apiUrl)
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
                        val body = resp.body?.string() ?: ""
                        if (!resp.isSuccessful) {
                            continuation.resumeWith(
                                Result.failure(Exception("API returned ${resp.code}: $body"))
                            )
                            return
                        }

                        val parsed = json.parseToJsonElement(body).jsonObject
                        val result = parseGeminiResponse(parsed)
                        totalTokensUsed += result.inputTokens + result.outputTokens
                        continuation.resumeWith(Result.success(result))
                    }
                }
            })
        }
    }

    private fun parseGeminiResponse(json: JsonObject): ClaudeResponse {
        val candidates = json["candidates"]?.jsonArray
        val textBlocks = mutableListOf<String>()
        val toolCalls = mutableListOf<ToolCall>()

        if (candidates != null && candidates.isNotEmpty()) {
            val content = candidates[0].jsonObject["content"]?.jsonObject
            val parts = content?.get("parts")?.jsonArray

            if (parts != null) {
                for (part in parts) {
                    val obj = part.jsonObject

                    // Text response
                    val text = obj["text"]?.jsonPrimitive?.contentOrNull
                    if (text != null) {
                        textBlocks.add(text)
                    }

                    // Function call
                    val functionCall = obj["functionCall"]?.jsonObject
                    if (functionCall != null) {
                        val name = functionCall["name"]?.jsonPrimitive?.content ?: ""
                        val args = functionCall["args"]?.jsonObject ?: JsonObject(emptyMap())
                        toolCalls.add(ToolCall(id = name, name = name, input = args))
                    }
                }
            }
        }

        // Token usage
        val usageMetadata = json["usageMetadata"]?.jsonObject
        val inputTokens = usageMetadata?.get("promptTokenCount")?.jsonPrimitive?.longOrNull ?: 0
        val outputTokens = usageMetadata?.get("candidatesTokenCount")?.jsonPrimitive?.longOrNull ?: 0

        return ClaudeResponse(
            text = textBlocks.joinToString("\n"),
            toolCalls = toolCalls,
            inputTokens = inputTokens,
            outputTokens = outputTokens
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
    FLASH("gemini-2.0-flash"),
    PRO("gemini-2.5-pro-preview-05-06"),
    FLASH_LITE("gemini-2.0-flash-lite")
}
