package com.music.claude.entity.worker

import com.music.claude.ClaudeCompanionMod
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents
import net.minecraft.entity.EntityType
import net.minecraft.entity.passive.VillagerEntity
import net.minecraft.server.network.ServerPlayerEntity
import net.minecraft.server.world.ServerWorld
import net.minecraft.text.Text
import net.minecraft.util.Formatting

class WorkerManager {

    private val workers = mutableListOf<WorkerEntity>()
    private var nextId = 1

    fun spawnWorker(player: ServerPlayerEntity, type: WorkerType): WorkerEntity? {
        val maxWorkers = ClaudeCompanionMod.config.maxWorkers
        if (workers.size >= maxWorkers) return null

        val world = player.world as? ServerWorld ?: return null
        val offset = workers.size + 1
        val pos = player.pos.add(offset * 2.0, 0.0, offset * 2.0)

        val villager = VillagerEntity(EntityType.VILLAGER, world)
        villager.refreshPositionAndAngles(pos.x, pos.y, pos.z, player.yaw, 0f)
        villager.isInvulnerable = true
        villager.isSilent = true

        world.spawnEntity(villager)

        val worker = WorkerEntity(type, villager, nextId++)
        worker.updateName()
        workers.add(worker)

        ClaudeCompanionMod.logger.info("Spawned ${type.display} worker #${worker.id}")
        return worker
    }

    fun despawnWorker(id: Int): Boolean {
        val worker = workers.find { it.id == id } ?: return false
        worker.despawn()
        workers.remove(worker)
        return true
    }

    fun despawnAll() {
        workers.forEach { it.despawn() }
        workers.clear()
    }

    fun getWorkers(): List<WorkerEntity> = workers.toList()

    fun getWorker(id: Int): WorkerEntity? = workers.find { it.id == id }

    fun activeCount(): Int = workers.count { it.isActive }

    fun assignTask(workerId: Int, task: WorkerTask): Boolean {
        val worker = getWorker(workerId) ?: return false
        worker.assignTask(task)
        return true
    }

    fun registerTickHandler() {
        ServerTickEvents.END_SERVER_TICK.register { server ->
            val world = server.overworld
            // Clean dead workers
            workers.removeAll { worker ->
                if (!worker.villager.isAlive) {
                    worker.isActive = false
                    true
                } else false
            }
            // Tick all active workers
            workers.forEach { it.tick(world) }
        }
    }

    fun getStatusSummary(): String {
        if (workers.isEmpty()) return "No workers active."
        return workers.joinToString("\n") { w ->
            val task = w.currentTask
            val taskStr = if (task != null && !task.completed) {
                "${task.description} (${task.progressPercent()}%)"
            } else if (task?.completed == true) {
                "Completed: ${task.description}"
            } else "Idle"
            "${w.workerType.display} #${w.id}: $taskStr"
        }
    }
}
