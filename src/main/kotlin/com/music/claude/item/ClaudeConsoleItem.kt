package com.music.claude.item

import com.music.claude.gui.ConfigScreen
import net.minecraft.client.MinecraftClient
import net.minecraft.entity.player.PlayerEntity
import net.minecraft.item.Item
import net.minecraft.item.ItemStack
import net.minecraft.text.Text
import net.minecraft.util.Formatting
import net.minecraft.util.Hand
import net.minecraft.util.TypedActionResult
import net.minecraft.world.World

class ClaudeConsoleItem(settings: Settings) : Item(settings) {

    override fun use(world: World, user: PlayerEntity, hand: Hand): TypedActionResult<ItemStack> {
        if (world.isClient) {
            MinecraftClient.getInstance().setScreen(ConfigScreen(null))
        }
        return TypedActionResult.success(user.getStackInHand(hand))
    }

    override fun getName(stack: ItemStack): Text {
        return Text.literal("Console Gemini").formatted(Formatting.GOLD)
    }
}
