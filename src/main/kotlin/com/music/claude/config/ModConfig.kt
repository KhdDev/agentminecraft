package com.music.claude.config

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import net.fabricmc.loader.api.FabricLoader
import java.nio.file.Files
import java.nio.file.Path

@Serializable
data class ModConfig(
    // General
    var apiKey: String = "",  // Google Gemini API key
    var companionName: String = "Gemini",
    var autonomyMode: AutonomyMode = AutonomyMode.ON_DEMAND,
    var language: String = "auto",

    // Mortality & Needs
    var mortalityMode: MortalityMode = MortalityMode.INVINCIBLE,
    var hungerEnabled: Boolean = false,
    var fatigueEnabled: Boolean = false,
    var hasOwnInventory: Boolean = true,

    // Behavior
    var defaultBehavior: BehaviorMode = BehaviorMode.FOLLOW,
    var followDistance: Double = 4.0,
    var aggressivity: Aggressivity = Aggressivity.DEFENSIVE,

    // Workers
    var maxWorkers: Int = 3,
    var workersEnabled: Boolean = true,

    // Communication
    var chatMcEnabled: Boolean = true,
    var chatCustomEnabled: Boolean = false,
    var voiceEnabled: Boolean = false,

    // API
    var monthlyBudgetUsd: Double = 50.0,
    var economicMode: Boolean = false,

    // Memory
    var shortMemoryEnabled: Boolean = true,
    var longMemoryEnabled: Boolean = false,
    var shortMemorySize: Int = 50
) {
    companion object {
        private val json = Json {
            prettyPrint = true
            ignoreUnknownKeys = true
            encodeDefaults = true
        }

        private fun configPath(): Path =
            FabricLoader.getInstance().configDir.resolve("claude-companion.json")

        fun load(): ModConfig {
            val path = configPath()
            return if (Files.exists(path)) {
                try {
                    json.decodeFromString(serializer(), Files.readString(path))
                } catch (e: Exception) {
                    ModConfig().also { it.save() }
                }
            } else {
                ModConfig().also { it.save() }
            }
        }
    }

    fun save() {
        val path = configPath()
        Files.createDirectories(path.parent)
        Files.writeString(path, json.encodeToString(serializer(), this))
    }

    fun hasApiKey(): Boolean = apiKey.isNotBlank()
}

@Serializable
enum class AutonomyMode(val display: String) {
    ON_DEMAND("Sur demande"),
    SMART_INITIATIVE("Initiative intelligente"),
    AUTO_PILOT("Auto-pilot")
}

@Serializable
enum class MortalityMode(val display: String) {
    INVINCIBLE("Invincible"),
    MORTAL_RESPAWN("Mortel (respawn auto)"),
    MORTAL_PERMANENT("Mortel (définitif)")
}

@Serializable
enum class BehaviorMode(val display: String) {
    FOLLOW("Suivre le joueur"),
    GUARD("Garder la position"),
    AUTONOMOUS("Autonome")
}

@Serializable
enum class Aggressivity(val display: String) {
    PASSIVE("Passif"),
    DEFENSIVE("Défensif"),
    AGGRESSIVE("Agressif")
}
