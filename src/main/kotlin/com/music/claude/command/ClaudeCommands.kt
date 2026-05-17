package com.music.claude.command

import com.mojang.brigadier.CommandDispatcher
import com.music.claude.ClaudeCompanionMod
import com.music.claude.item.ModItems
import net.minecraft.item.ItemStack
import net.minecraft.server.command.CommandManager.literal
import net.minecraft.server.command.ServerCommandSource
import net.minecraft.text.Text
import net.minecraft.util.Formatting

object ClaudeCommands {

    fun register(dispatcher: CommandDispatcher<ServerCommandSource>) {
        dispatcher.register(
            literal("claude")
                .then(
                    literal("spawn").executes { ctx ->
                        val player = ctx.source.player ?: return@executes 0
                        ClaudeCompanionMod.companionManager.spawnCompanion(player)
                        ctx.source.sendFeedback(
                            { Text.literal("Companion spawned!").formatted(Formatting.GOLD) },
                            false
                        )
                        1
                    }
                )
                .then(
                    literal("despawn").executes { ctx ->
                        ClaudeCompanionMod.companionManager.despawnCompanion()
                        ctx.source.sendFeedback(
                            { Text.literal("Companion despawned.").formatted(Formatting.GRAY) },
                            false
                        )
                        1
                    }
                )
                .then(
                    literal("give_console").executes { ctx ->
                        val player = ctx.source.player ?: return@executes 0
                        player.inventory.insertStack(ItemStack(ModItems.CLAUDE_CONSOLE))
                        ctx.source.sendFeedback(
                            { Text.literal("Claude Console added to inventory!").formatted(Formatting.GOLD) },
                            false
                        )
                        1
                    }
                )
                .then(
                    literal("status").executes { ctx ->
                        val alive = ClaudeCompanionMod.companionManager.isAlive()
                        val tokens = ClaudeCompanionMod.apiClient.totalTokensUsed
                        val hasKey = ClaudeCompanionMod.config.hasApiKey()
                        ctx.source.sendFeedback({
                            Text.literal("=== Claude Companion ===\n").formatted(Formatting.GOLD)
                                .append(Text.literal("API Key: ${if (hasKey) "configured" else "NOT SET"}\n").formatted(if (hasKey) Formatting.GREEN else Formatting.RED))
                                .append(Text.literal("Companion: ${if (alive) "alive" else "not spawned"}\n").formatted(if (alive) Formatting.GREEN else Formatting.GRAY))
                                .append(Text.literal("Tokens used: $tokens").formatted(Formatting.AQUA))
                        }, false)
                        1
                    }
                )
        )
    }
}
