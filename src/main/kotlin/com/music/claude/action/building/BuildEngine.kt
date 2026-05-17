package com.music.claude.action.building

import com.music.claude.ClaudeCompanionMod
import net.minecraft.block.Block
import net.minecraft.block.Blocks
import net.minecraft.registry.Registries
import net.minecraft.server.world.ServerWorld
import net.minecraft.util.Identifier
import net.minecraft.util.math.BlockPos

class BuildEngine {

    fun buildTemplate(world: ServerWorld, origin: BlockPos, templateName: String): String {
        val template = StructureTemplates.getTemplate(templateName)
            ?: return "Unknown template: $templateName. Available: ${StructureTemplates.listTemplates().joinToString(", ")}"

        var placed = 0
        for (bp in template.blocks) {
            val pos = origin.add(bp.dx, bp.dy, bp.dz)
            world.setBlockState(pos, bp.block.defaultState)
            placed++
        }
        return "Built ${template.name}: $placed blocks placed."
    }

    fun buildFromDescription(world: ServerWorld, origin: BlockPos, blockPlacements: List<Map<String, Any>>): String {
        var placed = 0
        for (placement in blockPlacements) {
            val dx = (placement["dx"] as? Number)?.toInt() ?: continue
            val dy = (placement["dy"] as? Number)?.toInt() ?: continue
            val dz = (placement["dz"] as? Number)?.toInt() ?: continue
            val blockName = placement["block"] as? String ?: continue

            val block = resolveBlock(blockName) ?: continue
            val pos = origin.add(dx, dy, dz)
            world.setBlockState(pos, block.defaultState)
            placed++
        }
        return "Built custom structure: $placed blocks placed."
    }

    fun copyStructure(world: ServerWorld, from: BlockPos, to: BlockPos, sizeX: Int, sizeY: Int, sizeZ: Int): String {
        var copied = 0
        for (x in 0 until sizeX) {
            for (y in 0 until sizeY) {
                for (z in 0 until sizeZ) {
                    val srcPos = from.add(x, y, z)
                    val dstPos = to.add(x, y, z)
                    val state = world.getBlockState(srcPos)
                    if (!state.isAir) {
                        world.setBlockState(dstPos, state)
                        copied++
                    }
                }
            }
        }
        return "Copied structure: $copied blocks. Size: ${sizeX}x${sizeY}x${sizeZ}."
    }

    fun placeBlock(world: ServerWorld, pos: BlockPos, blockName: String): String {
        val block = resolveBlock(blockName) ?: return "Unknown block: $blockName"
        world.setBlockState(pos, block.defaultState)
        return "Placed $blockName at ${pos.x}, ${pos.y}, ${pos.z}."
    }

    fun fillArea(world: ServerWorld, from: BlockPos, to: BlockPos, blockName: String): String {
        val block = resolveBlock(blockName) ?: return "Unknown block: $blockName"

        val minX = minOf(from.x, to.x)
        val maxX = maxOf(from.x, to.x)
        val minY = minOf(from.y, to.y)
        val maxY = maxOf(from.y, to.y)
        val minZ = minOf(from.z, to.z)
        val maxZ = maxOf(from.z, to.z)

        val maxBlocks = 10000
        val totalBlocks = (maxX - minX + 1) * (maxY - minY + 1) * (maxZ - minZ + 1)
        if (totalBlocks > maxBlocks) return "Area too large: $totalBlocks blocks (max $maxBlocks)."

        var placed = 0
        for (x in minX..maxX) {
            for (y in minY..maxY) {
                for (z in minZ..maxZ) {
                    world.setBlockState(BlockPos(x, y, z), block.defaultState)
                    placed++
                }
            }
        }
        return "Filled area with $blockName: $placed blocks."
    }

    private fun resolveBlock(name: String): Block? {
        val cleanName = name.lowercase().replace(" ", "_")
        val id = if (cleanName.contains(":")) cleanName else "minecraft:$cleanName"
        return Registries.BLOCK.getOrEmpty(Identifier.tryParse(id)).orElse(null)
    }
}
