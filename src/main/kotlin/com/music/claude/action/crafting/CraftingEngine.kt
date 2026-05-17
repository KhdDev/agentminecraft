package com.music.claude.action.crafting

import net.minecraft.block.Blocks
import net.minecraft.block.entity.AbstractFurnaceBlockEntity
import net.minecraft.block.entity.BrewingStandBlockEntity
import net.minecraft.enchantment.Enchantment
import net.minecraft.enchantment.EnchantmentHelper
import net.minecraft.item.ItemStack
import net.minecraft.item.Items
import net.minecraft.registry.Registries
import net.minecraft.server.network.ServerPlayerEntity
import net.minecraft.server.world.ServerWorld
import net.minecraft.util.Identifier
import net.minecraft.util.math.BlockPos

class CraftingEngine {

    fun smeltItem(player: ServerPlayerEntity, itemName: String, count: Int): String {
        val world = player.world as? ServerWorld ?: return "Cannot access world."

        // Find nearest furnace
        val furnacePos = findNearbyBlock(world, player.blockPos, Blocks.FURNACE, 8)
            ?: findNearbyBlock(world, player.blockPos, Blocks.BLAST_FURNACE, 8)
            ?: return "No furnace found nearby. Place one first."

        val furnaceEntity = world.getBlockEntity(furnacePos) as? AbstractFurnaceBlockEntity
            ?: return "Invalid furnace."

        // Find the item in player inventory
        val inputItem = resolveItem(itemName)
            ?: return "Unknown item: $itemName"

        var smelted = 0
        for (i in 0 until player.inventory.size()) {
            val stack = player.inventory.getStack(i)
            if (stack.item == inputItem && smelted < count) {
                val toSmelt = minOf(stack.count, count - smelted)
                // Put items in furnace input slot (slot 0)
                val furnaceInput = furnaceEntity.getStack(0)
                if (furnaceInput.isEmpty) {
                    furnaceEntity.setStack(0, ItemStack(inputItem, toSmelt))
                    stack.decrement(toSmelt)
                    smelted += toSmelt
                } else if (furnaceInput.item == inputItem) {
                    val space = furnaceInput.maxCount - furnaceInput.count
                    val add = minOf(space, toSmelt)
                    furnaceInput.increment(add)
                    stack.decrement(add)
                    smelted += add
                }
            }
        }

        // Add fuel if needed (slot 1)
        if (furnaceEntity.getStack(1).isEmpty) {
            for (i in 0 until player.inventory.size()) {
                val stack = player.inventory.getStack(i)
                if (stack.item == Items.COAL || stack.item == Items.CHARCOAL) {
                    furnaceEntity.setStack(1, stack.split(minOf(stack.count, 8)))
                    break
                }
            }
        }

        furnaceEntity.markDirty()
        return if (smelted > 0) "Put ${smelted}x $itemName in furnace for smelting."
        else "No $itemName found in your inventory."
    }

    fun collectFurnaceOutput(player: ServerPlayerEntity): String {
        val world = player.world as? ServerWorld ?: return "Cannot access world."
        val furnacePos = findNearbyBlock(world, player.blockPos, Blocks.FURNACE, 8)
            ?: findNearbyBlock(world, player.blockPos, Blocks.BLAST_FURNACE, 8)
            ?: return "No furnace nearby."

        val furnace = world.getBlockEntity(furnacePos) as? AbstractFurnaceBlockEntity
            ?: return "Invalid furnace."

        val output = furnace.getStack(2) // Output slot
        if (output.isEmpty) return "Furnace output is empty."

        val name = output.name.string
        val count = output.count
        player.inventory.insertStack(output.copy())
        furnace.setStack(2, ItemStack.EMPTY)
        furnace.markDirty()
        return "Collected ${count}x $name from furnace."
    }

