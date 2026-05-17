package com.music.claude.action

import com.music.claude.ClaudeCompanionMod
import com.music.claude.action.building.BuildEngine
import com.music.claude.action.combat.CombatEngine
import com.music.claude.action.crafting.CraftingEngine
import com.music.claude.action.redstone.RedstoneEngine
import com.music.claude.api.CompanionApi
import com.music.claude.api.ToolCall
import com.music.claude.entity.worker.TaskType
import com.music.claude.entity.worker.WorkerTask
import com.music.claude.entity.worker.WorkerType
import kotlinx.serialization.json.*
import net.minecraft.block.BlockState
import net.minecraft.block.CropBlock
import net.minecraft.block.Blocks
import net.minecraft.entity.passive.*
import net.minecraft.entity.mob.HostileEntity
import net.minecraft.item.Items
import net.minecraft.registry.tag.BlockTags
import net.minecraft.server.network.ServerPlayerEntity
import net.minecraft.server.world.ServerWorld
import net.minecraft.text.Text
import net.minecraft.util.Formatting
import net.minecraft.util.math.BlockPos
import net.minecraft.util.math.Box

class ActionExecutor {

    private val buildEngine = BuildEngine()
    private val combatEngine = CombatEngine()
    private val craftingEngine = CraftingEngine()
    private val redstoneEngine = RedstoneEngine()
    private val memoryActions = MemoryActions()

    fun getToolDefinitions(): List<JsonObject> {
        return listOf(
            chopTreeTool(),
            mineBlockTool(),
            harvestCropsTool(),
            huntAnimalsTool(),
            giveInventoryTool(),
            showInventoryTool(),
            spawnWorkerTool(),
            assignWorkerTaskTool(),
            despawnWorkerTool(),
            listWorkersTool(),
            startMissionTool(),
            stopMissionTool(),
            buildTemplateTool(),
            placeBlockTool(),
            fillAreaTool(),
            copyStructureTool(),
            buildCustomTool(),
            attackEntityTool(),
            scanThreatsTool(),
            coordinateAttackTool(),
            smeltItemTool(),
            collectFurnaceTool(),
            enchantItemTool(),
            brewPotionTool(),
            addBottlesTool(),
            buildRedstoneTool()
        ) + memoryActions.getToolDefinitions() + CompanionApi.getToolDefinitions()
    }

    fun execute(toolCall: ToolCall, player: ServerPlayerEntity): String {
        return when (toolCall.name) {
            "chop_tree" -> chopTree(player)
            "mine_block" -> mineBlock(player, toolCall.input)
            "harvest_crops" -> harvestCrops(player)
            "hunt_animals" -> huntAnimals(player, toolCall.input)
            "give_inventory" -> giveInventory(player)
            "show_inventory" -> showInventory(player)
            "spawn_worker" -> spawnWorker(player, toolCall.input)
            "assign_worker_task" -> assignWorkerTask(player, toolCall.input)
            "despawn_worker" -> despawnWorker(player, toolCall.input)
            "list_workers" -> listWorkers(player)
            "start_mission" -> startMission(player, toolCall.input)
            "stop_mission" -> stopMission(player)
            "build_template" -> buildTemplate(player, toolCall.input)
            "place_block" -> placeBlock(player, toolCall.input)
            "fill_area" -> fillArea(player, toolCall.input)
            "copy_structure" -> copyStructure(player, toolCall.input)
            "build_custom" -> buildCustom(player, toolCall.input)
            "attack_entity" -> attackEntity(player, toolCall.input)
            "scan_threats" -> scanThreats(player)
            "coordinate_attack" -> coordinateAttack(player, toolCall.input)
            "remember_fact", "forget_fact", "save_location", "get_location",
            "add_project", "update_project", "recall_memory" -> memoryActions.execute(toolCall, player)
            "smelt_item" -> smeltItem(player, toolCall.input)
            "collect_furnace" -> collectFurnace(player)
            "enchant_item" -> enchantItem(player, toolCall.input)
            "brew_potion" -> brewPotion(player, toolCall.input)
            "add_bottles" -> addBottles(player)
            "build_redstone" -> buildRedstone(player, toolCall.input)
            else -> {
                // Check custom tools from public API
                if (CompanionApi.isCustomTool(toolCall.name)) {
                    val inputMap = toolCall.input.entries.associate { (k, v) -> k to v.toString() }
                    val result = CompanionApi.executeTool(toolCall.name, player, inputMap)
                    sendAction(player, result)
                    return result
                }
                sendAction(player, "I don't know how to do that yet.")
                "Unknown action: ${toolCall.name}"
            }
        }
    }

    // ====== CHOP TREE ======

