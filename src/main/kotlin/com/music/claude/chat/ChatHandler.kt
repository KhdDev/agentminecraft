package com.music.claude.chat

import com.music.claude.ClaudeCompanionMod
import com.music.claude.action.ActionExecutor
import com.music.claude.api.ClaudeResponse
import com.music.claude.api.ModelTier
import com.music.claude.gui.CompanionHud
import net.fabricmc.fabric.api.message.v1.ServerMessageEvents
import net.minecraft.server.network.ServerPlayerEntity
import net.minecraft.text.Text
import net.minecraft.util.Formatting

class ChatHandler {

    private val PREFIX = "@gemini"
    private val actionExecutor = ActionExecutor()

    fun getActionExecutor(): ActionExecutor = actionExecutor

    fun register() {
        ServerMessageEvents.CHAT_MESSAGE.register { message, player, _ ->
            val content = message.content.string
            if (content.lowercase().startsWith(PREFIX)) {
                val userMessage = content.removePrefix(PREFIX).trim()
                if (userMessage.isNotEmpty()) {
                    handlePlayerMessage(player, userMessage)
                }
            }
        }
    }

    private fun handlePlayerMessage(player: ServerPlayerEntity, message: String) {
        val config = ClaudeCompanionMod.config
        val companionName = config.companionName
        val memory = ClaudeCompanionMod.memory
        val rateLimiter = ClaudeCompanionMod.rateLimiter

        // Rate limiting
        if (!rateLimiter.canRequest()) {
            val wait = rateLimiter.getWaitTimeMs() / 1000
            sendCompanionMessage(player, "Please wait ${wait}s before sending another message.", companionName)
            return
        }

        // Record player message
        memory.addPlayerMessage(message)

        // Record action in long-term memory for play style tracking
        ClaudeCompanionMod.longTermMemory?.recordAction(message)

        // Send "thinking" feedback
        CompanionHud.setState(CompanionHud.CompanionState.THINKING)
        sendCompanionMessage(player, "...", companionName)

        val systemPrompt = ClaudeCompanionMod.contextBuilder.buildSystemPrompt(player)
        val tools = actionExecutor.getToolDefinitions()
        val model = if (config.economicMode) ModelTier.FLASH_LITE else ModelTier.FLASH

        rateLimiter.recordRequest()

        ClaudeCompanionMod.apiClient.sendMessage(
            userMessage = message,
            systemPrompt = systemPrompt,
            tools = tools,
            model = model,
            onResponse = { response ->
                handleResponse(player, response, companionName)
            },
            onError = { error ->
                player.server.execute {
                    sendCompanionMessage(player, "Error: $error", companionName)
                    memory.addEvent("API error: $error")
                    CompanionHud.setState(CompanionHud.CompanionState.IDLE)
                }
            }
        )
    }

    private fun handleResponse(player: ServerPlayerEntity, response: ClaudeResponse, name: String) {
        val memory = ClaudeCompanionMod.memory

        player.server.execute {
            if (response.text.isNotBlank()) {
                sendCompanionMessage(player, response.text, name)
                memory.addCompanionMessage(response.text)
            }

            if (response.toolCalls.isNotEmpty()) {
                CompanionHud.setState(CompanionHud.CompanionState.WORKING)
                for (toolCall in response.toolCalls) {
                    CompanionHud.setTask(toolCall.name)
                    val result = actionExecutor.execute(toolCall, player)
                    memory.addAction(toolCall.name, result)
                }
            }

            CompanionHud.setState(
                if (ClaudeCompanionMod.companionManager.isAlive())
                    CompanionHud.CompanionState.FOLLOWING
                else
                    CompanionHud.CompanionState.IDLE
            )
        }
    }

    private fun sendCompanionMessage(player: ServerPlayerEntity, message: String, name: String) {
        val formatted = Text.literal("[$name] ").formatted(Formatting.GOLD)
            .append(Text.literal(message).formatted(Formatting.WHITE))
        player.sendMessage(formatted, false)
    }
}
