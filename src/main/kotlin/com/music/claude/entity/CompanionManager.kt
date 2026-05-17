package com.music.claude.entity

import com.music.claude.ClaudeCompanionMod
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents
import net.minecraft.entity.EntityType
import net.minecraft.entity.passive.VillagerEntity
import net.minecraft.server.network.ServerPlayerEntity
import net.minecraft.server.world.ServerWorld
import net.minecraft.text.Text
import net.minecraft.util.math.Vec3d

class CompanionManager {

    private var companionEntity: VillagerEntity? = null
    private var isSpawned = false

    fun spawnCompanion(player: ServerPlayerEntity) {
        if (isSpawned) return

        val world = player.world as? ServerWorld ?: return
        val pos = player.pos.add(2.0, 0.0, 0.0)

        val villager = VillagerEntity(EntityType.VILLAGER, world)
        villager.refreshPositionAndAngles(pos.x, pos.y, pos.z, player.yaw, 0f)
        villager.customName = Text.literal(ClaudeCompanionMod.config.companionName)
        villager.isCustomNameVisible = true
        villager.isInvulnerable = true
        villager.isAiDisabled = false
        villager.isSilent = true

        world.spawnEntity(villager)
        companionEntity = villager
        isSpawned = true

        // Register tick handler for following
        registerFollowBehavior()

        ClaudeCompanionMod.logger.info("Companion spawned at ${pos.x}, ${pos.y}, ${pos.z}")
    }

    fun despawnCompanion() {
        companionEntity?.discard()
        companionEntity = null
        isSpawned = false
    }

    fun isAlive(): Boolean = isSpawned && companionEntity?.isAlive == true

    fun getEntity(): VillagerEntity? = companionEntity

    private fun registerFollowBehavior() {
        ServerTickEvents.END_SERVER_TICK.register { server ->
            val entity = companionEntity ?: return@register
            if (!entity.isAlive) {
                isSpawned = false
                companionEntity = null
                return@register
            }

            val player = server.playerManager.playerList.firstOrNull() ?: return@register
            val followDistance = ClaudeCompanionMod.config.followDistance

            val distance = entity.squaredDistanceTo(player)
            if (distance > followDistance * followDistance) {
                // Teleport if too far (>32 blocks)
                if (distance > 32.0 * 32.0) {
                    val tp = player.pos.add(2.0, 0.0, 2.0)
                    entity.refreshPositionAndAngles(tp.x, tp.y, tp.z, player.yaw, 0f)
                } else {
                    // Walk towards player using navigation
                    entity.navigation.startMovingTo(player, 1.0)
                }
            }
        }
    }
}
