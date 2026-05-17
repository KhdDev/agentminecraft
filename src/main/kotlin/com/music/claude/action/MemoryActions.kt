package com.music.claude.action

import com.music.claude.ClaudeCompanionMod
import com.music.claude.api.ToolCall
import kotlinx.serialization.json.*
import net.minecraft.server.network.ServerPlayerEntity
import net.minecraft.text.Text
import net.minecraft.util.Formatting

class MemoryActions {

    fun getToolDefinitions(): List<JsonObject> = listOf(
        rememberFactTool(),
        forgetFactTool(),
        saveLocationTool(),
        getLocationTool(),
        addProjectTool(),
        updateProjectTool(),
        recallMemoryTool()
    )

    fun execute(toolCall: ToolCall, player: ServerPlayerEntity): String {
        return when (toolCall.name) {
            "remember_fact" -> rememberFact(player, toolCall.input)
            "forget_fact" -> forgetFact(player, toolCall.input)
            "save_location" -> saveLocation(player, toolCall.input)
            "get_location" -> getLocation(player, toolCall.input)
            "add_project" -> addProject(player, toolCall.input)
            "update_project" -> updateProject(player, toolCall.input)
            "recall_memory" -> recallMemory(player)
            else -> "Unknown memory action."
        }
    }

    private fun rememberFact(player: ServerPlayerEntity, input: JsonObject): String {
        val fact = input["fact"]?.jsonPrimitive?.contentOrNull ?: return "Missing fact."
        val longMem = ClaudeCompanionMod.longTermMemory ?: return "Long-term memory not initialized."
        longMem.addFact(fact)
        sendMsg(player, "I'll remember that: $fact")
        return "Fact saved."
    }

    private fun forgetFact(player: ServerPlayerEntity, input: JsonObject): String {
        val keyword = input["keyword"]?.jsonPrimitive?.contentOrNull ?: return "Missing keyword."
        val longMem = ClaudeCompanionMod.longTermMemory ?: return "Long-term memory not initialized."
        return if (longMem.removeFact(keyword)) {
            sendMsg(player, "Forgot facts about: $keyword")
            "Facts removed."
        } else {
            sendMsg(player, "No facts found matching: $keyword")
            "No matching facts."
        }
    }

    private fun saveLocation(player: ServerPlayerEntity, input: JsonObject): String {
        val name = input["name"]?.jsonPrimitive?.contentOrNull ?: return "Missing name."
        val desc = input["description"]?.jsonPrimitive?.contentOrNull ?: ""
        val x = input["x"]?.jsonPrimitive?.intOrNull ?: player.blockPos.x
        val y = input["y"]?.jsonPrimitive?.intOrNull ?: player.blockPos.y
        val z = input["z"]?.jsonPrimitive?.intOrNull ?: player.blockPos.z

        val longMem = ClaudeCompanionMod.longTermMemory ?: return "Long-term memory not initialized."
        longMem.addLocation(name, x, y, z, desc)
        sendMsg(player, "Location saved: $name (x=$x, y=$y, z=$z)")
        return "Location '$name' saved at $x, $y, $z."
    }

    private fun getLocation(player: ServerPlayerEntity, input: JsonObject): String {
        val name = input["name"]?.jsonPrimitive?.contentOrNull ?: return "Missing name."
        val longMem = ClaudeCompanionMod.longTermMemory ?: return "Long-term memory not initialized."
        val loc = longMem.getLocation(name)
        return if (loc != null) {
            sendMsg(player, "${loc.name}: x=${loc.x}, y=${loc.y}, z=${loc.z} ${loc.description}")
            "Location: ${loc.name} at ${loc.x}, ${loc.y}, ${loc.z}"
        } else {
            sendMsg(player, "Unknown location: $name")
            "Location not found."
        }
    }

    private fun addProject(player: ServerPlayerEntity, input: JsonObject): String {
        val name = input["name"]?.jsonPrimitive?.contentOrNull ?: return "Missing name."
        val desc = input["description"]?.jsonPrimitive?.contentOrNull ?: ""
        val longMem = ClaudeCompanionMod.longTermMemory ?: return "Long-term memory not initialized."
        longMem.addProject(name, desc)
        sendMsg(player, "Project added: $name")
        return "Project '$name' created."
    }

