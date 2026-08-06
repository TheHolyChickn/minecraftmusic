package com.github.theholychickn.minecraftmusic.client.hud

import com.github.theholychickn.minecraftmusic.client.config.AddonsConfig
import com.github.theholychickn.minecraftmusic.client.core.MediaBridge
import com.github.theholychickn.minecraftmusic.client.core.WaypointNavigator
import com.github.theholychickn.minecraftmusic.client.data.PlaybackStatus
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component

/**
 * Opened via the /musicplayer command or the user-configurable open-GUI
 * keybind. Started out as pure transport controls (this used to be
 * MusicControlScreen); now also carries the mod's two on/off toggles,
 * since a second screen just for two checkboxes wasn't worth it.
 *
 * Same Screen-API notes as before: extractRenderState(GuiGraphicsExtractor,
 * mouseX, mouseY, delta) replaces render(), must call
 * super.extractRenderState(...) first or the background/widgets won't
 * draw, and colors are ARGB (0xFFFFFFFF, not 0xFFFFFF).
 */
class AddonsConfigScreen : Screen(Component.literal("Mod Settings")) {

    private lateinit var playPauseButton: Button
    private lateinit var musicHudButton: Button
    private lateinit var waypointButton: Button

    override fun init() {
        val centerX = width / 2
        val transportY = height / 2 - 40
        val buttonWidth = 60
        val gap = 10

        addRenderableWidget(
            Button.builder(Component.literal("<< Prev")) { MediaBridge.previous() }
                .bounds(centerX - buttonWidth * 3 / 2 - gap, transportY, buttonWidth, 20)
                .build()
        )

        playPauseButton = Button.builder(Component.literal(playPauseLabel())) {
            MediaBridge.playPause()
        }.bounds(centerX - buttonWidth / 2, transportY, buttonWidth, 20).build()
        addRenderableWidget(playPauseButton)

        addRenderableWidget(
            Button.builder(Component.literal("Next >>")) { MediaBridge.next() }
                .bounds(centerX + buttonWidth / 2 + gap, transportY, buttonWidth, 20)
                .build()
        )

        val toggleWidth = 200
        val toggleX = centerX - toggleWidth / 2

        musicHudButton = Button.builder(Component.literal(musicHudLabel())) {
            AddonsConfig.data.renderMusicGui = !AddonsConfig.data.renderMusicGui
            AddonsConfig.save()
            musicHudButton.message = Component.literal(musicHudLabel())
        }.bounds(toggleX, transportY + 30, toggleWidth, 20).build()
        addRenderableWidget(musicHudButton)

        waypointButton = Button.builder(Component.literal(waypointLabel())) {
            AddonsConfig.data.renderECoordWaypoints = !AddonsConfig.data.renderECoordWaypoints
            if (AddonsConfig.data.renderECoordWaypoints) WaypointNavigator.rebuild()
            AddonsConfig.save()
            waypointButton.message = Component.literal(waypointLabel())
        }.bounds(toggleX, transportY + 55, toggleWidth, 20).build()
        addRenderableWidget(waypointButton)

        addRenderableWidget(
            Button.builder(Component.literal("Done")) { Minecraft.getInstance().setScreen(null) }
                .bounds(toggleX, transportY + 85, toggleWidth, 20)
                .build()
        )
    }

    override fun extractRenderState(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, delta: Float) {
        playPauseButton.message = Component.literal(playPauseLabel())

        super.extractRenderState(graphics, mouseX, mouseY, delta)

        val track = MediaBridge.current()
        val label = if (track.title.isEmpty()) "Nothing playing" else "${track.title} \u2014 ${track.artist}"
        val labelX = (width - font.width(label)) / 2
        graphics.text(font, label, labelX, (height / 2) - 70, 0xFFFFFFFF.toInt(), true)
    }

    private fun playPauseLabel(): String =
        if (MediaBridge.current().status == PlaybackStatus.PLAYING) "Pause" else "Play"

    private fun musicHudLabel(): String =
        "Music HUD: ${if (AddonsConfig.data.renderMusicGui) "ON" else "OFF"}"

    private fun waypointLabel(): String =
        "Elytra Waypoints: ${if (AddonsConfig.data.renderECoordWaypoints) "ON" else "OFF"}"

    override fun isPauseScreen(): Boolean = false
}