    private fun chopTree(player: ServerPlayerEntity): String {
        val world = player.world as? ServerWorld ?: return "Cannot access world."
        val searchRadius = 8

        val playerPos = player.blockPos
        var nearestLog: BlockPos? = null
        var nearestDist = Double.MAX_VALUE

        for (x in -searchRadius..searchRadius) {
            for (y in -2..10) {
                for (z in -searchRadius..searchRadius) {
                    val pos = playerPos.add(x, y, z)
                    val state = world.getBlockState(pos)
                    if (state.isIn(BlockTags.LOGS)) {
                        val dist = playerPos.getSquaredDistance(pos)
                        if (dist < nearestDist) {
                            nearestDist = dist
                            nearestLog = pos
                        }
                    }
                }
            }
        }

        if (nearestLog == null) {
            sendAction(player, "No trees found nearby.")
            return "No trees within $searchRadius blocks."
        }

        val broken = breakTree(world, nearestLog)
        sendAction(player, "Chopped a tree! ($broken blocks)")
        return "Chopped tree: $broken blocks broken."
    }

    private fun breakTree(world: ServerWorld, baseLog: BlockPos): Int {
        val toBreak = mutableSetOf<BlockPos>()
        val queue = ArrayDeque<BlockPos>()
        queue.add(baseLog)

        while (queue.isNotEmpty() && toBreak.size < 128) {
            val current = queue.removeFirst()
            if (current in toBreak) continue

            val state = world.getBlockState(current)
            if (!state.isIn(BlockTags.LOGS) && !state.isIn(BlockTags.LEAVES)) continue

            toBreak.add(current)

            for (dx in -1..1) {
                for (dy in -1..2) {
                    for (dz in -1..1) {
                        if (dx == 0 && dy == 0 && dz == 0) continue
                        queue.add(current.add(dx, dy, dz))
                    }
                }
            }
        }

        var count = 0
        for (pos in toBreak) {
            world.breakBlock(pos, true)
            count++
        }
        return count
    }

    // ====== MINE BLOCK ======

    private fun mineBlock(player: ServerPlayerEntity, input: JsonObject): String {
        val world = player.world as? ServerWorld ?: return "Cannot access world."
        val targetBlock = input["block"]?.jsonPrimitive?.contentOrNull ?: "stone"
        val radius = input["radius"]?.jsonPrimitive?.intOrNull ?: 8
        val maxBlocks = input["count"]?.jsonPrimitive?.intOrNull ?: 16

        val playerPos = player.blockPos
        val foundBlocks = mutableListOf<BlockPos>()

        for (x in -radius..radius) {
            for (y in -radius..radius) {
                for (z in -radius..radius) {
                    if (foundBlocks.size >= maxBlocks) break
                    val pos = playerPos.add(x, y, z)
                    val state = world.getBlockState(pos)
                    val blockName = state.block.name.string.lowercase()
                    if (blockName.contains(targetBlock.lowercase())) {
                        foundBlocks.add(pos)
                    }
                }
            }
        }

        if (foundBlocks.isEmpty()) {
            sendAction(player, "No $targetBlock found within $radius blocks.")
            return "No $targetBlock found."
        }

        var mined = 0
        for (pos in foundBlocks) {
            world.breakBlock(pos, true)
            mined++
        }

        sendAction(player, "Mined $mined $targetBlock blocks!")
        return "Mined $mined blocks of $targetBlock."
    }

    // ====== HARVEST CROPS ======

    private fun harvestCrops(player: ServerPlayerEntity): String {
        val world = player.world as? ServerWorld ?: return "Cannot access world."
        val radius = 8
        val playerPos = player.blockPos
        var harvested = 0

        for (x in -radius..radius) {
            for (y in -3..3) {
                for (z in -radius..radius) {
                    val pos = playerPos.add(x, y, z)
                    val state = world.getBlockState(pos)
                    val block = state.block

                    if (block is CropBlock && block.isMature(state)) {
                        world.breakBlock(pos, true)
                        // Replant
                        val seed = when (block) {
                            Blocks.WHEAT -> Blocks.WHEAT.defaultState
                            Blocks.CARROTS -> Blocks.CARROTS.defaultState
                            Blocks.POTATOES -> Blocks.POTATOES.defaultState
                            Blocks.BEETROOTS -> Blocks.BEETROOTS.defaultState
                            else -> null
                        }
                        if (seed != null) {
                            world.setBlockState(pos, seed)
                        }
                        harvested++
                    }
                }
            }
        }

        if (harvested == 0) {
            sendAction(player, "No mature crops found nearby.")
            return "No mature crops within range."
        }

        sendAction(player, "Harvested $harvested crops and replanted them!")
        return "Harvested and replanted $harvested crops."
    }

    // ====== HUNT ANIMALS ======

