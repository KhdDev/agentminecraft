package com.music.claude.action.building

import net.minecraft.block.Blocks
import net.minecraft.block.Block

object StructureTemplates {

    data class BlockPlacement(val dx: Int, val dy: Int, val dz: Int, val block: Block)

    data class Structure(val name: String, val blocks: List<BlockPlacement>)

    fun getTemplate(name: String): Structure? = when (name.lowercase()) {
        "shelter", "abri" -> emergencyShelter()
        "farm", "ferme" -> basicFarm()
        "tower", "tour" -> watchTower()
        "mine_stairs", "escalier_mine" -> mineStaircase()
        "wall", "mur" -> defensiveWall()
        "house", "maison" -> smallHouse()
        else -> null
    }

    fun listTemplates(): List<String> = listOf(
        "shelter - Emergency 5x5 shelter with door and torch",
        "farm - 9x9 wheat farm with water",
        "tower - 3x3 watch tower (10 blocks high)",
        "mine_stairs - Descending staircase (16 blocks deep)",
        "wall - 11-block defensive wall with battlements",
        "house - Small 7x5 house with windows and roof"
    )

    private fun emergencyShelter(): Structure {
        val blocks = mutableListOf<BlockPlacement>()
        // 5x5 floor
        for (x in 0..4) for (z in 0..4) {
            blocks.add(BlockPlacement(x, 0, z, Blocks.OAK_PLANKS))
        }
        // Walls (3 high)
        for (y in 1..3) {
            for (x in 0..4) {
                blocks.add(BlockPlacement(x, y, 0, Blocks.OAK_PLANKS))
                blocks.add(BlockPlacement(x, y, 4, Blocks.OAK_PLANKS))
            }
            for (z in 1..3) {
                blocks.add(BlockPlacement(0, y, z, Blocks.OAK_PLANKS))
                blocks.add(BlockPlacement(4, y, z, Blocks.OAK_PLANKS))
            }
        }
        // Door opening
        blocks.removeAll { it.dx == 2 && it.dz == 0 && (it.dy == 1 || it.dy == 2) }
        // Roof
        for (x in 0..4) for (z in 0..4) {
            blocks.add(BlockPlacement(x, 4, z, Blocks.OAK_SLAB))
        }
        // Torch inside
        blocks.add(BlockPlacement(2, 3, 2, Blocks.TORCH))
        return Structure("Emergency Shelter", blocks)
    }

    private fun basicFarm(): Structure {
        val blocks = mutableListOf<BlockPlacement>()
        // 9x9 farm with water center
        for (x in 0..8) for (z in 0..8) {
            if (x == 4 && z == 4) {
                blocks.add(BlockPlacement(x, 0, z, Blocks.WATER))
            } else {
                blocks.add(BlockPlacement(x, 0, z, Blocks.FARMLAND))
                blocks.add(BlockPlacement(x, 1, z, Blocks.WHEAT))
            }
        }
        return Structure("Basic Farm", blocks)
    }

    private fun watchTower(): Structure {
        val blocks = mutableListOf<BlockPlacement>()
        // 3x3 pillar, 10 high
        for (y in 0..9) {
            for (x in 0..2) for (z in 0..2) {
                if (x == 1 && z == 1 && y > 0 && y < 9) continue // hollow inside
                blocks.add(BlockPlacement(x, y, z, Blocks.COBBLESTONE))
            }
        }
        // Ladder inside
        for (y in 1..9) {
            blocks.add(BlockPlacement(1, y, 0, Blocks.LADDER))
        }
        // Platform on top
        for (x in -1..3) for (z in -1..3) {
            blocks.add(BlockPlacement(x, 10, z, Blocks.OAK_PLANKS))
        }
        // Fence around platform
        for (x in -1..3) {
            blocks.add(BlockPlacement(x, 11, -1, Blocks.OAK_FENCE))
            blocks.add(BlockPlacement(x, 11, 3, Blocks.OAK_FENCE))
        }
        for (z in 0..2) {
            blocks.add(BlockPlacement(-1, 11, z, Blocks.OAK_FENCE))
            blocks.add(BlockPlacement(3, 11, z, Blocks.OAK_FENCE))
        }
        // Torches
        blocks.add(BlockPlacement(-1, 12, -1, Blocks.TORCH))
        blocks.add(BlockPlacement(3, 12, -1, Blocks.TORCH))
        blocks.add(BlockPlacement(-1, 12, 3, Blocks.TORCH))
        blocks.add(BlockPlacement(3, 12, 3, Blocks.TORCH))
        return Structure("Watch Tower", blocks)
    }

