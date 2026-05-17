package com.music.claude.gui

import com.music.claude.ClaudeCompanionMod
import net.minecraft.client.gui.DrawContext
import net.minecraft.client.gui.screen.Screen
import net.minecraft.client.gui.widget.ButtonWidget
import net.minecraft.client.gui.widget.TextFieldWidget
import net.minecraft.text.Text

class CustomChatScreen : Screen(Text.literal("Chat with Claude")) {

    private lateinit var inputField: TextFieldWidget
    private val chatHistory = mutableListOf<ChatLine>()
    private var scrollOffset = 0

    data class ChatLine(val sender: String, val message: String, val color: Int)

    override fun init() {
        super.init()

        val chatWidth = (width * 0.6).toInt()
        val chatX = (width - chatWidth) / 2
        val inputY = height - 40

        // Input field
        inputField = TextFieldWidget(textRenderer, chatX, inputY, chatWidth - 60, 20, Text.literal("Message"))
        inputField.setMaxLength(512)
        inputField.setPlaceholder(Text.literal("Write to Claude..."))
        addDrawableChild(inputField)
        setFocused(inputField)

        // Send button
        addDrawableChild(
            ButtonWidget.builder(Text.literal("Send")) {
                sendMessage()
            }.dimensions(chatX + chatWidth - 55, inputY, 55, 20).build()
        )
    }

    private fun sendMessage() {
        val text = inputField.text.trim()
        if (text.isEmpty()) return

        chatHistory.add(ChatLine("You", text, 0x55FF55))
        inputField.text = ""

        // Send via the chat handler mechanism
        val player = client?.player ?: return
        player.networkHandler?.sendChatMessage("@claude $text")
    }

    fun addResponse(sender: String, message: String) {
        chatHistory.add(ChatLine(sender, message, 0xFFD700))
    }

    override fun render(context: DrawContext, mouseX: Int, mouseY: Int, delta: Float) {
        renderBackground(context)

        val chatWidth = (width * 0.6).toInt()
        val chatX = (width - chatWidth) / 2
        val chatTop = 30
        val chatBottom = height - 50
        val lineHeight = 12

        // Chat panel background
        context.fill(chatX - 5, chatTop - 5, chatX + chatWidth + 5, chatBottom + 5, 0xCC000000.toInt())

        // Title
        context.drawCenteredTextWithShadow(textRenderer, "§6Chat with ${ClaudeCompanionMod.config.companionName}", width / 2, 15, 0xFFD700)

        // Chat lines
        val maxVisibleLines = (chatBottom - chatTop) / lineHeight
        val startIndex = maxOf(0, chatHistory.size - maxVisibleLines - scrollOffset)
        val endIndex = minOf(chatHistory.size, startIndex + maxVisibleLines)

        var y = chatTop
        for (i in startIndex until endIndex) {
            val line = chatHistory[i]
            val prefix = "§${if (line.sender == "You") "a" else "6"}[${line.sender}] §f"

            // Word wrap
            val fullText = "$prefix${line.message}"
            val maxWidth = chatWidth - 10
            val wrapped = wrapText(fullText, maxWidth)

            for (wLine in wrapped) {
                if (y + lineHeight > chatBottom) break
                context.drawTextWithShadow(textRenderer, wLine, chatX + 5, y, 0xFFFFFF)
                y += lineHeight
            }
        }

        super.render(context, mouseX, mouseY, delta)
    }

    private fun wrapText(text: String, maxWidth: Int): List<String> {
        val lines = mutableListOf<String>()
        var remaining = text
        while (remaining.isNotEmpty()) {
            val width = textRenderer.getWidth(remaining)
            if (width <= maxWidth) {
                lines.add(remaining)
                break
            }
            // Find break point
            var breakAt = remaining.length
            while (breakAt > 0 && textRenderer.getWidth(remaining.substring(0, breakAt)) > maxWidth) {
                breakAt--
            }
            // Try to break at space
            val spaceAt = remaining.lastIndexOf(' ', breakAt)
            if (spaceAt > 0) breakAt = spaceAt
            lines.add(remaining.substring(0, breakAt))
            remaining = remaining.substring(breakAt).trimStart()
        }
        return lines
    }

    override fun mouseScrolled(mouseX: Double, mouseY: Double, amount: Double): Boolean {
        scrollOffset = (scrollOffset - amount.toInt()).coerceIn(0, maxOf(0, chatHistory.size - 10))
        return true
    }

    override fun keyPressed(keyCode: Int, scanCode: Int, modifiers: Int): Boolean {
        if (keyCode == 257) { // Enter
            sendMessage()
            return true
        }
        return super.keyPressed(keyCode, scanCode, modifiers)
    }

    override fun shouldPause(): Boolean = false
}
