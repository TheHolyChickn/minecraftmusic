package com.github.theholychickn.minecraftmusic.client

import com.github.theholychickn.minecraftmusic.client.core.LibrarianParser
import com.github.theholychickn.minecraftmusic.client.core.MediaBridge
import com.github.theholychickn.minecraftmusic.client.hud.MusicControlScreen
import com.github.theholychickn.minecraftmusic.client.hud.MusicHud
import com.mojang.authlib.minecraft.client.MinecraftClient
import net.fabricmc.api.ClientModInitializer
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback
import net.fabricmc.fabric.api.client.command.v2.ClientCommands
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents
import net.minecraft.client.KeyMapping
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.inventory.MerchantScreen
import net.minecraft.resources.Identifier
import org.lwjgl.glfw.GLFW

object MusicPlayerClient : ClientModInitializer {

	private lateinit var keyPlayPause: KeyMapping
	private lateinit var keyNext: KeyMapping
	private lateinit var keyPrev: KeyMapping
	private lateinit var keyOpenGui: KeyMapping

	val category: KeyMapping.Category = KeyMapping.Category.register(
		Identifier.fromNamespaceAndPath("music-player-client", "main")
	)

	override fun onInitializeClient() {
		MediaBridge.start()
		MusicHud.register()
		LibrarianHud.register()
		RequestTradeCommand.register()
		DropTradeCommand.register()

		keyPlayPause = registerKey("Play/Pause", GLFW.GLFW_KEY_F9)
		keyNext = registerKey("Next", GLFW.GLFW_KEY_F10)
		keyPrev = registerKey("Prev", GLFW.GLFW_KEY_F8)
		// Unbound by default (GLFW_KEY_UNKNOWN = -1); user sets it themselves
		// in Options > Controls, same as any other rebindable key.
		keyOpenGui = registerKey("Open music player GUI", GLFW.GLFW_KEY_UNKNOWN)

		ClientTickEvents.END_CLIENT_TICK.register {
			while (keyPlayPause.consumeClick()) MediaBridge.playPause()
			while (keyNext.consumeClick()) MediaBridge.next()
			while (keyPrev.consumeClick()) MediaBridge.previous()
			while (keyOpenGui.consumeClick()) openControlScreen()
		}

		ClientCommandRegistrationCallback.EVENT.register { dispatcher, _ ->
			dispatcher.register(
				ClientCommands.literal("musicplayer")
					.executes {
						openControlScreen()
						1
					}
			)
		}
	}

	private fun registerKey(translationKey: String, defaultKey: Int): KeyMapping {
		val mapping = KeyMapping(translationKey, defaultKey, category)
		KeyMappingHelper.registerKeyMapping(mapping)
		return mapping
	}

	private fun openControlScreen() {
		Minecraft.getInstance().setScreen(MusicControlScreen())
	}
}
