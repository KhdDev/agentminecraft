package com.music.claude.api

import com.music.claude.ClaudeCompanionMod
import kotlinx.serialization.json.*
import net.minecraft.server.network.ServerPlayerEntity

/**
 * Public API for other mods to register custom tools for Claude.
 *
 * Usage from another mod:
 * ```kotlin
 * CompanionApi.registerTool(
 *     name = "create_conveyor",
 *     description = "Place a Create mod conveyor belt",
 *     parameters = mapOf("length" to "integer", "direction" to "string"),
 *     handler = { player, input -> "Placed conveyor of length ${input["length"]}" }
 * )
 * ```
 */
object CompanionApi {

    data class CustomTool(
        val name: String,
        val description: String,
        val parameters: Map<String, ToolParameter>,
        val required: List<String>,
        val handler: (ServerPlayerEntity, Map<String, Any?>) -> String
    )

    data class ToolParameter(
        val type: String, // "string", "integer", "boolean", "number"
        val description: String = "",
        val enum: List<String>? = null
    )

    private val customTools = mutableMapOf<String, CustomTool>()

    /**
     * Register a custom tool that Claude can use.
     */
    fun registerTool(
        name: String,
        description: String,
        parameters: Map<String, ToolParameter> = emptyMap(),
        required: List<String> = emptyList(),
        handler: (ServerPlayerEntity, Map<String, Any?>) -> String
    ) {
        customTools[name] = CustomTool(name, description, parameters, required, handler)
        ClaudeCompanionMod.logger.info("Registered custom tool: $name")
    }

    /**
     * Unregister a custom tool.
     */
    fun unregisterTool(name: String) {
        customTools.remove(name)
    }

    /**
     * Get all registered custom tools as JSON definitions for Claude API.
     */
    fun getToolDefinitions(): List<JsonObject> {
        return customTools.values.map { tool ->
            buildJsonObject {
                put("name", tool.name)
                put("description", tool.description)
                putJsonObject("input_schema") {
                    put("type", "object")
                    putJsonObject("properties") {
                        for ((paramName, param) in tool.parameters) {
                            putJsonObject(paramName) {
                                put("type", param.type)
                                if (param.description.isNotEmpty()) put("description", param.description)
                                if (param.enum != null) {
                                    putJsonArray("enum") { param.enum.forEach { add(JsonPrimitive(it)) } }
                                }
                            }
                        }
                    }
                    putJsonArray("required") { tool.required.forEach { add(JsonPrimitive(it)) } }
                }
            }
        }
    }

    /**
     * Execute a custom tool call.
     */
    fun executeTool(name: String, player: ServerPlayerEntity, input: Map<String, Any?>): String {
        val tool = customTools[name] ?: return "Unknown custom tool: $name"
        return try {
            tool.handler(player, input)
        } catch (e: Exception) {
            "Tool '$name' failed: ${e.message}"
        }
    }

    /**
     * Check if a tool name belongs to the public API.
     */
    fun isCustomTool(name: String): Boolean = name in customTools

    /**
     * Get list of registered custom tool names.
     */
    fun getRegisteredToolNames(): List<String> = customTools.keys.toList()

    /**
     * Send a message to Claude programmatically from another mod.
     */
    fun sendMessage(
        player: ServerPlayerEntity,
        message: String,
        onResponse: (String) -> Unit,
        onError: (String) -> Unit = {}
    ) {
        ClaudeCompanionMod.apiClient.sendMessage(
            userMessage = message,
            systemPrompt = ClaudeCompanionMod.contextBuilder.buildSystemPrompt(player),
            model = ModelTier.SONNET,
            onResponse = { response -> onResponse(response.text) },
            onError = onError
        )
    }

    /**
     * Get companion state information.
     */
    fun getCompanionState(): Map<String, Any> = mapOf(
        "alive" to ClaudeCompanionMod.companionManager.isAlive(),
        "tokensUsed" to ClaudeCompanionMod.apiClient.totalTokensUsed,
        "workersActive" to ClaudeCompanionMod.workerManager.activeCount(),
        "memoryEntries" to ClaudeCompanionMod.memory.size()
    )
}
