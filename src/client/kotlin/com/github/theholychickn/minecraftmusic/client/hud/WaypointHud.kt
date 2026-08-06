package com.github.theholychickn.minecraftmusic.client.hud

import com.github.theholychickn.minecraftmusic.client.config.AddonsConfig
import com.github.theholychickn.minecraftmusic.client.core.WaypointNavigator
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.resources.Identifier
import net.minecraft.world.level.Level
import kotlin.math.sqrt

/**
 * Shows the current elytra waypoint (coordinates + straight-line distance)
 * while the player is in the End, gated on the renderECoordWaypoints
 * config toggle. Advancing to the next waypoint is done via the
 * cycle-waypoint keybind in MusicPlayerClient, not from here.
 *
 * Text-only, same as MusicHud/LibrarianHud — a true 3D beam/marker
 * pointing at the location would need world-render hooks this project
 * hasn't verified against 26.1.2 yet, so keeping this consistent with the
 * other HUD elements already in the mod rather than guessing at that API.
 *
 * Level.END as a ResourceKey<Level> constant is standard/stable in
 * current Mojang mappings, but worth a quick check against the decompile
 * if dimension checks ever misbehave.
 */
object WaypointHud {

    private val TEXT_COLOR = 0xFFFFFF55.toInt()

    fun register() {
        HudElementRegistry.attachElementBefore(
            VanillaHudElements.CHAT,
            Identifier.fromNamespaceAndPath("theholychicknaddons", "elytra_waypoint"),
            HudElement { guiGraphics, _ -> render(guiGraphics) }
        )
    }

    private fun render(graphics: GuiGraphicsExtractor) {
        if (!AddonsConfig.data.renderECoordWaypoints) return

        val minecraft = Minecraft.getInstance()
        val player = minecraft.player ?: return
        if (player.level().dimension() != Level.END) return

        val waypoint = WaypointNavigator.current()
        if (waypoint == null) {
            if (WaypointNavigator.exhausted()) {
                drawLine(graphics, "All elytra waypoints visited")
            }
            return
        }

        val pos = player.position()
        val dx = waypoint.x - pos.x
        val dz = waypoint.z - pos.z
        val distance = sqrt(dx * dx + dz * dz).toInt()

        drawLine(graphics, "Elytra: ${waypoint.x}, ${waypoint.y}, ${waypoint.z}  (${distance}m)")
    }

    private fun drawLine(graphics: GuiGraphicsExtractor, text: String) {
        val minecraft = Minecraft.getInstance()
        val font = minecraft.font
        val screenWidth = minecraft.window.guiScaledWidth
        val x = (screenWidth - font.width(text)) / 2
        graphics.text(font, text, x, 4, TEXT_COLOR, true)
    }
}