    private fun huntAnimals(player: ServerPlayerEntity, input: JsonObject): String {
        val world = player.world as? ServerWorld ?: return "Cannot access world."
        val targetType = input["animal"]?.jsonPrimitive?.contentOrNull ?: "any"
        val count = input["count"]?.jsonPrimitive?.intOrNull ?: 3
        val radius = 16.0

        val box = Box.of(player.pos, radius * 2, radius, radius * 2)
        val animals = world.getEntitiesByClass(AnimalEntity::class.java, box) { entity ->
            if (targetType == "any") return@getEntitiesByClass true
            entity.type.name.string.lowercase().contains(targetType.lowercase())
        }

        if (animals.isEmpty()) {
            sendAction(player, "No ${if (targetType == "any") "animals" else targetType} found nearby.")
            return "No animals found."
        }

        var killed = 0
        for (animal in animals.take(count)) {
            animal.kill()
            killed++
        }

        sendAction(player, "Hunted $killed animal${if (killed > 1) "s" else ""}!")
        return "Hunted $killed animals."
    }

    // ====== INVENTORY ======

    private fun giveInventory(player: ServerPlayerEntity): String {
        val inventory = ClaudeCompanionMod.companionInventory
        if (inventory.isEmpty()) {
            sendAction(player, "My inventory is empty.")
            return "Companion inventory is empty."
        }

        val given = inventory.giveAllToPlayer(player)
        sendAction(player, "Gave you $given item stacks!")
        return "Transferred $given item stacks to player."
    }

    private fun showInventory(player: ServerPlayerEntity): String {
        val inventory = ClaudeCompanionMod.companionInventory
        val summary = inventory.getContentsSummary()
        sendAction(player, summary)
        return "Inventory: $summary"
    }

    // ====== UTILS ======

    private fun sendAction(player: ServerPlayerEntity, message: String) {
        player.sendMessage(
            Text.literal("[${ClaudeCompanionMod.config.companionName}] ")
                .formatted(Formatting.GOLD)
                .append(Text.literal(message).formatted(Formatting.WHITE)),
            false
        )
    }

    // ====== TOOL DEFINITIONS ======

    private fun chopTreeTool(): JsonObject = buildJsonObject {
        put("name", "chop_tree")
        put("description", "Chop down the nearest tree within 8 blocks of the player.")
        putJsonObject("input_schema") {
            put("type", "object")
            putJsonObject("properties") {}
            putJsonArray("required") {}
        }
    }

    private fun mineBlockTool(): JsonObject = buildJsonObject {
        put("name", "mine_block")
        put("description", "Mine a specific type of block near the player. Use for stone, ores, dirt, etc.")
        putJsonObject("input_schema") {
            put("type", "object")
            putJsonObject("properties") {
                putJsonObject("block") {
                    put("type", "string")
                    put("description", "Block type to mine (e.g. 'iron_ore', 'stone', 'diamond_ore', 'coal_ore')")
                }
                putJsonObject("radius") {
                    put("type", "integer")
                    put("description", "Search radius in blocks (default 8, max 16)")
                }
                putJsonObject("count") {
                    put("type", "integer")
                    put("description", "Maximum number of blocks to mine (default 16)")
                }
            }
            putJsonArray("required") { add("block") }
        }
    }

    private fun harvestCropsTool(): JsonObject = buildJsonObject {
        put("name", "harvest_crops")
        put("description", "Harvest all mature crops within 8 blocks and replant them automatically. Works with wheat, carrots, potatoes, beetroots.")
        putJsonObject("input_schema") {
            put("type", "object")
            putJsonObject("properties") {}
            putJsonArray("required") {}
        }
    }

    private fun huntAnimalsTool(): JsonObject = buildJsonObject {
        put("name", "hunt_animals")
        put("description", "Hunt animals near the player for resources (meat, leather, feathers, etc.).")
        putJsonObject("input_schema") {
            put("type", "object")
            putJsonObject("properties") {
                putJsonObject("animal") {
                    put("type", "string")
                    put("description", "Type of animal to hunt: 'cow', 'pig', 'sheep', 'chicken', or 'any'")
                }
                putJsonObject("count") {
                    put("type", "integer")
                    put("description", "Number of animals to hunt (default 3)")
                }
            }
            putJsonArray("required") {}
        }
    }

    private fun giveInventoryTool(): JsonObject = buildJsonObject {
        put("name", "give_inventory")
        put("description", "Give all items from companion's inventory to the player.")
        putJsonObject("input_schema") {
            put("type", "object")
            putJsonObject("properties") {}
            putJsonArray("required") {}
        }
    }

    private fun showInventoryTool(): JsonObject = buildJsonObject {
        put("name", "show_inventory")
        put("description", "Show what's currently in the companion's inventory.")
        putJsonObject("input_schema") {
            put("type", "object")
            putJsonObject("properties") {}
            putJsonArray("required") {}
        }
    }

    // ====== WORKER ACTIONS ======

