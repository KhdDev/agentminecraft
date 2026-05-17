package com.music.claude.entity.worker

import net.minecraft.util.Formatting

enum class WorkerType(val display: String, val color: Formatting) {
    MINER("Miner", Formatting.GRAY),
    LUMBERJACK("Lumberjack", Formatting.DARK_GREEN),
    FARMER("Farmer", Formatting.GREEN),
    GUARD("Guard", Formatting.RED),
    HUNTER("Hunter", Formatting.DARK_RED),
    BUILDER("Builder", Formatting.AQUA),
    GENERIC("Worker", Formatting.WHITE)
}
