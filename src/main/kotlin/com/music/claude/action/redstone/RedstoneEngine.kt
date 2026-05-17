package com.music.claude.action.redstone

import net.minecraft.block.Blocks
import net.minecraft.server.world.ServerWorld
import net.minecraft.util.math.BlockPos

class RedstoneEngine {

    data class RedstoneBlueprint(val name: String, val blocks: List<BpBlock>)
    data class BpBlock(val dx: Int, val dy: Int, val dz: Int, val block: net.minecraft.block.Block)

    fun buildRedstoneDevice(world: ServerWorld, origin: BlockPos, deviceName: String): String {
        val blueprint = getBlueprint(deviceName) ?: return "Unknown redstone device: $deviceName. Available: ${listDevices()}"

        var placed = 0
        for (bp in blueprint.blocks) {
            val pos = origin.add(bp.dx, bp.dy, bp.dz)
            world.setBlockState(pos, bp.block.defaultState)
            placed++
        }
        return "Built ${blueprint.name}: $placed blocks."
    }

    fun listDevices(): String = listOf(
        "auto_door - Pressure plate activated door",
        "simple_trap - Hidden pit trap with pressure plate",
        "item_sorter - Basic hopper item sorter",
        "auto_farm - Observer-based auto crop farm",
        "piston_door - 2x2 piston door",
        "lamp_post - Daylight sensor lamp"
    ).joinToString(", ")

    private fun getBlueprint(name: String): RedstoneBlueprint? = when (name.lowercase()) {
        "auto_door" -> autoDoor()
        "simple_trap" -> simpleTrap()
        "item_sorter" -> itemSorter()
        "auto_farm" -> autoFarm()
        "piston_door" -> pistonDoor()
        "lamp_post" -> lampPost()
        else -> null
    }

    private fun autoDoor(): RedstoneBlueprint {
        val blocks = mutableListOf<BpBlock>()
        // Floor with pressure plate
        blocks.add(BpBlock(0, 0, 0, Blocks.STONE))
        blocks.add(BpBlock(0, 0, 1, Blocks.STONE_PRESSURE_PLATE))
        blocks.add(BpBlock(0, 0, 2, Blocks.STONE))
        // Iron door frame
        blocks.add(BpBlock(1, 0, 1, Blocks.STONE))
        blocks.add(BpBlock(-1, 0, 1, Blocks.STONE))
        blocks.add(BpBlock(1, 1, 1, Blocks.STONE))
        blocks.add(BpBlock(-1, 1, 1, Blocks.STONE))
        blocks.add(BpBlock(1, 2, 1, Blocks.STONE))
        blocks.add(BpBlock(-1, 2, 1, Blocks.STONE))
        blocks.add(BpBlock(0, 2, 1, Blocks.STONE))
        // Door
        blocks.add(BpBlock(0, 1, 1, Blocks.IRON_DOOR))
        return RedstoneBlueprint("Auto Door", blocks)
    }

    private fun simpleTrap(): RedstoneBlueprint {
        val blocks = mutableListOf<BpBlock>()
        // Pit (3 deep)
        for (x in -1..1) for (z in -1..1) {
            for (y in -3..-1) {
                blocks.add(BpBlock(x, y, z, Blocks.AIR))
            }
        }
        // Pressure plate on top
        blocks.add(BpBlock(0, 0, 0, Blocks.STONE_PRESSURE_PLATE))
        // Pistons that retract floor
        blocks.add(BpBlock(-2, -1, 0, Blocks.STICKY_PISTON))
        blocks.add(BpBlock(2, -1, 0, Blocks.STICKY_PISTON))
        // Redstone connecting
        blocks.add(BpBlock(-2, 0, 0, Blocks.REDSTONE_WIRE))
        blocks.add(BpBlock(2, 0, 0, Blocks.REDSTONE_WIRE))
        return RedstoneBlueprint("Simple Trap", blocks)
    }

    private fun itemSorter(): RedstoneBlueprint {
        val blocks = mutableListOf<BpBlock>()
        // Line of hoppers
        for (x in 0..4) {
            blocks.add(BpBlock(x, 1, 0, Blocks.HOPPER))
            blocks.add(BpBlock(x, 0, 0, Blocks.CHEST))
        }
        // Input chest
        blocks.add(BpBlock(0, 2, 0, Blocks.CHEST))
        // Redstone comparators for filtering
        for (x in 0..4) {
            blocks.add(BpBlock(x, 1, 1, Blocks.COMPARATOR))
            blocks.add(BpBlock(x, 1, 2, Blocks.REDSTONE_WIRE))
            blocks.add(BpBlock(x, 1, 3, Blocks.REDSTONE_TORCH))
        }
        return RedstoneBlueprint("Item Sorter", blocks)
    }

    private fun autoFarm(): RedstoneBlueprint {
        val blocks = mutableListOf<BpBlock>()
        // 3x3 farmland with water center
        for (x in 0..2) for (z in 0..2) {
            if (x == 1 && z == 1) {
                blocks.add(BpBlock(x, 0, z, Blocks.WATER))
            } else {
                blocks.add(BpBlock(x, 0, z, Blocks.FARMLAND))
                blocks.add(BpBlock(x, 1, z, Blocks.WHEAT))
            }
        }
        // Observer facing crops
        blocks.add(BpBlock(1, 2, -1, Blocks.OBSERVER))
        // Dispenser with bone meal
        blocks.add(BpBlock(1, 2, 0, Blocks.DISPENSER))
        // Hopper below to collect
        blocks.add(BpBlock(1, -1, 1, Blocks.HOPPER))
        blocks.add(BpBlock(1, -2, 1, Blocks.CHEST))
        return RedstoneBlueprint("Auto Farm", blocks)
    }

    private fun pistonDoor(): RedstoneBlueprint {
        val blocks = mutableListOf<BpBlock>()
        // 2x2 door blocks (will be retracted by pistons)
        for (x in 0..1) for (y in 0..1) {
            blocks.add(BpBlock(x, y, 0, Blocks.STONE))
        }
        // Sticky pistons behind
        for (x in 0..1) for (y in 0..1) {
            blocks.add(BpBlock(x, y, -1, Blocks.STICKY_PISTON))
        }
        // Redstone + button
        blocks.add(BpBlock(-1, 0, -1, Blocks.REDSTONE_WIRE))
        blocks.add(BpBlock(-1, 0, -2, Blocks.REDSTONE_WIRE))
        blocks.add(BpBlock(-1, 1, -2, Blocks.STONE_BUTTON))
        // Other side button
        blocks.add(BpBlock(2, 0, -1, Blocks.REDSTONE_WIRE))
        blocks.add(BpBlock(2, 0, -2, Blocks.REDSTONE_WIRE))
        blocks.add(BpBlock(2, 1, -2, Blocks.STONE_BUTTON))
        return RedstoneBlueprint("Piston Door", blocks)
    }

    private fun lampPost(): RedstoneBlueprint {
        val blocks = mutableListOf<BpBlock>()
        // Pole
        for (y in 0..3) {
            blocks.add(BpBlock(0, y, 0, Blocks.OAK_FENCE))
        }
        // Daylight sensor on top
        blocks.add(BpBlock(0, 4, 0, Blocks.DAYLIGHT_DETECTOR))
        // Redstone lamp
        blocks.add(BpBlock(0, 3, 0, Blocks.REDSTONE_LAMP))
        return RedstoneBlueprint("Lamp Post", blocks)
    }
}
