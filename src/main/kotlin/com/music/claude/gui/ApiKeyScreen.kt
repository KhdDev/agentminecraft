package com.music.claude.gui

import com.music.claude.ClaudeCompanionMod
import net.minecraft.client.gui.DrawContext
import net.minecraft.client.gui.screen.Screen
import net.minecraft.client.gui.widget.ButtonWidget
import net.minecraft.client.gui.widget.TextFieldWidget
import net.minecraft.text.Text

class ApiKeyScreen(parent: Screen?) : Screen(Text.literal("Claude Companion - Configuration")) {

    private lateinit var apiKeyField: TextFieldWidget
    private lateinit var nameField: TextFieldWidget

    override fun init() {
        super.init()

        val centerX = width / 2
        val startY = height / 4

        apiKeyField = TextFieldWidget(textRenderer, centerX - 100, startY, 200, 20, Text.literal("Clé API"))
        apiKeyField.setMaxLength(256)
        apiKeyField.text = ClaudeCompanionMod.config.apiKey
        apiKeyField.setPlaceholder(Text.literal("sk-ant-..."))
        addDrawableChild(apiKeyField)

        nameField = TextFieldWidget(textRenderer, centerX - 100, startY + 40, 200, 20, Text.literal("Nom"))
        nameField.setMaxLength(32)
        nameField.text = ClaudeCompanionMod.config.companionName
        addDrawableChild(nameField)

        addDrawableChild(
            ButtonWidget.builder(Text.literal("Sauvegarder")) {
                ClaudeCompanionMod.config.apiKey = apiKeyField.text
                ClaudeCompanionMod.config.companionName = nameField.text
                ClaudeCompanionMod.config.save()
                close()
            }.dimensions(centerX - 50, startY + 80, 100, 20).build()
        )

        addDrawableChild(
            ButtonWidget.builder(Text.literal("Invoquer le compagnon")) {
                client?.player?.networkHandler?.sendCommand("claude spawn")
                close()
            }.dimensions(centerX - 75, startY + 110, 150, 20).build()
        )
    }

    override fun render(context: DrawContext, mouseX: Int, mouseY: Int, delta: Float) {
        renderBackground(context)
        context.drawCenteredTextWithShadow(textRenderer, title, width / 2, height / 4 - 20, 0xFFD700)
        context.drawTextWithShadow(textRenderer, "Clé API :", width / 2 - 100, height / 4 - 10, 0xAAAAAA)
        context.drawTextWithShadow(textRenderer, "Nom du compagnon :", width / 2 - 100, height / 4 + 30, 0xAAAAAA)
        super.render(context, mouseX, mouseY, delta)
    }

    override fun shouldPause(): Boolean = false
}
