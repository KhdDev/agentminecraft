package com.music.claude.memory

import kotlinx.serialization.Serializable

class ShortTermMemory(private val maxEntries: Int = 50) {

    private val entries = ArrayDeque<MemoryEntry>()

    fun addPlayerMessage(message: String) {
        add(MemoryEntry(role = "player", content = message))
    }

    fun addCompanionMessage(message: String) {
        add(MemoryEntry(role = "companion", content = message))
    }

    fun addAction(action: String, result: String) {
        add(MemoryEntry(role = "action", content = "$action → $result"))
    }

    fun addEvent(event: String) {
        add(MemoryEntry(role = "event", content = event))
    }

    private fun add(entry: MemoryEntry) {
        entries.addLast(entry)
        while (entries.size > maxEntries) {
            entries.removeFirst()
        }
    }

    fun toContextString(): String {
        if (entries.isEmpty()) return "No conversation history yet."
        return entries.joinToString("\n") { entry ->
            when (entry.role) {
                "player" -> "[Player] ${entry.content}"
                "companion" -> "[You] ${entry.content}"
                "action" -> "[Action] ${entry.content}"
                "event" -> "[Event] ${entry.content}"
                else -> entry.content
            }
        }
    }

    fun clear() {
        entries.clear()
    }

    fun size(): Int = entries.size
}

@Serializable
data class MemoryEntry(
    val role: String,
    val content: String,
    val timestamp: Long = System.currentTimeMillis()
)
