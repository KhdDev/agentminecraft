package com.music.claude.entity.worker

import com.music.claude.ClaudeCompanionMod
import net.minecraft.block.CropBlock
import net.minecraft.block.Blocks
import net.minecraft.entity.EntityType
import net.minecraft.entity.passive.VillagerEntity
import net.minecraft.registry.tag.BlockTags
import net.minecraft.server.network.ServerPlayerEntity
import net.minecraft.server.world.ServerWorld
import net.minecraft.text.Text
import net.minecraft.util.Formatting
import net.minecraft.util.math.BlockPos
import net.minecraft.util.math.Box

class WorkerEntity(
    val workerType: WorkerType,
    val villager: VillagerEntity,
    val id: Int
) {
    var currentTask: WorkerTask? = null
        private set
    var isActive: Boolean = true
    private var tickCounter = 0
    private val WORK_INTERVAL = 20 // 1 second between work ticks

    fun assignTask(task: WorkerTask) {
        currentTask = task
        updateName()
    }

    fun tick(world: ServerWorld) {
        if (!isActive || !villager.isAlive) return

        tickCounter++
        if (tickCounter < WORK_INTERVAL) return
        tickCounter = 0

        val task = currentTask ?: return
        if (task.completed) return

        when (task.type) {
            TaskType.MINE -> tickMine(world, task)
            TaskType.CHOP -> tickChop(world, task)
            TaskType.FARM -> tickFarm(world, task)
            TaskType.GUARD -> tickGuard(world)
            TaskType.HUNT -> tickHunt(world, task)
            TaskType.FOLLOW -> tickFollow(world)
            TaskType.IDLE, TaskType.BUILD -> {}
        }
    }

    private fun tickMine(world: ServerWorld, task: WorkerTask) {
        val center = task.targetPos ?: villager.blockPos
        val radius = task.radius

        for (x in -radius..radius) {
            for (y in -radius..radius) {
                for (z in -radius..radius) {
                    val pos = center.add(x, y, z)
                    val state = world.getBlockState(pos)
                    val name = state.block.name.string.lowercase()
                    if (task.targetBlock != null && name.contains(task.targetBlock.lowercase())) {
                        // Navigate towards the block
                        villager.navigation.startMovingTo(pos.x.toDouble(), pos.y.toDouble(), pos.z.toDouble(), 1.0)
                        if (villager.squaredDistanceTo(pos.x.toDouble(), pos.y.toDouble(), pos.z.toDouble()) < 4.0) {
                            world.breakBlock(pos, true)
                            task.progress++
                            if (task.count > 0 && task.progress >= task.count) {
                                task.completed = true
                                updateName()
                            }
                            return
                        }
                        return
                    }
                }
            }
        }
    }

    private fun tickChop(world: ServerWorld, task: WorkerTask) {
        val center = task.targetPos ?: villager.blockPos
        val radius = task.radius

        var nearest: BlockPos? = null
        var nearestDist = Double.MAX_VALUE

        for (x in -radius..radius) {
            for (y in -2..10) {
                for (z in -radius..radius) {
                    val pos = center.add(x, y, z)
                    if (world.getBlockState(pos).isIn(BlockTags.LOGS)) {
                        val dist = villager.squaredDistanceTo(pos.x.toDouble(), pos.y.toDouble(), pos.z.toDouble())
                        if (dist < nearestDist) {
                            nearestDist = dist
                            nearest = pos
                        }
                    }
                }
            }
        }

        if (nearest == null) {
            task.completed = true
            updateName()
            return
        }

        villager.navigation.startMovingTo(nearest.x.toDouble(), nearest.y.toDouble(), nearest.z.toDouble(), 1.0)
        if (nearestDist < 4.0) {
            // Break tree (simplified - just the log column)
            var pos = nearest
            var broken = 0
            while (world.getBlockState(pos!!).isIn(BlockTags.LOGS) && broken < 20) {
                world.breakBlock(pos, true)
                pos = pos.up()
                broken++
                task.progress++
            }
            if (task.count > 0 && task.progress >= task.count) {
                task.completed = true
                updateName()
            }
        }
    }

    private fun tickFarm(world: ServerWorld, task: WorkerTask) {
        val center = task.targetPos ?: villager.blockPos
        val radius = task.radius

        for (x in -radius..radius) {
            for (y in -2..2) {
                for (z in -radius..radius) {
                    val pos = center.add(x, y, z)
                    val state = world.getBlockState(pos)
                    val block = state.block
                    if (block is CropBlock && block.isMature(state)) {
                        villager.navigation.startMovingTo(pos.x.toDouble(), pos.y.toDouble(), pos.z.toDouble(), 1.0)
                        if (villager.squaredDistanceTo(pos.x.toDouble(), pos.y.toDouble(), pos.z.toDouble()) < 4.0) {
                            world.breakBlock(pos, true)
                            // Replant
                            val seed = when (block) {
                                Blocks.WHEAT -> Blocks.WHEAT.defaultState
                                Blocks.CARROTS -> Blocks.CARROTS.defaultState
                                Blocks.POTATOES -> Blocks.POTATOES.defaultState
                                Blocks.BEETROOTS -> Blocks.BEETROOTS.defaultState
                                else -> null
                            }
                            if (seed != null) world.setBlockState(pos, seed)
                            task.progress++
                        }
                        return
                    }
                }
            }
        }
    }

    private fun tickGuard(world: ServerWorld) {
        val radius = 12.0
        val box = Box.of(villager.pos, radius * 2, radius, radius * 2)
        val hostiles = world.getEntitiesByClass(net.minecraft.entity.mob.HostileEntity::class.java, box) { true }
        val target = hostiles.minByOrNull { it.squaredDistanceTo(villager) }
        if (target != null) {
            villager.navigation.startMovingTo(target, 1.2)
            if (villager.squaredDistanceTo(target) < 4.0) {
                villager.tryAttack(target)
            }
        }
    }

    private fun tickHunt(world: ServerWorld, task: WorkerTask) {
        val radius = 16.0
        val box = Box.of(villager.pos, radius * 2, radius, radius * 2)
        val animals = world.getEntitiesByClass(net.minecraft.entity.passive.AnimalEntity::class.java, box) { true }
        val target = animals.minByOrNull { it.squaredDistanceTo(villager) }
        if (target != null) {
            villager.navigation.startMovingTo(target, 1.2)
            if (villager.squaredDistanceTo(target) < 4.0) {
                target.kill()
                task.progress++
                if (task.count > 0 && task.progress >= task.count) {
                    task.completed = true
                    updateName()
                }
            }
        } else {
            task.completed = true
            updateName()
        }
    }

    private fun tickFollow(world: ServerWorld) {
        val player = world.server?.playerManager?.playerList?.firstOrNull() ?: return
        val dist = villager.squaredDistanceTo(player)
        if (dist > 5.0 * 5.0) {
            villager.navigation.startMovingTo(player, 1.0)
        }
        if (dist > 32.0 * 32.0) {
            val tp = player.pos.add(3.0, 0.0, 3.0)
            villager.refreshPositionAndAngles(tp.x, tp.y, tp.z, player.yaw, 0f)
        }
    }

    fun updateName() {
        val task = currentTask
        val taskStr = if (task != null && !task.completed) {
            " - ${task.description}"
        } else if (task?.completed == true) {
            " - Done!"
        } else ""

        villager.customName = Text.literal("[${workerType.display} #$id]")
            .formatted(workerType.color)
            .append(Text.literal(taskStr).formatted(Formatting.WHITE))
        villager.isCustomNameVisible = true
    }

    fun despawn() {
        isActive = false
        villager.discard()
    }
}
