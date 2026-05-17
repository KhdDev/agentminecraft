package com.music.claude.gui

import com.music.claude.ClaudeCompanionMod
import com.music.claude.config.*
import net.minecraft.client.gui.DrawContext
import net.minecraft.client.gui.screen.Screen
import net.minecraft.client.gui.widget.ButtonWidget
import net.minecraft.client.gui.widget.TextFieldWidget
import net.minecraft.text.Text
import net.minecraft.util.Formatting

class ConfigScreen(private val parent: Screen?) : Screen(Text.literal("Claude Companion - Configuration")) {

    private enum class Tab(val label: String, val color: Int) {
        GENERAL("General", 0xFFD700),
        MORTALITY("Mortality", 0xFF6B6B),
        BEHAVIOR("Behavior", 0x6BCB77),
        WORKERS("Workers", 0x4D96FF),
        COMMUNICATION("Comm", 0xBB86FC),
        API("API", 0xFF9800),
        MEMORY("Memory", 0x00BCD4),
        STATS("Stats", 0x9E9E9E)
    }

    private var currentTab = Tab.GENERAL
    private val config get() = ClaudeCompanionMod.config

    // Widgets that need to be tracked for text fields
    private var apiKeyField: TextFieldWidget? = null
    private var nameField: TextFieldWidget? = null
    private var budgetField: TextFieldWidget? = null

    override fun init() {
        super.init()
        buildTabs()
        buildTabContent()
    }

    private fun rebuildContent() {
        clearChildren()
        buildTabs()
        buildTabContent()
    }

    private fun buildTabs() {
        val tabWidth = 55
        val totalWidth = Tab.entries.size * (tabWidth + 2)
        val startX = (width - totalWidth) / 2
        val tabY = 25

        for ((index, tab) in Tab.entries.withIndex()) {
            val x = startX + index * (tabWidth + 2)
            val isActive = tab == currentTab
            val button = ButtonWidget.builder(Text.literal(tab.label)) {
                currentTab = tab
                rebuildContent()
            }.dimensions(x, tabY, tabWidth, 18).build()
            addDrawableChild(button)
        }
    }

    private fun buildTabContent() {
        val centerX = width / 2
        val startY = 55

        when (currentTab) {
            Tab.GENERAL -> buildGeneralTab(centerX, startY)
            Tab.MORTALITY -> buildMortalityTab(centerX, startY)
            Tab.BEHAVIOR -> buildBehaviorTab(centerX, startY)
            Tab.WORKERS -> buildWorkersTab(centerX, startY)
            Tab.COMMUNICATION -> buildCommunicationTab(centerX, startY)
            Tab.API -> buildApiTab(centerX, startY)
            Tab.MEMORY -> buildMemoryTab(centerX, startY)
            Tab.STATS -> buildStatsTab(centerX, startY)
        }

        // Save & Close buttons at bottom
        addDrawableChild(
            ButtonWidget.builder(Text.literal("Save")) {
                apiKeyField?.let { config.apiKey = it.text }
                nameField?.let { config.companionName = it.text }
                budgetField?.let { config.monthlyBudgetUsd = it.text.toDoubleOrNull() ?: 50.0 }
                config.save()
            }.dimensions(centerX - 105, height - 30, 100, 20).build()
        )
        addDrawableChild(
            ButtonWidget.builder(Text.literal("Save & Close")) {
                apiKeyField?.let { config.apiKey = it.text }
                nameField?.let { config.companionName = it.text }
                budgetField?.let { config.monthlyBudgetUsd = it.text.toDoubleOrNull() ?: 50.0 }
                config.save()
                close()
            }.dimensions(centerX + 5, height - 30, 100, 20).build()
        )
    }

    // ====== GENERAL TAB ======

    private fun buildGeneralTab(cx: Int, y: Int) {
        nameField = TextFieldWidget(textRenderer, cx - 100, y + 15, 200, 18, Text.literal("Name"))
        nameField!!.text = config.companionName
        nameField!!.setMaxLength(32)
        addDrawableChild(nameField!!)

        addCycleButton(cx, y + 50, "Autonomy", config.autonomyMode.display) {
            config.autonomyMode = cycleEnum(config.autonomyMode)
            rebuildContent()
        }

        addDrawableChild(
            ButtonWidget.builder(Text.literal("Spawn Companion")) {
                client?.player?.networkHandler?.sendCommand("claude spawn")
                close()
            }.dimensions(cx - 75, y + 85, 150, 20).build()
        )

        addDrawableChild(
            ButtonWidget.builder(Text.literal("Despawn Companion")) {
                client?.player?.networkHandler?.sendCommand("claude despawn")
                close()
            }.dimensions(cx - 75, y + 110, 150, 20).build()
        )
    }