    private fun spawnWorker(player: ServerPlayerEntity, input: JsonObject): String {
        val typeStr = input["type"]?.jsonPrimitive?.contentOrNull ?: "generic"
        val type = WorkerType.entries.find { it.name.equals(typeStr, ignoreCase = true) } ?: WorkerType.GENERIC

        val worker = ClaudeCompanionMod.workerManager.spawnWorker(player, type)
        return if (worker != null) {
            sendAction(player, "Spawned ${type.display} #${worker.id}!")
            "Worker spawned: ${type.display} #${worker.id}"
        } else {
            sendAction(player, "Can't spawn more workers (max: ${ClaudeCompanionMod.config.maxWorkers}).")
            "Failed to spawn worker: max reached."
        }
    }

    private fun assignWorkerTask(player: ServerPlayerEntity, input: JsonObject): String {
        val workerId = input["worker_id"]?.jsonPrimitive?.intOrNull ?: return "Missing worker_id."
        val taskTypeStr = input["task"]?.jsonPrimitive?.contentOrNull ?: return "Missing task type."
        val description = input["description"]?.jsonPrimitive?.contentOrNull ?: taskTypeStr
        val targetBlock = input["target_block"]?.jsonPrimitive?.contentOrNull
        val count = input["count"]?.jsonPrimitive?.intOrNull ?: -1

        val taskType = try {
            TaskType.valueOf(taskTypeStr.uppercase())
        } catch (e: Exception) {
            TaskType.IDLE
        }

        val task = WorkerTask(
            type = taskType,
            description = description,
            targetPos = player.blockPos,
            targetBlock = targetBlock,
            count = count,
            maxProgress = if (count > 0) count else 100
        )

        return if (ClaudeCompanionMod.workerManager.assignTask(workerId, task)) {
            sendAction(player, "Worker #$workerId assigned: $description")
            "Task assigned to worker #$workerId: $description"
        } else {
            sendAction(player, "Worker #$workerId not found.")
            "Worker not found."
        }
    }

    private fun despawnWorker(player: ServerPlayerEntity, input: JsonObject): String {
        val workerId = input["worker_id"]?.jsonPrimitive?.intOrNull
        return if (workerId != null) {
            if (ClaudeCompanionMod.workerManager.despawnWorker(workerId)) {
                sendAction(player, "Worker #$workerId dismissed.")
                "Worker #$workerId despawned."
            } else {
                sendAction(player, "Worker #$workerId not found.")
                "Worker not found."
            }
        } else {
            ClaudeCompanionMod.workerManager.despawnAll()
            sendAction(player, "All workers dismissed.")
            "All workers despawned."
        }
    }

    private fun listWorkers(player: ServerPlayerEntity): String {
        val summary = ClaudeCompanionMod.workerManager.getStatusSummary()
        sendAction(player, summary)
        return summary
    }

    private fun startMission(player: ServerPlayerEntity, input: JsonObject): String {
        val mission = input["mission"]?.jsonPrimitive?.contentOrNull ?: return "Missing mission description."
        ClaudeCompanionMod.autonomyEngine.startMission(mission)
        sendAction(player, "Mission started: $mission")
        return "Auto-pilot mission started: $mission"
    }

    private fun stopMission(player: ServerPlayerEntity): String {
        ClaudeCompanionMod.autonomyEngine.stopMission()
        sendAction(player, "Mission stopped.")
        return "Mission stopped."
    }

    // ====== WORKER TOOL DEFINITIONS ======

    private fun spawnWorkerTool(): JsonObject = buildJsonObject {
        put("name", "spawn_worker")
        put("description", "Spawn a new worker entity to help with tasks. Workers are separate entities that execute orders autonomously.")
        putJsonObject("input_schema") {
            put("type", "object")
            putJsonObject("properties") {
                putJsonObject("type") {
                    put("type", "string")
                    put("description", "Worker type: 'miner', 'lumberjack', 'farmer', 'guard', 'hunter', 'builder', or 'generic'")
                    putJsonArray("enum") {
                        add("miner"); add("lumberjack"); add("farmer"); add("guard"); add("hunter"); add("builder"); add("generic")
                    }
                }
            }
            putJsonArray("required") { add("type") }
        }
    }

    private fun assignWorkerTaskTool(): JsonObject = buildJsonObject {
        put("name", "assign_worker_task")
        put("description", "Assign a task to a specific worker by ID.")
        putJsonObject("input_schema") {
            put("type", "object")
            putJsonObject("properties") {
                putJsonObject("worker_id") {
                    put("type", "integer")
                    put("description", "The worker's ID number")
                }
                putJsonObject("task") {
                    put("type", "string")
                    put("description", "Task type: 'mine', 'chop', 'farm', 'guard', 'hunt', 'follow'")
                }
                putJsonObject("description") {
                    put("type", "string")
                    put("description", "Human-readable task description")
                }
                putJsonObject("target_block") {
                    put("type", "string")
                    put("description", "Block type to target (for mine tasks)")
                }
                putJsonObject("count") {
                    put("type", "integer")
                    put("description", "Number of items/blocks to process (-1 for unlimited)")
                }
            }
            putJsonArray("required") { add("worker_id"); add("task"); add("description") }
        }
    }

