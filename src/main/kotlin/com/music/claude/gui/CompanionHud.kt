package com.music.claude.gui

import com.music.claude.ClaudeCompanionMod
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback
import net.minecraft.client.MinecraftClient
import net.minecraft.client.gui.DrawContext

object CompanionHud {

    private var currentTask: String = "Inactif"
    private var companionState: CompanionState = CompanionState.IDLE

    enum class CompanionState(val label: String, val color: Int) {
        IDLE("Inactif", 0xAAAAAA),
        WORKING("En action", 0xFFD700),
        COMBAT("Combat", 0xFF4444),
        FOLLOWING("Suivi", 0x6BCB77),
        THINKING("Réflexion...", 0x4D96FF)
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

        val panelWidth = 150
        val panelHeight = 6 * lineHeight + 8
        context.fill(x - 2, y - 2, x + panelWidth, y + panelHeight, bgAlpha)

        context.drawTextWithShadow(textRenderer, "§6$name", x, y, 0xFFD700)
        y += lineHeight

        val stateText = "État : §${stateColorCode(companionState)}${companionState.label}"
        context.drawTextWithShadow(textRenderer, stateText, x, y, 0xFFFFFF)
        y += lineHeight

        val taskDisplay = if (currentTask.length > 20) currentTask.substring(0, 18) + "..." else currentTask
        context.drawTextWithShadow(textRenderer, "Tâche : §f$taskDisplay", x, y, 0xAAAAAA)
        y += lineHeight

        val invCount = ClaudeCompanionMod.companionInventory.totalItems()
        context.drawTextWithShadow(textRenderer, "Objets : §f$invCount", x, y, 0xAAAAAA)
        y += lineHeight

        context.drawTextWithShadow(textRenderer, "Mémoire : §f$memSize/50", x, y, 0xAAAAAA)
        y += lineHeight

        val tokenStr = if (tokens > 1000) "${tokens / 1000}k" else "$tokens"
        context.drawTextWithShadow(textRenderer, "Tokens : §b$tokenStr", x, y, 0xAAAAAA)
    }

    private fun stateColorCode(state: CompanionState): Char = when (state) {
        CompanionState.IDLE -> '7'
        CompanionState.WORKING -> 'e'
        CompanionState.COMBAT -> 'c'
        CompanionState.FOLLOWING -> 'a'
        CompanionState.THINKING -> '9'
    }
}
