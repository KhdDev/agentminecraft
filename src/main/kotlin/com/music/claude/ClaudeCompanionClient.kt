package com.music.claude

import com.music.claude.gui.CompanionHud
import com.music.claude.gui.ConfigScreen
import com.music.claude.gui.CustomChatScreen
import com.music.claude.gui.MiniMapRenderer
import net.fabricmc.api.ClientModInitializer
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback
import net.minecraft.client.option.KeyBinding
import net.minecraft.client.util.InputUtil
import org.lwjgl.glfw.GLFW

object ClaudeCompanionClient : ClientModInitializer {

    private lateinit var configKeyBinding: KeyBinding
    private lateinit var chatKeyBinding: KeyBinding

    override fun onInitializeClient() {
        // K = open config
        configKeyBinding = KeyBindingHelper.registerKeyBinding(
            KeyBinding(
                "key.claude-companion.config",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_K,
                "category.claude-companion"
            )
        )

        // J = open custom chat
        chatKeyBinding = KeyBindingHelper.registerKeyBinding(
            KeyBinding(
                "key.claude-companion.chat",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_J,
                "category.claude-companion"
            )
        )

        ClientTickEvents.END_CLIENT_TICK.register { client ->
            while (configKeyBinding.wasPressed()) {
                client.setScreen(ConfigScreen(null))
            }
            while (chatKeyBinding.wasPressed()) {
                client.setScreen(CustomChatScreen())
            }
        }

        // Register HUD overlay
        CompanionHud.register()

        // Register mini-map
        HudRenderCallback.EVENT.register { context, _ ->
            val client = net.minecraft.client.MinecraftClient.getInstance()
            if (client.player != null && !client.options.debugEnabled) {
                MiniMapRenderer.render(context, client)
            }
        }
    }
}