    private fun updateProject(player: ServerPlayerEntity, input: JsonObject): String {
        val name = input["name"]?.jsonPrimitive?.contentOrNull ?: return "Missing name."
        val status = input["status"]?.jsonPrimitive?.contentOrNull ?: return "Missing status."
        val longMem = ClaudeCompanionMod.longTermMemory ?: return "Long-term memory not initialized."
        longMem.updateProject(name, status)
        sendMsg(player, "Project '$name' updated: $status")
        return "Project updated."
    }

    private fun recallMemory(player: ServerPlayerEntity): String {
        val longMem = ClaudeCompanionMod.longTermMemory
        if (longMem == null) {
            sendMsg(player, "Long-term memory not active.")
            return "Memory not initialized."
        }
        val summary = longMem.toContextString()
        if (summary.isBlank()) {
            sendMsg(player, "No long-term memories yet.")
            return "Empty memory."
        }
        sendMsg(player, summary)
        return summary
    }

    private fun sendMsg(player: ServerPlayerEntity, message: String) {
        player.sendMessage(
            Text.literal("[${ClaudeCompanionMod.config.companionName}] ")
                .formatted(Formatting.GOLD)
                .append(Text.literal(message).formatted(Formatting.WHITE)),
            false
        )
    }

    // ====== TOOL DEFINITIONS ======

    private fun rememberFactTool() = buildJsonObject {
        put("name", "remember_fact")
        put("description", "Save an important fact to long-term memory (persists between sessions).")
        putJsonObject("input_schema") {
            put("type", "object")
            putJsonObject("properties") {
                putJsonObject("fact") { put("type", "string"); put("description", "The fact to remember") }
            }
            putJsonArray("required") { add("fact") }
        }
    }

    private fun forgetFactTool() = buildJsonObject {
        put("name", "forget_fact")
        put("description", "Remove facts matching a keyword from long-term memory.")
        putJsonObject("input_schema") {
            put("type", "object")
            putJsonObject("properties") {
                putJsonObject("keyword") { put("type", "string"); put("description", "Keyword to match facts to remove") }
            }
            putJsonArray("required") { add("keyword") }
        }
    }

    private fun saveLocationTool() = buildJsonObject {
        put("name", "save_location")
        put("description", "Save a named location to long-term memory. Uses player's position if coordinates omitted.")
        putJsonObject("input_schema") {
            put("type", "object")
            putJsonObject("properties") {
                putJsonObject("name") { put("type", "string"); put("description", "Location name (e.g. 'main base', 'diamond mine')") }
                putJsonObject("description") { put("type", "string") }
                putJsonObject("x") { put("type", "integer") }
                putJsonObject("y") { put("type", "integer") }
                putJsonObject("z") { put("type", "integer") }
            }
            putJsonArray("required") { add("name") }
        }
    }

    private fun getLocationTool() = buildJsonObject {
        put("name", "get_location")
        put("description", "Retrieve a saved location from long-term memory.")
        putJsonObject("input_schema") {
            put("type", "object")
            putJsonObject("properties") {
                putJsonObject("name") { put("type", "string"); put("description", "Location name to look up") }
            }
            putJsonArray("required") { add("name") }
        }
    }

    private fun addProjectTool() = buildJsonObject {
        put("name", "add_project")
        put("description", "Track a new project in long-term memory (e.g. 'building a castle', 'farming operation').")
        putJsonObject("input_schema") {
            put("type", "object")
            putJsonObject("properties") {
                putJsonObject("name") { put("type", "string") }
                putJsonObject("description") { put("type", "string") }
            }
            putJsonArray("required") { add("name"); add("description") }
        }
    }

    private fun updateProjectTool() = buildJsonObject {
        put("name", "update_project")
        put("description", "Update the status of a tracked project.")
        putJsonObject("input_schema") {
            put("type", "object")
            putJsonObject("properties") {
                putJsonObject("name") { put("type", "string") }
                putJsonObject("status") { put("type", "string"); put("description", "New status: 'active', 'paused', 'completed'") }
            }
            putJsonArray("required") { add("name"); add("status") }
        }
    }

    private fun recallMemoryTool() = buildJsonObject {
        put("name", "recall_memory")
        put("description", "Recall all long-term memories: facts, locations, projects, player profile.")
        putJsonObject("input_schema") {
            put("type", "object")
            putJsonObject("properties") {}
            putJsonArray("required") {}
        }
    }
}
