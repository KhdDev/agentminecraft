package com.music.claude.compat

import com.music.claude.ClaudeCompanionMod
import net.fabricmc.loader.api.FabricLoader

object ModCompat {

    data class DetectedMod(val id: String, val name: String, val version: String)

    private val detectedMods = mutableListOf<DetectedMod>()
    private val supportedMods = mapOf(
        "jei" to "Just Enough Items",
        "rei" to "Roughly Enough Items",
        "create" to "Create",
        "iris" to "Iris Shaders",
        "sodium" to "Sodium",
        "appleskin" to "AppleSkin",
        "waystones" to "Waystones",
        "journeymap" to "JourneyMap",
        "xaeros-minimap" to "Xaero's Minimap"
    )

    fun detectMods() {
        detectedMods.clear()
        val loader = FabricLoader.getInstance()

        for ((id, displayName) in supportedMods) {
            loader.getModContainer(id).ifPresent { container ->
                val version = container.metadata.version.friendlyString
                detectedMods.add(DetectedMod(id, displayName, version))
                ClaudeCompanionMod.logger.info("Detected compatible mod: $displayName v$version")
            }
        }

        if (detectedMods.isEmpty()) {
            ClaudeCompanionMod.logger.info("No supported companion mods detected.")
        }
    }

    fun isModLoaded(id: String): Boolean =
        detectedMods.any { it.id == id }

    fun getDetectedMods(): List<DetectedMod> = detectedMods.toList()

    fun getModsSummary(): String {
        if (detectedMods.isEmpty()) return "No companion mods detected."
        return detectedMods.joinToString(", ") { "${it.name} v${it.version}" }
    }

    fun getContextForClaude(): String {
        if (detectedMods.isEmpty()) return ""
        return buildString {
            appendLine("Detected mods:")
            for (mod in detectedMods) {
                appendLine("- ${mod.name} (${mod.id}) v${mod.version}")
                when (mod.id) {
                    "jei", "rei" -> appendLine("  → Can reference recipe lookups")
                    "create" -> appendLine("  → Create mod mechanics available")
                    "waystones" -> appendLine("  → Waystone teleportation available")
                }
            }
        }
    }
}