    private fun despawnWorkerTool(): JsonObject = buildJsonObject {
        put("name", "despawn_worker")
        put("description", "Dismiss a worker (or all workers if no ID given).")
        putJsonObject("input_schema") {
            put("type", "object")
            putJsonObject("properties") {
                putJsonObject("worker_id") {
                    put("type", "integer")
                    put("description", "Worker ID to dismiss. Omit to dismiss all workers.")
                }
            }
            putJsonArray("required") {}
        }
    }

    private fun listWorkersTool(): JsonObject = buildJsonObject {
        put("name", "list_workers")
        put("description", "List all active workers and their current tasks.")
        putJsonObject("input_schema") {
            put("type", "object")
            putJsonObject("properties") {}
            putJsonArray("required") {}
        }
    }

    private fun startMissionTool(): JsonObject = buildJsonObject {
        put("name", "start_mission")
        put("description", "Start an auto-pilot mission. Claude will autonomously work towards this goal.")
        putJsonObject("input_schema") {
            put("type", "object")
            putJsonObject("properties") {
                putJsonObject("mission") {
                    put("type", "string")
                    put("description", "The mission goal (e.g. 'mine 64 iron ore', 'build a small shelter', 'farm wheat for 5 minutes')")
                }
            }
            putJsonArray("required") { add("mission") }
        }
    }

    private fun stopMissionTool(): JsonObject = buildJsonObject {
        put("name", "stop_mission")
        put("description", "Stop the current auto-pilot mission.")
        putJsonObject("input_schema") {
            put("type", "object")
            putJsonObject("properties") {}
            putJsonArray("required") {}
        }
    }

    // ====== BUILDING ACTIONS ======

    private fun buildTemplate(player: ServerPlayerEntity, input: JsonObject): String {
        val world = player.world as? ServerWorld ?: return "Cannot access world."
        val template = input["template"]?.jsonPrimitive?.contentOrNull ?: return "Missing template name."
        val offsetX = input["offset_x"]?.jsonPrimitive?.intOrNull ?: 2
        val offsetZ = input["offset_z"]?.jsonPrimitive?.intOrNull ?: 2
        val origin = player.blockPos.add(offsetX, 0, offsetZ)

        val result = buildEngine.buildTemplate(world, origin, template)
        sendAction(player, result)
        return result
    }

    private fun placeBlock(player: ServerPlayerEntity, input: JsonObject): String {
        val world = player.world as? ServerWorld ?: return "Cannot access world."
        val block = input["block"]?.jsonPrimitive?.contentOrNull ?: return "Missing block."
        val x = input["x"]?.jsonPrimitive?.intOrNull ?: player.blockPos.x
        val y = input["y"]?.jsonPrimitive?.intOrNull ?: player.blockPos.y
        val z = input["z"]?.jsonPrimitive?.intOrNull ?: player.blockPos.z

        val result = buildEngine.placeBlock(world, BlockPos(x, y, z), block)
        sendAction(player, result)
        return result
    }

    private fun fillArea(player: ServerPlayerEntity, input: JsonObject): String {
        val world = player.world as? ServerWorld ?: return "Cannot access world."
        val block = input["block"]?.jsonPrimitive?.contentOrNull ?: return "Missing block."
        val x1 = input["x1"]?.jsonPrimitive?.intOrNull ?: return "Missing x1."
        val y1 = input["y1"]?.jsonPrimitive?.intOrNull ?: return "Missing y1."
        val z1 = input["z1"]?.jsonPrimitive?.intOrNull ?: return "Missing z1."
        val x2 = input["x2"]?.jsonPrimitive?.intOrNull ?: return "Missing x2."
        val y2 = input["y2"]?.jsonPrimitive?.intOrNull ?: return "Missing y2."
        val z2 = input["z2"]?.jsonPrimitive?.intOrNull ?: return "Missing z2."

        val result = buildEngine.fillArea(world, BlockPos(x1, y1, z1), BlockPos(x2, y2, z2), block)
        sendAction(player, result)
        return result
    }

