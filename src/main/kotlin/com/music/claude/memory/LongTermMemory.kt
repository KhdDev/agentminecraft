package com.music.claude.memory

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import net.fabricmc.loader.api.FabricLoader
import java.nio.file.Files
import java.nio.file.Path

class LongTermMemory(private val worldName: String) {

    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true; encodeDefaults = true }
    private var data = LongTermData()

    init {
        load()
    }

    // ====== FACTS ======

    fun addFact(fact: String) {
        if (data.facts.any { it.content == fact }) return
        data.facts.add(Fact(content = fact))
        save()
    }

    fun removeFact(keyword: String): Boolean {
        val removed = data.facts.removeAll { it.content.contains(keyword, ignoreCase = true) }
        if (removed) save()
        return removed
    }

    // ====== LOCATIONS ======

    fun addLocation(name: String, x: Int, y: Int, z: Int, description: String = "") {
        data.locations.removeAll { it.name.equals(name, ignoreCase = true) }
        data.locations.add(SavedLocation(name = name, x = x, y = y, z = z, description = description))
        save()
    }

    fun getLocation(name: String): SavedLocation? =
        data.locations.find { it.name.contains(name, ignoreCase = true) }

    fun removeLocation(name: String): Boolean {
        val removed = data.locations.removeAll { it.name.equals(name, ignoreCase = true) }
        if (removed) save()
        return removed
    }

    // ====== PROJECTS ======

    fun addProject(name: String, description: String) {
        data.projects.removeAll { it.name.equals(name, ignoreCase = true) }
        data.projects.add(Project(name = name, description = description))
        save()
    }

    fun updateProject(name: String, status: String) {
        data.projects.find { it.name.equals(name, ignoreCase = true) }?.let {
            it.status = status
            it.updatedAt = System.currentTimeMillis()
            save()
        }
    }

    fun removeProject(name: String): Boolean {
        val removed = data.projects.removeAll { it.name.equals(name, ignoreCase = true) }
        if (removed) save()
        return removed
    }

    // ====== PLAYER PROFILE ======

    fun updatePlayerProfile(key: String, value: String) {
        data.playerProfile[key] = value
        save()
    }

    fun getPlayerProfile(): Map<String, String> = data.playerProfile.toMap()

    // ====== PLAY STYLE ADAPTATION ======

    fun recordAction(action: String) {
        val category = categorizeAction(action)
        data.actionCounts[category] = (data.actionCounts[category] ?: 0) + 1
        save()
    }

    fun getPlayStyle(): String {
        if (data.actionCounts.isEmpty()) return "Unknown"
        val sorted = data.actionCounts.entries.sortedByDescending { it.value }
        val total = sorted.sumOf { it.value }.toFloat()
        return sorted.take(3).joinToString(", ") { (cat, count) ->
            "$cat (${(count / total * 100).toInt()}%)"
        }
    }

    fun getDominantStyle(): String {
        if (data.actionCounts.isEmpty()) return "explorer"
        return data.actionCounts.maxByOrNull { it.value }?.key ?: "explorer"
    }

    private fun categorizeAction(action: String): String {
        val lower = action.lowercase()
        return when {
            lower.contains("mine") || lower.contains("dig") -> "miner"
            lower.contains("build") || lower.contains("place") || lower.contains("fill") -> "builder"
            lower.contains("attack") || lower.contains("combat") || lower.contains("hunt") -> "fighter"
            lower.contains("farm") || lower.contains("harvest") || lower.contains("breed") -> "farmer"
            lower.contains("explore") || lower.contains("scan") || lower.contains("map") -> "explorer"
            lower.contains("craft") || lower.contains("smelt") || lower.contains("brew") -> "crafter"
            else -> "general"
        }
    }

    // ====== CONTEXT FOR PROMPTS ======

    fun toContextString(): String = buildString {
        if (data.facts.isNotEmpty()) {
            appendLine("Known facts:")
            data.facts.takeLast(10).forEach { appendLine("- ${it.content}") }
        }
        if (data.locations.isNotEmpty()) {
            appendLine("Known locations:")
            data.locations.forEach { appendLine("- ${it.name}: x=${it.x} y=${it.y} z=${it.z} ${it.description}") }
        }
        if (data.projects.isNotEmpty()) {
            appendLine("Active projects:")
            data.projects.filter { it.status != "completed" }.forEach {
                appendLine("- ${it.name}: ${it.description} [${it.status}]")
            }
        }
        if (data.playerProfile.isNotEmpty()) {
            appendLine("Player profile:")
            data.playerProfile.forEach { (k, v) -> appendLine("- $k: $v") }
        }
        val style = getPlayStyle()
        if (style != "Unknown") {
            appendLine("Player play style: $style")
        }
    }

    fun getSummary(): String = buildString {
        append("Facts: ${data.facts.size}, ")
        append("Locations: ${data.locations.size}, ")
        append("Projects: ${data.projects.size}, ")
        append("Style: ${getDominantStyle()}")
    }

    // ====== PERSISTENCE ======

    private fun getStoragePath(): Path {
        val configDir = FabricLoader.getInstance().configDir
        return configDir.resolve("claude-companion").resolve("worlds").resolve(worldName).resolve("memory.json")
    }

    private fun load() {
        val path = getStoragePath()
        if (Files.exists(path)) {
            try {
                data = json.decodeFromString(LongTermData.serializer(), Files.readString(path))
            } catch (e: Exception) {
                data = LongTermData()
            }
        }
    }

    private fun save() {
        val path = getStoragePath()
        Files.createDirectories(path.parent)
        Files.writeString(path, json.encodeToString(LongTermData.serializer(), data))
    }

    fun clearAll() {
        data = LongTermData()
        save()
    }
}

@Serializable
data class LongTermData(
    val facts: MutableList<Fact> = mutableListOf(),
    val locations: MutableList<SavedLocation> = mutableListOf(),
    val projects: MutableList<Project> = mutableListOf(),
    val playerProfile: MutableMap<String, String> = mutableMapOf(),
    val actionCounts: MutableMap<String, Int> = mutableMapOf()
)

@Serializable
data class Fact(
    val content: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
data class SavedLocation(
    val name: String,
    val x: Int,
    val y: Int,
    val z: Int,
    val description: String = ""
)

@Serializable
data class Project(
    val name: String,
    val description: String,
    var status: String = "active",
    val createdAt: Long = System.currentTimeMillis(),
    var updatedAt: Long = System.currentTimeMillis()
)