    private fun mineStaircase(): Structure {
        val blocks = mutableListOf<BlockPlacement>()
        for (i in 0..15) {
            // Clear a 1x2 tunnel going down
            blocks.add(BlockPlacement(0, -i, i, Blocks.AIR))
            blocks.add(BlockPlacement(0, -i + 1, i, Blocks.AIR))
            // Place stairs
            blocks.add(BlockPlacement(0, -i - 1, i, Blocks.COBBLESTONE_STAIRS))
            // Torches every 4 blocks
            if (i % 4 == 0) {
                blocks.add(BlockPlacement(0, -i + 1, i, Blocks.TORCH))
            }
        }
        return Structure("Mine Staircase", blocks)
    }

    private fun defensiveWall(): Structure {
        val blocks = mutableListOf<BlockPlacement>()
        // 11 blocks long, 4 high wall
        for (x in 0..10) {
            for (y in 0..3) {
                blocks.add(BlockPlacement(x, y, 0, Blocks.COBBLESTONE))
            }
            // Battlements (alternating)
            if (x % 2 == 0) {
                blocks.add(BlockPlacement(x, 4, 0, Blocks.COBBLESTONE))
            }
        }
        return Structure("Defensive Wall", blocks)
    }

    private fun smallHouse(): Structure {
        val blocks = mutableListOf<BlockPlacement>()
        val w = 7
        val d = 5
        // Floor
        for (x in 0 until w) for (z in 0 until d) {
            blocks.add(BlockPlacement(x, 0, z, Blocks.OAK_PLANKS))
        }
        // Walls (4 high)
        for (y in 1..4) {
            for (x in 0 until w) {
                blocks.add(BlockPlacement(x, y, 0, Blocks.OAK_LOG))
                blocks.add(BlockPlacement(x, y, d - 1, Blocks.OAK_LOG))
            }
            for (z in 1 until d - 1) {
                blocks.add(BlockPlacement(0, y, z, Blocks.OAK_LOG))
                blocks.add(BlockPlacement(w - 1, y, z, Blocks.OAK_LOG))
            }
        }
        // Windows (glass panes at y=2,3 on sides)
        for (y in 2..3) {
            blocks.add(BlockPlacement(2, y, 0, Blocks.GLASS_PANE))
            blocks.add(BlockPlacement(4, y, 0, Blocks.GLASS_PANE))
            blocks.add(BlockPlacement(2, y, d - 1, Blocks.GLASS_PANE))
            blocks.add(BlockPlacement(4, y, d - 1, Blocks.GLASS_PANE))
        }
        // Door opening
        blocks.removeAll { it.dx == 3 && it.dz == 0 && (it.dy == 1 || it.dy == 2) }
        // Roof (peaked)
        for (x in -1..w) for (z in -1..d) {
            blocks.add(BlockPlacement(x, 5, z, Blocks.OAK_SLAB))
        }
        // Interior: crafting table, furnace, torches, bed
        blocks.add(BlockPlacement(1, 1, 1, Blocks.CRAFTING_TABLE))
        blocks.add(BlockPlacement(1, 1, 3, Blocks.FURNACE))
        blocks.add(BlockPlacement(5, 1, 1, Blocks.CHEST))
        blocks.add(BlockPlacement(3, 3, 2, Blocks.TORCH))
        return Structure("Small House", blocks)
    }
}
