package com.music.claude.item

import com.music.claude.ClaudeCompanionMod
import net.fabricmc.fabric.api.item.v1.FabricItemSettings
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents
import net.minecraft.item.Item
import net.minecraft.item.ItemGroups
import net.minecraft.registry.Registries
import net.minecraft.registry.Registry
import net.minecraft.util.Identifier
import net.minecraft.util.Rarity

object ModItems {

    val CLAUDE_CONSOLE: Item = ClaudeConsoleItem(
        FabricItemSettings()
            .maxCount(1)
            .rarity(Rarity.EPIC)
    )

    fun register() {
        Registry.register(
            Registries.ITEM,
            Identifier(ClaudeCompanionMod.MOD_ID, "claude_console"),
            CLAUDE_CONSOLE
        )

        // Add to tools tab in creative menu
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.TOOLS).register { entries ->
            entries.add(CLAUDE_CONSOLE)
        }

        ClaudeCompanionMod.logger.info("Registered mod items")
    }
}
