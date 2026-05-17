package com.music.claude.gui

import com.music.claude.ClaudeCompanionMod
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback
import net.minecraft.client.MinecraftClient
import net.minecraft.client.gui.DrawContext

object CompanionHud {

    private var currentTask: String = "Idle"
    private var companionState: CompanionState = CompanionState.IDLE

    enum class CompanionState(val label: String, val color: Int) {
        IDLE("Idle", 0xAAAAAA),
        WORKING("Working", 0xFFD700),
        COMBAT("Combat", 0xFF4444),
        FOLLOWING("Following", 0x6BCB77),
        THINKING("Thinking...", 0x4D96FF)
    }

    fun register() {
        HudRenderCallback.EVENT.register { context, tickCounter ->
            val client = MinecraftClient.getInstance()
            if (client.player == null || client.options.debugEnabled) return@register
            renderHud(context, client)
        }
    }

    fun setState(state: CompanionState) {
        companionState = state
    }

    fun setTask(task: String) {
        currentTask = task
    }

    private fun renderHud(context: DrawContext, client: MinecraftClient) {
        if (!ClaudeCompanionMod.companionManager.isAlive()) return

        val textRenderer = client.textRenderer
        val x = 5
        var y = 5
        val lineHeight = 11
        val bgAlpha = 0x88000000.toInt()

        val config = ClaudeCompanionMod.config
        val name = config.companionName
        val tokens = ClaudeCompanionMod.apiClient.totalTokensUsed
        val memSize = ClaudeCompanionMod.memory.size()

        // Background panel
        val panelWidth = 140
        val panelHeight = 6 * lineHeight + 8
        context.fill(x - 2, y - 2, x + panelWidth, y + panelHeight, bgAlpha)

        // Companion name + state
        context.drawTextWithShadow(textRenderer, "§6$name", x, y, 0xFFD700)
        y += lineHeight

        // State
        val stateText = "State: §${stateColorCode(companionState)}${companionState.label}"
        context.drawTextWithShadow(textRenderer, stateText, x, y, 0xFFFFFF)
        y += lineHeight

        // Current task
        val taskDisplay = if (currentTask.length > 20) currentTask.substring(0, 18) + "..." else currentTask
        context.drawTextWithShadow(textRenderer, "Task: §f$taskDisplay", x, y, 0xAAAAAA)
        y += lineHeight

        // Inventory count
        val invCount = ClaudeCompanionMod.companionInventory.totalItems()
        context.drawTextWithShadow(textRenderer, "Items: §f$invCount", x, y, 0xAAAAAA)
        y += lineHeight

        // Memory
        context.drawTextWithShadow(textRenderer, "Memory: §f$memSize/50", x, y, 0xAAAAAA)
        y += lineHeight

        // Tokens
        val tokenStr = if (tokens > 1000) "${tokens / 1000}k" else "$tokens"
        context.drawTextWithShadow(textRenderer, "Tokens: §b$tokenStr", x, y, 0xAAAAAA)
    }

    private fun stateColorCode(state: CompanionState): Char = when (state) {
        CompanionState.IDLE -> '7'
        CompanionState.WORKING -> 'e'
        CompanionState.COMBAT -> 'c'
        CompanionState.FOLLOWING -> 'a'
        CompanionState.THINKING -> '9'
    }
}