    // ====== MORTALITY TAB ======

    private fun buildMortalityTab(cx: Int, y: Int) {
        addCycleButton(cx, y + 15, "Mortality", config.mortalityMode.display) {
            config.mortalityMode = cycleEnum(config.mortalityMode)
            rebuildContent()
        }

        addToggleButton(cx, y + 50, "Hunger", config.hungerEnabled) {
            config.hungerEnabled = !config.hungerEnabled
            rebuildContent()
        }

        addToggleButton(cx, y + 75, "Fatigue", config.fatigueEnabled) {
            config.fatigueEnabled = !config.fatigueEnabled
            rebuildContent()
        }

        addToggleButton(cx, y + 100, "Own Inventory", config.hasOwnInventory) {
            config.hasOwnInventory = !config.hasOwnInventory
            rebuildContent()
        }
    }

    // ====== BEHAVIOR TAB ======

    private fun buildBehaviorTab(cx: Int, y: Int) {
        addCycleButton(cx, y + 15, "Default Mode", config.defaultBehavior.display) {
            config.defaultBehavior = cycleEnum(config.defaultBehavior)
            rebuildContent()
        }

        addCycleButton(cx, y + 50, "Aggressivity", config.aggressivity.display) {
            config.aggressivity = cycleEnum(config.aggressivity)
            rebuildContent()
        }

        // Follow distance: - / value / +
        addDrawableChild(
            ButtonWidget.builder(Text.literal("-")) {
                config.followDistance = (config.followDistance - 1.0).coerceAtLeast(2.0)
                rebuildContent()
            }.dimensions(cx - 100, y + 85, 20, 20).build()
        )
        addDrawableChild(
            ButtonWidget.builder(Text.literal("+")) {
                config.followDistance = (config.followDistance + 1.0).coerceAtMost(32.0)
                rebuildContent()
            }.dimensions(cx + 80, y + 85, 20, 20).build()
        )
    }

    // ====== WORKERS TAB ======

    private fun buildWorkersTab(cx: Int, y: Int) {
        addToggleButton(cx, y + 15, "Workers Enabled", config.workersEnabled) {
            config.workersEnabled = !config.workersEnabled
            rebuildContent()
        }

        addDrawableChild(
            ButtonWidget.builder(Text.literal("-")) {
                config.maxWorkers = (config.maxWorkers - 1).coerceAtLeast(0)
                rebuildContent()
            }.dimensions(cx - 100, y + 50, 20, 20).build()
        )
        addDrawableChild(
            ButtonWidget.builder(Text.literal("+")) {
                config.maxWorkers = (config.maxWorkers + 1).coerceAtMost(10)
                rebuildContent()
            }.dimensions(cx + 80, y + 50, 20, 20).build()
        )
    }

    // ====== COMMUNICATION TAB ======

    private fun buildCommunicationTab(cx: Int, y: Int) {
        addToggleButton(cx, y + 15, "Minecraft Chat (@claude)", config.chatMcEnabled) {
            config.chatMcEnabled = !config.chatMcEnabled
            rebuildContent()
        }

        addToggleButton(cx, y + 50, "Custom Chat Window", config.chatCustomEnabled) {
            config.chatCustomEnabled = !config.chatCustomEnabled
            rebuildContent()
        }

        addToggleButton(cx, y + 85, "Voice Commands", config.voiceEnabled) {
            config.voiceEnabled = !config.voiceEnabled
            rebuildContent()
        }
    }

    // ====== API TAB ======

    private fun buildApiTab(cx: Int, y: Int) {
        apiKeyField = TextFieldWidget(textRenderer, cx - 100, y + 15, 200, 18, Text.literal("API Key"))
        apiKeyField!!.text = config.apiKey
        apiKeyField!!.setMaxLength(256)
        apiKeyField!!.setPlaceholder(Text.literal("sk-ant-..."))
        addDrawableChild(apiKeyField!!)

        budgetField = TextFieldWidget(textRenderer, cx - 100, y + 55, 80, 18, Text.literal("Budget"))
        budgetField!!.text = config.monthlyBudgetUsd.toString()
        budgetField!!.setMaxLength(10)
        addDrawableChild(budgetField!!)

        addToggleButton(cx, y + 90, "Economic Mode (Haiku only)", config.economicMode) {
            config.economicMode = !config.economicMode
            rebuildContent()
        }
    }

    // ====== MEMORY TAB ======

