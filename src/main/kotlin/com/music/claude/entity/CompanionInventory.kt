package com.music.claude.entity

import net.minecraft.entity.ItemEntity
import net.minecraft.item.ItemStack
import net.minecraft.server.network.ServerPlayerEntity
import net.minecraft.server.world.ServerWorld
import net.minecraft.text.Text
import net.minecraft.util.Formatting
import net.minecraft.util.math.Vec3d

class CompanionInventory(private val maxSlots: Int = 27) {

    private val items = mutableListOf<ItemStack>()

    fun addItem(stack: ItemStack): Boolean {
        // Try to merge with existing stacks first
        for (existing in items) {
            if (ItemStack.canCombine(existing, stack) && existing.count < existing.maxCount) {
                val space = existing.maxCount - existing.count
                val toAdd = minOf(space, stack.count)
                existing.count += toAdd
                stack.count -= toAdd
                if (stack.isEmpty) return true
            }
        }
        // Add as new slot if space available
        if (items.size < maxSlots && !stack.isEmpty) {
            items.add(stack.copy())
            stack.count = 0
            return true
        }
        return stack.isEmpty
    }

    fun removeItem(predicate: (ItemStack) -> Boolean, count: Int = 1): ItemStack {
        for (i in items.indices) {
            if (predicate(items[i])) {
                val stack = items[i]
                if (stack.count <= count) {
                    items.removeAt(i)
                    return stack
                } else {
                    val result = stack.copy()
                    result.count = count
                    stack.count -= count
                    return result
                }
            }
        }
        return ItemStack.EMPTY
    }

    fun giveAllToPlayer(player: ServerPlayerEntity): Int {
        var given = 0
        val iterator = items.iterator()
        while (iterator.hasNext()) {
            val stack = iterator.next()
            if (player.inventory.insertStack(stack.copy())) {
                iterator.remove()
                given++
            }
        }
        return given
    }

    fun takeFromPlayer(player: ServerPlayerEntity, slotIndex: Int): Boolean {
        val stack = player.inventory.getStack(slotIndex)
        if (stack.isEmpty) return false
        if (addItem(stack.copy())) {
            player.inventory.setStack(slotIndex, ItemStack.EMPTY)
            return true
        }
        return false
    }

    fun dropAll(world: ServerWorld, pos: Vec3d) {
        for (stack in items) {
            val entity = ItemEntity(world, pos.x, pos.y, pos.z, stack)
            world.spawnEntity(entity)
        }
        items.clear()
    }

    fun getContents(): List<ItemStack> = items.toList()

    fun getContentsSummary(): String {
        if (items.isEmpty()) return "Empty inventory."
        return items.joinToString(", ") { "${it.count}x ${it.name.string}" }
    }

    fun isEmpty(): Boolean = items.isEmpty()

    fun slotCount(): Int = items.size

    fun totalItems(): Int = items.sumOf { it.count }
}
