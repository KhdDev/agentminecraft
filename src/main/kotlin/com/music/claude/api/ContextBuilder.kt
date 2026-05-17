package com.music.claude.api

import com.music.claude.ClaudeCompanionMod
import com.music.claude.compat.ModCompat
import net.minecraft.entity.mob.HostileEntity
import net.minecraft.server.network.ServerPlayerEntity
import net.minecraft.util.math.Box

class ContextBuilder {

    fun buildSystemPrompt(player: ServerPlayerEntity): String {
        val config = ClaudeCompanionMod.config
        val pos = player.blockPos
        val world = player.world
        val timeOfDay = world.timeOfDay % 24000
        val memory = ClaudeCompanionMod.memory
        val inventory = ClaudeCompanionMod.companionInventory
        val workerManager = ClaudeCompanionMod.workerManager

        val parts = mutableListOf<String>()

        // Identity
        parts.add("""
            You are ${config.companionName}, a Minecraft companion AI.
            You exist as an entity in the game world and can perform actions using tools.
        """.trimIndent())

        // World state (always included, small)
        parts.add("""
            Current state:
            - Player: ${player.name.string}
            - Position: x=${pos.x}, y=${pos.y}, z=${pos.z}
            - Dimension: ${world.registryKey.value}
            - Time: $timeOfDay ${timeDescription(timeOfDay)}
            - Health: ${player.health.toInt()}/${player.maxHealth.toInt()}
            - Hunger: ${player.hungerManager.foodLevel}/20
            - Your inventory: ${inventory.getContentsSummary()}
        """.trimIndent())

        // Nearby threats (only if relevant)
        val threats = countNearbyThreats(player)
        if (threats > 0) {
            parts.add("⚠ $threats hostile mob(s) nearby!")
        }

        // Workers (only if active)
        if (workerManager.activeCount() > 0) {
            parts.add("Workers:\n${workerManager.getStatusSummary()}")
        }

        // Mission (only if active)
        val mission = ClaudeCompanionMod.autonomyEngine.getCurrentMission()
        if (mission != null) {
            parts.add("Current mission: $mission")
        }

        // Long-term memory (if enabled and initialized)
        val longMem = ClaudeCompanionMod.longTermMemory
        if (config.longMemoryEnabled && longMem != null) {
            val longContext = longMem.toContextString()
            if (longContext.isNotBlank()) {
                parts.add("Long-term memory:\n$longContext")
            }
        }

        // Short-term memory (conversation history, always last)
        parts.add("Recent conversation:\n${memory.toContextString()}")

        // Adaptation based on play style
        val longMem2 = ClaudeCompanionMod.longTermMemory
        if (longMem2 != null) {
            val style = longMem2.getDominantStyle()
            parts.add("Player tends to be a $style — adapt your suggestions accordingly.")
        }

        // Mod compatibility info
        val modContext = ModCompat.getContextForClaude()
        if (modContext.isNotBlank()) {
            parts.add(modContext)
        }

        // Rules
        parts.add("""
            Rules:
            - Respond concisely (1-2 sentences max).
            - Use tools when asked to DO something.
            - Speak in the same language as the player.
            - Remember the conversation history.
        """.trimIndent())

        return parts.joinToString("\n\n")
    }

    private fun timeDescription(time: Long): String = when {
        time < 1000 -> "(dawn)"
        time < 6000 -> "(morning)"
        time < 12000 -> "(afternoon)"
        time < 13000 -> "(sunset)"
        time < 18000 -> "(night)"
        time < 23000 -> "(midnight)"
        else -> "(late night)"
    }

    private fun countNearbyThreats(player: ServerPlayerEntity): Int {
        val box = Box.of(player.pos, 32.0, 16.0, 32.0)
        return player.world.getEntitiesByClass(HostileEntity::class.java, box) { it.isAlive }.size
    }
}
