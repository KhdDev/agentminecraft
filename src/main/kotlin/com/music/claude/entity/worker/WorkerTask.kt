package com.music.claude.entity.worker

import net.minecraft.util.math.BlockPos

data class WorkerTask(
    val type: TaskType,
    val description: String,
    val targetPos: BlockPos? = null,
    val targetBlock: String? = null,
    val radius: Int = 8,
    val count: Int = -1,
    var progress: Int = 0,
    var maxProgress: Int = 0,
    var completed: Boolean = false
) {
    fun progressPercent(): Int {
        if (maxProgress <= 0) return 0
        return (progress * 100 / maxProgress).coerceIn(0, 100)
    }
}

enum class TaskType {
    MINE,
    CHOP,
    FARM,
    GUARD,
    HUNT,
    BUILD,
    FOLLOW,
    IDLE
}