    private fun copyStructure(player: ServerPlayerEntity, input: JsonObject): String {
        val world = player.world as? ServerWorld ?: return "Cannot access world."
        val fromX = input["from_x"]?.jsonPrimitive?.intOrNull ?: return "Missing from_x."
        val fromY = input["from_y"]?.jsonPrimitive?.intOrNull ?: return "Missing from_y."
        val fromZ = input["from_z"]?.jsonPrimitive?.intOrNull ?: return "Missing from_z."
        val toX = input["to_x"]?.jsonPrimitive?.intOrNull ?: return "Missing to_x."
        val toY = input["to_y"]?.jsonPrimitive?.intOrNull ?: return "Missing to_y."
        val toZ = input["to_z"]?.jsonPrimitive?.intOrNull ?: return "Missing to_z."
        val sizeX = input["size_x"]?.jsonPrimitive?.intOrNull ?: 10
        val sizeY = input["size_y"]?.jsonPrimitive?.intOrNull ?: 10
        val sizeZ = input["size_z"]?.jsonPrimitive?.intOrNull ?: 10

        val result = buildEngine.copyStructure(world, BlockPos(fromX, fromY, fromZ), BlockPos(toX, toY, toZ), sizeX, sizeY, sizeZ)
        sendAction(player, result)
        return result
    }

    private fun buildCustom(player: ServerPlayerEntity, input: JsonObject): String {
        val world = player.world as? ServerWorld ?: return "Cannot access world."
        val blocksArray = input["blocks"]?.jsonArray ?: return "Missing blocks array."

        val placements = blocksArray.map { element ->
            val obj = element.jsonObject
            mapOf(
                "dx" to (obj["dx"]?.jsonPrimitive?.intOrNull ?: 0),
                "dy" to (obj["dy"]?.jsonPrimitive?.intOrNull ?: 0),
                "dz" to (obj["dz"]?.jsonPrimitive?.intOrNull ?: 0),
                "block" to (obj["block"]?.jsonPrimitive?.contentOrNull ?: "stone")
            )
        }

        val origin = player.blockPos.add(2, 0, 2)
        val result = buildEngine.buildFromDescription(world, origin, placements)
        sendAction(player, result)
        return result
    }

    // ====== COMBAT ACTIONS ======

    private fun attackEntity(player: ServerPlayerEntity, input: JsonObject): String {
        val target = input["target"]?.jsonPrimitive?.contentOrNull ?: return "Missing target."
        val result = combatEngine.attackEntity(player, target)
        sendAction(player, result)
        return result
    }

    private fun scanThreats(player: ServerPlayerEntity): String {
        val threats = combatEngine.scanThreats(player)
        if (threats.isEmpty()) {
            sendAction(player, "No threats detected.")
            return "No threats nearby."
        }
        val summary = threats.take(8).joinToString("\n") { t ->
            "- ${t.name}: ${t.health} HP, ${String.format("%.1f", t.distance)} blocks away"
        }
        sendAction(player, "Threats detected:\n$summary")
        return "Threats: $summary"
    }

    private fun coordinateAttack(player: ServerPlayerEntity, input: JsonObject): String {
        val formationStr = input["formation"]?.jsonPrimitive?.contentOrNull ?: "focus_fire"
        val target = input["target"]?.jsonPrimitive?.contentOrNull

        val formation = try {
            CombatEngine.Formation.valueOf(formationStr.uppercase())
        } catch (e: Exception) {
            CombatEngine.Formation.FOCUS_FIRE
        }

        val result = combatEngine.coordinateAttack(player, formation, target)
        sendAction(player, result)
        return result
    }

    // ====== BUILDING TOOL DEFINITIONS ======

    private fun buildTemplateTool(): JsonObject = buildJsonObject {
        put("name", "build_template")
        put("description", "Build a predefined structure near the player. Templates: shelter, farm, tower, mine_stairs, wall, house.")
        putJsonObject("input_schema") {
            put("type", "object")
            putJsonObject("properties") {
                putJsonObject("template") {
                    put("type", "string")
                    put("description", "Template name: 'shelter', 'farm', 'tower', 'mine_stairs', 'wall', 'house'")
                    putJsonArray("enum") { add("shelter"); add("farm"); add("tower"); add("mine_stairs"); add("wall"); add("house") }
                }
                putJsonObject("offset_x") { put("type", "integer"); put("description", "X offset from player (default 2)") }
                putJsonObject("offset_z") { put("type", "integer"); put("description", "Z offset from player (default 2)") }
            }
            putJsonArray("required") { add("template") }
        }
    }

    private fun placeBlockTool(): JsonObject = buildJsonObject {
        put("name", "place_block")
        put("description", "Place a single block at specific coordinates.")
        putJsonObject("input_schema") {
            put("type", "object")
            putJsonObject("properties") {
                putJsonObject("block") { put("type", "string"); put("description", "Block type (e.g. 'oak_planks', 'cobblestone', 'glass')") }
                putJsonObject("x") { put("type", "integer") }
                putJsonObject("y") { put("type", "integer") }
                putJsonObject("z") { put("type", "integer") }
            }
            putJsonArray("required") { add("block"); add("x"); add("y"); add("z") }
        }
    }

