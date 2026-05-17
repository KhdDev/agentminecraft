package com.music.claude

import com.music.claude.api.ClaudeApiClient
import com.music.claude.api.ContextBuilder
import com.music.claude.api.RateLimiter
import com.music.claude.compat.ModCompat
import com.music.claude.autonomy.AutonomyEngine
import com.music.claude.chat.ChatHandler
import com.music.claude.command.ClaudeCommands
import com.music.claude.config.ModConfig
import com.music.claude.entity.CompanionInventory
import com.music.claude.entity.CompanionManager
import com.music.claude.entity.worker.WorkerManager
import com.music.claude.item.ModItems
import com.music.claude.memory.LongTermMemory
import com.music.claude.memory.ShortTermMemory
import net.fabricmc.api.ModInitializer
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents
import org.slf4j.LoggerFactory

object ClaudeCompanionMod : ModInitializer {

    const val MOD_ID = "claude-companion"
    val logger = LoggerFactory.getLogger(MOD_ID)

    lateinit var config: ModConfig
    lateinit var apiClient: ClaudeApiClient
    lateinit var companionManager: CompanionManager
    lateinit var chatHandler: ChatHandler
    lateinit var memory: ShortTermMemory
    lateinit var companionInventory: CompanionInventory
    lateinit var workerManager: WorkerManager
    lateinit var autonomyEngine: AutonomyEngine
    lateinit var contextBuilder: ContextBuilder
    lateinit var rateLimiter: RateLimiter
    var longTermMemory: LongTermMemory? = null

    override fun onInitialize() {
        logger.info("Initializing Claude Companion...")

        config = ModConfig.load()
        apiClient = ClaudeApiClient(config)
        companionManager = CompanionManager()
        memory = ShortTermMemory(maxEntries = config.shortMemorySize)
        companionInventory = CompanionInventory()
        workerManager = WorkerManager()
        autonomyEngine = AutonomyEngine()
        contextBuilder = ContextBuilder()
        rateLimiter = RateLimiter()

        chatHandler = ChatHandler()
        chatHandler.register()

        ModItems.register()

        workerManager.registerTickHandler()
        autonomyEngine.registerTickHandler()

        // Detect compatible mods
        ModCompat.detectMods()

        CommandRegistrationCallback.EVENT.register { dispatcher, _, _ ->
            ClaudeCommands.register(dispatcher)
        }

        // Initialize long-term memory when a world loads
        ServerLifecycleEvents.SERVER_STARTED.register { server ->
            val worldName = server.saveProperties.levelName
            if (config.longMemoryEnabled) {
                longTermMemory = LongTermMemory(worldName)
                logger.info("Long-term memory loaded for world: $worldName")
            }
        }

        // Cleanup when server stops
        ServerLifecycleEvents.SERVER_STOPPING.register {
            workerManager.despawnAll()
            companionManager.despawnCompanion()
            apiClient.shutdown()
        }

        logger.info("Claude Companion initialized!")
    }
}
