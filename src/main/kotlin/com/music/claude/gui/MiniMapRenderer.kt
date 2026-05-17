package com.music.claude.gui

import com.music.claude.ClaudeCompanionMod
import net.minecraft.client.MinecraftClient
import net.minecraft.client.gui.DrawContext

object MiniMapRenderer {

    private const val MAP_SIZE = 64
    private const val MAP_MARGIN = 8
    private const val DOT_SIZE = 3

    fun render(context: DrawContext, client: MinecraftClient) {
        val player = client.player ?: return
        if (!ClaudeCompanionMod.companionManager.isAlive()) return

        val screenWidth = client.window.scaledWidth

        // Position: top-right corner
        val mapX = screenWidth - MAP_SIZE - MAP_MARGIN
        val mapY = MAP_MARGIN

        // Background
        context.fill(mapX - 2, mapY - 2, mapX + MAP_SIZE + 2, mapY + MAP_SIZE + 2, 0xCC000000.toInt())
        context.fill(mapX, mapY, mapX + MAP_SIZE, mapY + MAP_SIZE, 0xFF1A1A2E.toInt())

        // Grid lines
        for (i in 0..MAP_SIZE step 16) {
            context.fill(mapX + i, mapY, mapX + i + 1, mapY + MAP_SIZE, 0x33FFFFFF)
            context.fill(mapX, mapY + i, mapX + MAP_SIZE, mapY + i + 1, 0x33FFFFFF)
        }

        val centerX = mapX + MAP_SIZE / 2
        val centerY = mapY + MAP_SIZE / 2
        val scale = 2.0 // 1 pixel = 2 blocks

        // Player dot (white, center)
        context.fill(centerX - 2, centerY - 2, centerX + 2, centerY + 2, 0xFFFFFFFF.toInt())

        // Companion dot (gold)
        val companion = ClaudeCompanionMod.companionManager.getEntity()
        if (companion != null) {
            val dx = ((companion.x - player.x) / scale).toInt()
            val dz = ((companion.z - player.z) / scale).toInt()
            drawDot(context, centerX + dx, centerY + dz, 0xFFFFD700.toInt(), mapX, mapY)
        }

        // Worker dots (colored by type)
        for (worker in ClaudeCompanionMod.workerManager.getWorkers()) {
            val entity = worker.villager
            if (!entity.isAlive) continue
            val dx = ((entity.x - player.x) / scale).toInt()
            val dz = ((entity.z - player.z) / scale).toInt()
            val color = when (worker.workerType) {
                com.music.claude.entity.worker.WorkerType.MINER -> 0xFF888888.toInt()
                com.music.claude.entity.worker.WorkerType.LUMBERJACK -> 0xFF228B22.toInt()
                com.music.claude.entity.worker.WorkerType.FARMER -> 0xFF32CD32.toInt()
                com.music.claude.entity.worker.WorkerType.GUARD -> 0xFFFF4444.toInt()
                com.music.claude.entity.worker.WorkerType.HUNTER -> 0xFFCC3333.toInt()
                com.music.claude.entity.worker.WorkerType.BUILDER -> 0xFF44CCCC.toInt()
                com.music.claude.entity.worker.WorkerType.GENERIC -> 0xFFCCCCCC.toInt()
            }
            drawDot(context, centerX + dx, centerY + dz, color, mapX, mapY)
        }

        // Cardinal directions
        val tr = client.textRenderer
        context.drawTextWithShadow(tr, "N", centerX - 2, mapY + 1, 0xAAAAAAA)
        context.drawTextWithShadow(tr, "S", centerX - 2, mapY + MAP_SIZE - 9, 0xAAAAAAA)

        // Label
        context.drawTextWithShadow(tr, "§7Map", mapX, mapY - 10, 0xAAAAAA)
    }

    private fun drawDot(context: DrawContext, x: Int, y: Int, color: Int, mapX: Int, mapY: Int) {
        // Clamp to map bounds
        val clampedX = x.coerceIn(mapX + 1, mapX + MAP_SIZE - DOT_SIZE)
        val clampedY = y.coerceIn(mapY + 1, mapY + MAP_SIZE - DOT_SIZE)
        context.fill(clampedX - 1, clampedY - 1, clampedX + DOT_SIZE - 1, clampedY + DOT_SIZE - 1, color)
    }
}
