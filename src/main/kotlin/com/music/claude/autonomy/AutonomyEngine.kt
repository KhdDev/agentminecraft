package com.music.claude.autonomy

import com.music.claude.ClaudeCompanionMod
import com.music.claude.api.ModelTier
import com.music.claude.config.AutonomyMode
import com.music.claude.gui.CompanionHud
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents
import net.minecraft.server.network.ServerPlayerEntity

class AutonomyEngine {

    private var tickCounter = 0
    private var isProcessing = false

    // Auto-pilot state
    private var currentMission: String? = null
    private var missionStartTick = 0L

    // Smart initiative cooldown
    private val INITIATIVE_INTERVAL = 600 // 30 seconds
    private val AUTOPILOT_INTERVAL = 200  // 10 seconds

    fun registerTickHandler() {
        ServerTickEvents.END_SERVER_TICK.register { server ->
            val player = server.playerManager.playerList.firstOrNull() ?: return@register
            val config = ClaudeCompanionMod.config

            if (!ClaudeCompanionMod.companionManager.isAlive()) return@register
            if (isProcessing) return@register

            tickCounter++

            when (config.autonomyMode) {
                AutonomyMode.ON_DEMAND -> {} // Do nothing, wait for player input
                AutonomyMode.SMART_INITIATIVE -> {
                    if (tickCounter >= INITIATIVE_INTERVAL) {
                        tickCounter = 0
                        evaluateInitiative(player)
                    }
                }
                AutonomyMode.AUTO_PILOT -> {
                    if (tickCounter >= AUTOPILOT_INTERVAL) {
                        tickCounter = 0
                        tickAutoPilot(player)
                    }
                }
            }
        }
    }

    fun startMission(mission: String) {
        currentMission = mission
        missionStartTick = 0
        ClaudeCompanionMod.memory.addEvent("Mission started: $mission")
    }

    fun stopMission() {
        if (currentMission != null) {
            ClaudeCompanionMod.memory.addEvent("Mission ended: $currentMission")
            currentMission = null
        }
    }

    fun getCurrentMission(): String? = currentMission

    private fun evaluateInitiative(player: ServerPlayerEntity) {
        isProcessing = true
        CompanionHud.setState(CompanionHud.CompanionState.THINKING)

        val context = buildInitiativeContext(player)

        ClaudeCompanionMod.apiClient.sendMessage(
            userMessage = context,
            systemPrompt = buildInitiativeSystemPrompt(player),
            tools = emptyList(),
            model = if (ClaudeCompanionMod.config.economicMode) ModelTier.FLASH_LITE else ModelTier.FLASH_LITE,
            onResponse = { response ->
                player.server.execute {
                    if (response.text.isNotBlank() && !response.text.contains("NOTHING")) {
                        sendCompanionMessage(player, response.text)
                        ClaudeCompanionMod.memory.addCompanionMessage("[Initiative] ${response.text}")
                    }
                    CompanionHud.setState(CompanionHud.CompanionState.FOLLOWING)
                    isProcessing = false
                }
            },
            onError = {
                isProcessing = false
                CompanionHud.setState(CompanionHud.CompanionState.FOLLOWING)
            }
        )
    }

    private fun tickAutoPilot(player: ServerPlayerEntity) {
        val mission = currentMission ?: return
        isProcessing = true
        CompanionHud.setState(CompanionHud.CompanionState.WORKING)
        CompanionHud.setTask(mission)

        val actionExecutor = ClaudeCompanionMod.chatHandler.getActionExecutor()

        ClaudeCompanionMod.apiClient.sendMessage(
            userMessage = "Continue the mission: $mission. What should I do next?",
            systemPrompt = buildAutoPilotSystemPrompt(player, mission),
            tools = actionExecutor.getToolDefinitions(),
            model = if (ClaudeCompanionMod.config.economicMode) ModelTier.FLASH_LITE else ModelTier.FLASH,
            onResponse = { response ->
                player.server.execute {
                    if (response.text.isNotBlank()) {
                        sendCompanionMessage(player, response.text)
                        ClaudeCompanionMod.memory.addCompanionMessage(response.text)
                    }
                    for (toolCall in response.toolCalls) {
                        val result = actionExecutor.execute(toolCall, player)
                        ClaudeCompanionMod.memory.addAction(toolCall.name, result)
                    }
                    isProcessing = false
                }
            },
            onError = {
                isProcessing = false
                CompanionHud.setState(CompanionHud.CompanionState.IDLE)
            }
        )
    }

    private fun buildInitiativeContext(player: ServerPlayerEntity): String {
        val health = player.health
        val hunger = player.hungerManager.foodLevel
        val time = player.world.timeOfDay % 24000
        val isNight = time in 13000..23000

        return buildString {
            append("Current situation check:\n")
            append("- Player health: $health/20\n")
            append("- Player hunger: $hunger/20\n")
            append("- Time: $time ${if (isNight) "(NIGHT)" else "(day)"}\n")
            append("- My inventory: ${ClaudeCompanionMod.companionInventory.getContentsSummary()}\n")
            append("- Workers: ${ClaudeCompanionMod.workerManager.getStatusSummary()}\n")
            append("\nShould I suggest or do something? If nothing is needed, reply with NOTHING.")
        }
    }

    private fun buildInitiativeSystemPrompt(player: ServerPlayerEntity): String {
        return """
            You are ${ClaudeCompanionMod.config.companionName}, a Minecraft companion in Smart Initiative mode.
            You should ONLY speak up if something important needs attention:
            - Player health is low and needs healing
            - It's becoming night and there's no shelter
            - You notice something useful nearby
            - A worker finished a task

            Keep suggestions SHORT (1 sentence). If nothing needs attention, respond with exactly "NOTHING".
            Do NOT be annoying or overly chatty. Only speak when it truly matters.
            Speak in the same language the player has been using.

            Recent history:
            ${ClaudeCompanionMod.memory.toContextString()}
        """.trimIndent()
    }

    private fun buildAutoPilotSystemPrompt(player: ServerPlayerEntity, mission: String): String {
        val pos = player.blockPos
        return """
            You are ${ClaudeCompanionMod.config.companionName}, a Minecraft companion in Auto-Pilot mode.
            You are executing the mission: "$mission"

            Current state:
            - Player position: x=${pos.x}, y=${pos.y}, z=${pos.z}
            - Player health: ${player.health}/20
            - Your inventory: ${ClaudeCompanionMod.companionInventory.getContentsSummary()}
            - Workers: ${ClaudeCompanionMod.workerManager.getStatusSummary()}

            Use tools to make progress on the mission. Report briefly what you did.
            If the mission seems complete, say "Mission complete!" in your response.
            Speak in the same language the player has been using.

            Recent history:
            ${ClaudeCompanionMod.memory.toContextString()}
        """.trimIndent()
    }

    private fun sendCompanionMessage(player: ServerPlayerEntity, message: String) {
        val name = ClaudeCompanionMod.config.companionName
        player.sendMessage(
            net.minecraft.text.Text.literal("[$name] ")
                .formatted(net.minecraft.util.Formatting.GOLD)
                .append(net.minecraft.text.Text.literal(message).formatted(net.minecraft.util.Formatting.WHITE)),
            false
        )
    }
}