    fun enchantItem(player: ServerPlayerEntity, enchantmentName: String, level: Int): String {
        val heldItem = player.mainHandStack
        if (heldItem.isEmpty) return "Hold an item to enchant."

        val world = player.world as? ServerWorld ?: return "Cannot access world."

        // Check for nearby enchanting table
        findNearbyBlock(world, player.blockPos, Blocks.ENCHANTING_TABLE, 8)
            ?: return "No enchanting table nearby."

        val enchId = Identifier.tryParse(
            if (enchantmentName.contains(":")) enchantmentName
            else "minecraft:${enchantmentName.lowercase().replace(" ", "_")}"
        ) ?: return "Invalid enchantment name."

        val registry = world.registryManager.get(net.minecraft.registry.RegistryKeys.ENCHANTMENT)
        val enchantment = registry.get(enchId)
            ?: return "Unknown enchantment: $enchantmentName"

        val clampedLevel = level.coerceIn(1, enchantment.maxLevel)
        heldItem.addEnchantment(enchantment, clampedLevel)
        return "Enchanted ${heldItem.name.string} with ${enchantment.getName(clampedLevel).string}!"
    }

    fun brewPotion(player: ServerPlayerEntity, ingredient: String): String {
        val world = player.world as? ServerWorld ?: return "Cannot access world."

        val brewingPos = findNearbyBlock(world, player.blockPos, Blocks.BREWING_STAND, 8)
            ?: return "No brewing stand nearby."

        val brewing = world.getBlockEntity(brewingPos) as? BrewingStandBlockEntity
            ?: return "Invalid brewing stand."

        val ingredientItem = resolveItem(ingredient)
            ?: return "Unknown ingredient: $ingredient"

        // Find ingredient in player inventory
        for (i in 0 until player.inventory.size()) {
            val stack = player.inventory.getStack(i)
            if (stack.item == ingredientItem) {
                // Slot 3 = ingredient slot in brewing stand
                if (brewing.getStack(3).isEmpty) {
                    brewing.setStack(3, stack.split(1))
                    brewing.markDirty()
                    return "Added ${ingredientItem.name.string} to brewing stand."
                } else {
                    return "Brewing stand ingredient slot is occupied."
                }
            }
        }
        return "No $ingredient found in inventory."
    }

    fun addBottlesToBrewingStand(player: ServerPlayerEntity): String {
        val world = player.world as? ServerWorld ?: return "Cannot access world."
        val brewingPos = findNearbyBlock(world, player.blockPos, Blocks.BREWING_STAND, 8)
            ?: return "No brewing stand nearby."

        val brewing = world.getBlockEntity(brewingPos) as? BrewingStandBlockEntity
            ?: return "Invalid brewing stand."

        var added = 0
        // Slots 0-2 are bottle slots
        for (slot in 0..2) {
            if (brewing.getStack(slot).isEmpty) {
                for (i in 0 until player.inventory.size()) {
                    val stack = player.inventory.getStack(i)
                    if (stack.item == Items.GLASS_BOTTLE || stack.item == Items.POTION) {
                        brewing.setStack(slot, stack.split(1))
                        added++
                        break
                    }
                }
            }
        }

        // Add blaze powder fuel (slot 4)
        if (brewing.getStack(4).isEmpty) {
            for (i in 0 until player.inventory.size()) {
                val stack = player.inventory.getStack(i)
                if (stack.item == Items.BLAZE_POWDER) {
                    brewing.setStack(4, stack.split(1))
                    break
                }
            }
        }

        brewing.markDirty()
        return if (added > 0) "Added $added bottles to brewing stand."
        else "No empty slots or no bottles in inventory."
    }

    // ====== UTILS ======

    private fun findNearbyBlock(world: ServerWorld, center: BlockPos, block: net.minecraft.block.Block, radius: Int): BlockPos? {
        for (x in -radius..radius) {
            for (y in -3..3) {
                for (z in -radius..radius) {
                    val pos = center.add(x, y, z)
                    if (world.getBlockState(pos).block == block) return pos
                }
            }
        }
        return null
    }

    private fun resolveItem(name: String): net.minecraft.item.Item? {
        val cleanName = name.lowercase().replace(" ", "_")
        val id = if (cleanName.contains(":")) cleanName else "minecraft:$cleanName"
        return Registries.ITEM.getOrEmpty(Identifier.tryParse(id)).orElse(null)
    }
}
