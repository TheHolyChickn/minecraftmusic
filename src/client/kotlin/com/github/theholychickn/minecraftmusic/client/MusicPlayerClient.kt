package com.github.theholychickn.minecraftmusic.client

import com.github.theholychickn.minecraftmusic.client.config.AddonsConfig
import com.github.theholychickn.minecraftmusic.client.core.LibrarianParser
import com.github.theholychickn.minecraftmusic.client.core.MediaBridge
import com.github.theholychickn.minecraftmusic.client.core.WaypointNavigator
import com.github.theholychickn.minecraftmusic.client.hud.AddonsConfigScreen
import com.github.theholychickn.minecraftmusic.client.hud.MusicHud
import com.github.theholychickn.minecraftmusic.client.hud.WaypointHud
import net.fabricmc.api.ClientModInitializer
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback
import net.fabricmc.fabric.api.client.command.v2.ClientCommands
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper
import net.minecraft.client.KeyMapping
import net.minecraft.client.Minecraft
import net.minecraft.core.registries.Registries
import net.minecraft.resources.Identifier
import org.lwjgl.glfw.GLFW

object MusicPlayerClient : ClientModInitializer {

	private lateinit var keyPlayPause: KeyMapping
	private lateinit var keyNext: KeyMapping
	private lateinit var keyPrev: KeyMapping
	private lateinit var keyOpenGui: KeyMapping
	private lateinit var keyCycleWaypoint: KeyMapping

	// Set once a registry lookup has resolved the config's requested
	// enchantments into live Holders for the current world; reset on
	// disconnect since a different world can have a different enchantment
	// registry (datapacks).
	private var enchantmentsLoadedForSession = false

	val category: KeyMapping.Category = KeyMapping.Category.register(
		Identifier.fromNamespaceAndPath("theholychicknaddons", "main")
	)

	override fun onInitializeClient() {
		AddonsConfig.load()
		WaypointNavigator.rebuild()

		MediaBridge.start()
		MusicHud.register()
		WaypointHud.register()
		LibrarianHud.register()
		RequestTradeCommand.register()
		DropTradeCommand.register()
		// ECoordCommand.register()

		keyPlayPause = registerKey("Play/Pause", GLFW.GLFW_KEY_F9)
		keyNext = registerKey("Next", GLFW.GLFW_KEY_F10)
		keyPrev = registerKey("Prev", GLFW.GLFW_KEY_F8)
		// Unbound by default (GLFW_KEY_UNKNOWN = -1); user sets it themselves
		// in Options > Controls, same as any other rebindable key.
		keyOpenGui = registerKey("Config menu", GLFW.GLFW_KEY_UNKNOWN)
		keyCycleWaypoint = registerKey("Next eCoord", GLFW.GLFW_KEY_UNKNOWN)

		ClientTickEvents.END_CLIENT_TICK.register {
			while (keyPlayPause.consumeClick()) MediaBridge.playPause()
			while (keyNext.consumeClick()) MediaBridge.next()
			while (keyPrev.consumeClick()) MediaBridge.previous()
			while (keyOpenGui.consumeClick()) openControlScreen()
			while (keyCycleWaypoint.consumeClick()) WaypointNavigator.advance()

			val player = Minecraft.getInstance().player
			if (player == null) {
				enchantmentsLoadedForSession = false
			} else if (!enchantmentsLoadedForSession) {
				val lookup = player.level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
				LibrarianParser.loadRequestedEnchantmentsFromConfig(lookup)
				enchantmentsLoadedForSession = true
			}
		}

		ClientCommandRegistrationCallback.EVENT.register { dispatcher, _ ->
			dispatcher.register(
				ClientCommands.literal("theholychicknaddons")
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
		Minecraft.getInstance().setScreen(AddonsConfigScreen())
	}
}