    private fun buildMemoryTab(cx: Int, y: Int) {
        addToggleButton(cx, y + 15, "Short-Term Memory", config.shortMemoryEnabled) {
            config.shortMemoryEnabled = !config.shortMemoryEnabled
            rebuildContent()
        }

        addToggleButton(cx, y + 50, "Long-Term Memory", config.longMemoryEnabled) {
            config.longMemoryEnabled = !config.longMemoryEnabled
            rebuildContent()
        }

        addDrawableChild(
            ButtonWidget.builder(Text.literal("Clear Short-Term Memory")) {
                ClaudeCompanionMod.memory.clear()
            }.dimensions(cx - 100, y + 85, 200, 20).build()
        )
    }

    // ====== STATS TAB ======

    private fun buildStatsTab(cx: Int, y: Int) {
        // Stats are rendered in the render method (dynamic text)
    }

    // ====== RENDER ======

    override fun render(context: DrawContext, mouseX: Int, mouseY: Int, delta: Float) {
        renderBackground(context)

        // Title
        context.drawCenteredTextWithShadow(textRenderer, title, width / 2, 10, 0xFFD700)

        val cx = width / 2
        val y = 55

        // Tab-specific labels
        when (currentTab) {
            Tab.GENERAL -> {
                context.drawTextWithShadow(textRenderer, "Companion Name:", cx - 100, y + 4, 0xAAAAAA)
                context.drawTextWithShadow(textRenderer, "Autonomy Mode:", cx - 100, y + 40, 0xAAAAAA)
            }
            Tab.MORTALITY -> {
                context.drawTextWithShadow(textRenderer, "Mortality & Needs", cx - 50, y, 0xFF6B6B)
            }
            Tab.BEHAVIOR -> {
                context.drawTextWithShadow(textRenderer, "Follow Distance: ${config.followDistance.toInt()} blocks", cx - 75, y + 90, 0xFFFFFF)
            }
            Tab.WORKERS -> {
                context.drawTextWithShadow(textRenderer, "Max Workers: ${config.maxWorkers}", cx - 30, y + 55, 0xFFFFFF)
            }
            Tab.API -> {
                context.drawTextWithShadow(textRenderer, "API Key:", cx - 100, y + 4, 0xAAAAAA)
                context.drawTextWithShadow(textRenderer, "Monthly Budget ($):", cx - 100, y + 44, 0xAAAAAA)
                context.drawTextWithShadow(textRenderer, "USD/month", cx - 10, y + 59, 0x888888)
            }
            Tab.STATS -> {
                val tokens = ClaudeCompanionMod.apiClient.totalTokensUsed
                val memSize = ClaudeCompanionMod.memory.size()
                val invSize = ClaudeCompanionMod.companionInventory.totalItems()
                val alive = ClaudeCompanionMod.companionManager.isAlive()

                context.drawTextWithShadow(textRenderer, "--- Session Stats ---", cx - 60, y + 5, 0xFFD700)
                context.drawTextWithShadow(textRenderer, "Tokens used: $tokens", cx - 80, y + 25, 0xFFFFFF)
                context.drawTextWithShadow(textRenderer, "Memory entries: $memSize", cx - 80, y + 40, 0xFFFFFF)
                context.drawTextWithShadow(textRenderer, "Inventory items: $invSize", cx - 80, y + 55, 0xFFFFFF)
                context.drawTextWithShadow(textRenderer, "Companion: ${if (alive) "Alive" else "Not spawned"}", cx - 80, y + 70, if (alive) 0x6BCB77 else 0xFF6B6B)
            }
            else -> {}
        }

        super.render(context, mouseX, mouseY, delta)
    }

    override fun shouldPause(): Boolean = false

    // ====== HELPERS ======

    private fun addToggleButton(cx: Int, y: Int, label: String, value: Boolean, onClick: () -> Unit) {
        val color = if (value) "§a" else "§c"
        val state = if (value) "ON" else "OFF"
        addDrawableChild(
            ButtonWidget.builder(Text.literal("$label: $color$state")) {
                onClick()
            }.dimensions(cx - 100, y, 200, 20).build()
        )
    }

    private fun addCycleButton(cx: Int, y: Int, label: String, currentValue: String, onClick: () -> Unit) {
        addDrawableChild(
            ButtonWidget.builder(Text.literal("$label: §e$currentValue")) {
                onClick()
            }.dimensions(cx - 100, y, 200, 20).build()
        )
    }

    private inline fun <reified T : Enum<T>> cycleEnum(current: T): T {
        val values = enumValues<T>()
        val nextIndex = (current.ordinal + 1) % values.size
        return values[nextIndex]
    }
}