    private fun fillAreaTool(): JsonObject = buildJsonObject {
        put("name", "fill_area")
        put("description", "Fill a rectangular area with a block type (like /fill command). Max 10000 blocks.")
        putJsonObject("input_schema") {
            put("type", "object")
            putJsonObject("properties") {
                putJsonObject("block") { put("type", "string"); put("description", "Block type to fill with") }
                putJsonObject("x1") { put("type", "integer") }
                putJsonObject("y1") { put("type", "integer") }
                putJsonObject("z1") { put("type", "integer") }
                putJsonObject("x2") { put("type", "integer") }
                putJsonObject("y2") { put("type", "integer") }
                putJsonObject("z2") { put("type", "integer") }
            }
            putJsonArray("required") { add("block"); add("x1"); add("y1"); add("z1"); add("x2"); add("y2"); add("z2") }
        }
    }

    private fun copyStructureTool(): JsonObject = buildJsonObject {
        put("name", "copy_structure")
        put("description", "Copy a region of blocks from one location to another.")
        putJsonObject("input_schema") {
            put("type", "object")
            putJsonObject("properties") {
                putJsonObject("from_x") { put("type", "integer") }
                putJsonObject("from_y") { put("type", "integer") }
                putJsonObject("from_z") { put("type", "integer") }
                putJsonObject("to_x") { put("type", "integer") }
                putJsonObject("to_y") { put("type", "integer") }
                putJsonObject("to_z") { put("type", "integer") }
                putJsonObject("size_x") { put("type", "integer"); put("description", "Width to copy (default 10)") }
                putJsonObject("size_y") { put("type", "integer"); put("description", "Height to copy (default 10)") }
                putJsonObject("size_z") { put("type", "integer"); put("description", "Depth to copy (default 10)") }
            }
            putJsonArray("required") { add("from_x"); add("from_y"); add("from_z"); add("to_x"); add("to_y"); add("to_z") }
        }
    }

    private fun buildCustomTool(): JsonObject = buildJsonObject {
        put("name", "build_custom")
        put("description", "Build a custom structure from a list of block placements. Each block has dx/dy/dz offsets from player and a block type. Use this when the player describes a structure in natural language — you generate the block list.")
        putJsonObject("input_schema") {
            put("type", "object")
            putJsonObject("properties") {
                putJsonObject("blocks") {
                    put("type", "array")
                    put("description", "List of blocks to place")
                    putJsonObject("items") {
                        put("type", "object")
                        putJsonObject("properties") {
                            putJsonObject("dx") { put("type", "integer") }
                            putJsonObject("dy") { put("type", "integer") }
                            putJsonObject("dz") { put("type", "integer") }
                            putJsonObject("block") { put("type", "string") }
                        }
                    }
                }
            }
            putJsonArray("required") { add("blocks") }
        }
    }

    // ====== COMBAT TOOL DEFINITIONS ======

    private fun attackEntityTool(): JsonObject = buildJsonObject {
        put("name", "attack_entity")
        put("description", "Attack a specific entity near the player.")
        putJsonObject("input_schema") {
            put("type", "object")
            putJsonObject("properties") {
                putJsonObject("target") {
                    put("type", "string")
                    put("description", "Entity type to attack (e.g. 'zombie', 'skeleton', 'creeper', 'spider')")
                }
            }
            putJsonArray("required") { add("target") }
        }
    }

    private fun scanThreatsTool(): JsonObject = buildJsonObject {
        put("name", "scan_threats")
        put("description", "Scan for hostile mobs near the player and report their types, health, and distance.")
        putJsonObject("input_schema") {
            put("type", "object")
            putJsonObject("properties") {}
            putJsonArray("required") {}
        }
    }

    private fun coordinateAttackTool(): JsonObject = buildJsonObject {
        put("name", "coordinate_attack")
        put("description", "Coordinate workers in a combat formation against threats.")
        putJsonObject("input_schema") {
            put("type", "object")
            putJsonObject("properties") {
                putJsonObject("formation") {
                    put("type", "string")
                    put("description", "Combat formation: 'surround', 'line', 'focus_fire', 'protect_player'")
                    putJsonArray("enum") { add("surround"); add("line"); add("focus_fire"); add("protect_player") }
                }
                putJsonObject("target") {
                    put("type", "string")
                    put("description", "Specific mob type to target (optional, targets nearest threat if omitted)")
                }
            }
            putJsonArray("required") { add("formation") }
        }
    }

    // ====== CRAFTING/SMELTING ACTIONS ======

    private fun smeltItem(player: ServerPlayerEntity, input: JsonObject): String {
        val item = input["item"]?.jsonPrimitive?.contentOrNull ?: return "Missing item."
        val count = input["count"]?.jsonPrimitive?.intOrNull ?: 8
        val result = craftingEngine.smeltItem(player, item, count)
        sendAction(player, result)
        return result
    }

    private fun collectFurnace(player: ServerPlayerEntity): String {
        val result = craftingEngine.collectFurnaceOutput(player)
        sendAction(player, result)
        return result
    }

