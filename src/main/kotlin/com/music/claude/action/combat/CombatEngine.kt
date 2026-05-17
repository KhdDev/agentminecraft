package com.music.claude.action.combat

import com.music.claude.ClaudeCompanionMod
import com.music.claude.entity.worker.WorkerEntity
import net.minecraft.entity.LivingEntity
import net.minecraft.entity.mob.HostileEntity
import net.minecraft.server.network.ServerPlayerEntity
import net.minecraft.server.world.ServerWorld
import net.minecraft.text.Text
import net.minecraft.util.Formatting
import net.minecraft.util.math.Box

class CombatEngine {

    enum class Formation(val display: String) {
        SURROUND("Surround"),
        LINE("Line"),
        FOCUS_FIRE("Focus Fire"),
        PROTECT_PLAYER("Protect Player")
    }

    fun scanThreats(player: ServerPlayerEntity, radius: Double = 24.0): List<ThreatInfo> {
        val world = player.world as? ServerWorld ?: return emptyList()
        val box = Box.of(player.pos, radius * 2, radius, radius * 2)
        val hostiles = world.getEntitiesByClass(HostileEntity::class.java, box) { it.isAlive }

        return hostiles.map { hostile ->
            ThreatInfo(
                entity = hostile,
                name = hostile.type.name.string,
                distance = hostile.distanceTo(player).toDouble(),
                health = hostile.health.toDouble()
            )
        }.sortedBy { it.distance }
    }

    fun coordinateAttack(
        player: ServerPlayerEntity,
        formation: Formation,
        targetName: String? = null
    ): String {
        val world = player.world as? ServerWorld ?: return "Cannot access world."
        val workers = ClaudeCompanionMod.workerManager.getWorkers()
        val threats = scanThreats(player)

        if (threats.isEmpty()) return "No threats detected nearby."
        if (workers.isEmpty()) return "No workers available for combat."

        val targets = if (targetName != null) {
            threats.filter { it.name.lowercase().contains(targetName.lowercase()) }
        } else threats

        if (targets.isEmpty()) return "No matching targets found."

        return when (formation) {
            Formation.FOCUS_FIRE -> focusFire(workers, targets.first(), world)
            Formation.SURROUND -> surround(workers, targets.first(), world)
            Formation.LINE -> lineFormation(workers, player, targets, world)
            Formation.PROTECT_PLAYER -> protectPlayer(workers, player, world)
        }
    }

    fun attackEntity(player: ServerPlayerEntity, targetName: String): String {
        val world = player.world as? ServerWorld ?: return "Cannot access world."
        val radius = 16.0
        val box = Box.of(player.pos, radius * 2, radius, radius * 2)

        val entities = world.getEntitiesByClass(LivingEntity::class.java, box) { entity ->
            entity.isAlive && entity != player &&
            entity.type.name.string.lowercase().contains(targetName.lowercase())
        }

        val target = entities.minByOrNull { it.distanceTo(player) }
            ?: return "No $targetName found nearby."

        // Get companion entity to attack
        val companion = ClaudeCompanionMod.companionManager.getEntity()
        if (companion != null) {
            companion.navigation.startMovingTo(target, 1.5)
        }

        // Also send workers
        val workers = ClaudeCompanionMod.workerManager.getWorkers()
        for (worker in workers) {
            worker.villager.navigation.startMovingTo(target, 1.5)
        }

        // Direct damage
        target.damage(world.damageSources.playerAttack(player), 6f)

        return "Attacking ${target.type.name.string}! (${target.health} HP remaining)"
    }

    private fun focusFire(workers: List<WorkerEntity>, target: ThreatInfo, world: ServerWorld): String {
        var damage = 0f
        for (worker in workers) {
            worker.villager.navigation.startMovingTo(target.entity, 1.5)
            if (worker.villager.squaredDistanceTo(target.entity) < 6.0) {
                target.entity.damage(world.damageSources.generic(), 4f)
                damage += 4f
            }
        }
        return "Focus fire on ${target.name}! ${workers.size} workers attacking. Dealt $damage damage."
    }

    private fun surround(workers: List<WorkerEntity>, target: ThreatInfo, world: ServerWorld): String {
        val targetPos = target.entity.pos
        val angleStep = 360.0 / workers.size

        for ((i, worker) in workers.withIndex()) {
            val angle = Math.toRadians(angleStep * i)
            val offsetX = Math.cos(angle) * 3.0
            val offsetZ = Math.sin(angle) * 3.0
            worker.villager.navigation.startMovingTo(
                targetPos.x + offsetX, targetPos.y, targetPos.z + offsetZ, 1.2
            )
        }
        return "Workers surrounding ${target.name} in formation."
    }

    private fun lineFormation(
        workers: List<WorkerEntity>,
        player: ServerPlayerEntity,
        targets: List<ThreatInfo>,
        world: ServerWorld
    ): String {
        val playerPos = player.pos
        val targetPos = targets.first().entity.pos
        val dirX = targetPos.x - playerPos.x
        val dirZ = targetPos.z - playerPos.z
        val len = Math.sqrt(dirX * dirX + dirZ * dirZ)
        val perpX = -dirZ / len
        val perpZ = dirX / len

        val halfWidth = workers.size / 2.0
        for ((i, worker) in workers.withIndex()) {
            val offset = (i - halfWidth) * 2.0
            val x = playerPos.x + dirX * 0.5 + perpX * offset
            val z = playerPos.z + dirZ * 0.5 + perpZ * offset
            worker.villager.navigation.startMovingTo(x, playerPos.y, z, 1.2)
        }
        return "Workers in line formation facing threats."
    }

    private fun protectPlayer(workers: List<WorkerEntity>, player: ServerPlayerEntity, world: ServerWorld): String {
        val radius = 3.0
        val angleStep = 360.0 / workers.size

        for ((i, worker) in workers.withIndex()) {
            val angle = Math.toRadians(angleStep * i)
            val x = player.pos.x + Math.cos(angle) * radius
            val z = player.pos.z + Math.sin(angle) * radius
            worker.villager.navigation.startMovingTo(x, player.pos.y, z, 1.0)
        }

        // Attack any threats that come close
        val threats = scanThreats(player, 8.0)
        for (threat in threats) {
            val nearest = workers.minByOrNull { it.villager.squaredDistanceTo(threat.entity) }
            if (nearest != null && nearest.villager.squaredDistanceTo(threat.entity) < 5.0) {
                nearest.villager.tryAttack(threat.entity)
            }
        }
        return "Workers protecting player in circle formation. ${threats.size} threats nearby."
    }
}

data class ThreatInfo(
    val entity: HostileEntity,
    val name: String,
    val distance: Double,
    val health: Double
)