    private fun enchantItem(player: ServerPlayerEntity, input: JsonObject): String {
        val enchantment = input["enchantment"]?.jsonPrimitive?.contentOrNull ?: return "Missing enchantment."
        val level = input["level"]?.jsonPrimitive?.intOrNull ?: 1
        val result = craftingEngine.enchantItem(player, enchantment, level)
        sendAction(player, result)
        return result
    }

    private fun brewPotion(player: ServerPlayerEntity, input: JsonObject): String {
        val ingredient = input["ingredient"]?.jsonPrimitive?.contentOrNull ?: return "Missing ingredient."
        val result = craftingEngine.brewPotion(player, ingredient)
        sendAction(player, result)
        return result
    }

    private fun addBottles(player: ServerPlayerEntity): String {
        val result = craftingEngine.addBottlesToBrewingStand(player)
        sendAction(player, result)
        return result
    }

    private fun buildRedstone(player: ServerPlayerEntity, input: JsonObject): String {
        val world = player.world as? ServerWorld ?: return "Cannot access world."
        val device = input["device"]?.jsonPrimitive?.contentOrNull ?: return "Missing device name."
        val offsetX = input["offset_x"]?.jsonPrimitive?.intOrNull ?: 2
        val offsetZ = input["offset_z"]?.jsonPrimitive?.intOrNull ?: 2
        val origin = player.blockPos.add(offsetX, 0, offsetZ)
        val result = redstoneEngine.buildRedstoneDevice(world, origin, device)
        sendAction(player, result)
        return result
    }

    // ====== CRAFTING TOOL DEFINITIONS ======

    private fun smeltItemTool(): JsonObject = buildJsonObject {
        put("name", "smelt_item")
        put("description", "Put items in a nearby furnace for smelting. Automatically adds fuel if available.")
        putJsonObject("input_schema") {
            put("type", "object")
            putJsonObject("properties") {
                putJsonObject("item") { put("type", "string"); put("description", "Item to smelt (e.g. 'iron_ore', 'raw_gold', 'cobblestone')") }
                putJsonObject("count") { put("type", "integer"); put("description", "Number of items to smelt (default 8)") }
            }
            putJsonArray("required") { add("item") }
        }
    }

    private fun collectFurnaceTool(): JsonObject = buildJsonObject {
        put("name", "collect_furnace")
        put("description", "Collect smelted items from the output of a nearby furnace.")
        putJsonObject("input_schema") {
            put("type", "object")
            putJsonObject("properties") {}
            putJsonArray("required") {}
        }
    }

    private fun enchantItemTool(): JsonObject = buildJsonObject {
        put("name", "enchant_item")
        put("description", "Enchant the item the player is holding. Requires an enchanting table nearby.")
        putJsonObject("input_schema") {
            put("type", "object")
            putJsonObject("properties") {
                putJsonObject("enchantment") { put("type", "string"); put("description", "Enchantment name (e.g. 'sharpness', 'protection', 'efficiency', 'fortune', 'unbreaking')") }
                putJsonObject("level") { put("type", "integer"); put("description", "Enchantment level (default 1, capped at max)") }
            }
            putJsonArray("required") { add("enchantment") }
        }
    }

    private fun brewPotionTool(): JsonObject = buildJsonObject {
        put("name", "brew_potion")
        put("description", "Add an ingredient to a nearby brewing stand to brew potions.")
        putJsonObject("input_schema") {
            put("type", "object")
            putJsonObject("properties") {
                putJsonObject("ingredient") { put("type", "string"); put("description", "Ingredient to add (e.g. 'nether_wart', 'blaze_powder', 'spider_eye', 'sugar', 'glistering_melon_slice')") }
            }
            putJsonArray("required") { add("ingredient") }
        }
    }

    private fun addBottlesTool(): JsonObject = buildJsonObject {
        put("name", "add_bottles")
        put("description", "Add water bottles and blaze powder fuel to a nearby brewing stand.")
        putJsonObject("input_schema") {
            put("type", "object")
            putJsonObject("properties") {}
            putJsonArray("required") {}
        }
    }

    private fun buildRedstoneTool(): JsonObject = buildJsonObject {
        put("name", "build_redstone")
        put("description", "Build a predefined redstone device. Devices: auto_door, simple_trap, item_sorter, auto_farm, piston_door, lamp_post.")
        putJsonObject("input_schema") {
            put("type", "object")
            putJsonObject("properties") {
                putJsonObject("device") {
                    put("type", "string")
                    put("description", "Device name")
                    putJsonArray("enum") { add("auto_door"); add("simple_trap"); add("item_sorter"); add("auto_farm"); add("piston_door"); add("lamp_post") }
                }
                putJsonObject("offset_x") { put("type", "integer"); put("description", "X offset from player (default 2)") }
                putJsonObject("offset_z") { put("type", "integer"); put("description", "Z offset from player (default 2)") }
            }
            putJsonArray("required") { add("device") }
        }
    }
}
