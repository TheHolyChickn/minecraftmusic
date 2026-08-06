package com.github.theholychickn.minecraftmusic.client.hud

import com.github.theholychickn.minecraftmusic.client.core.MediaBridge
import com.github.theholychickn.minecraftmusic.client.data.PlaybackStatus
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component

/**
 * Opened via the /musicplayer command or the user-configurable open-GUI
 * keybind. This is the tradeoff for real clickable buttons instead of the
 * HUD-only F8/F9/F10 keybinds — like any Screen, it captures mouse/keyboard
 * input while open (Esc closes it, standard Screen behavior).
 *
 * Rebuilt against current Fabric docs: Screen#render(GuiGraphics, ...) is
 * gone too — it's extractRenderState(GuiGraphicsExtractor, mouseX, mouseY,
 * delta) now, and it must call super.extractRenderState(...) first or the
 * background/widgets won't draw. Button.builder(...).bounds(x,y,w,h).build()
 * is unchanged. Colors are ARGB now (0xFFFFFFFF, not 0xFFFFFF).
 */
class MusicControlScreen : Screen(Component.literal("Music Player")) {

    private lateinit var playPauseButton: Button

    override fun init() {
        val centerX = width / 2
        val buttonY = height / 2
        val buttonWidth = 60
        val gap = 10

        addRenderableWidget(
            Button.builder(Component.literal("<< Prev")) { MediaBridge.previous() }
                .bounds(centerX - buttonWidth * 3 / 2 - gap, buttonY, buttonWidth, 20)
                .build()
        )

        playPauseButton = Button.builder(Component.literal(playPauseLabel())) {
            MediaBridge.playPause()
        }.bounds(centerX - buttonWidth / 2, buttonY, buttonWidth, 20).build()
        addRenderableWidget(playPauseButton)

        addRenderableWidget(
            Button.builder(Component.literal("Next >>")) { MediaBridge.next() }
                .bounds(centerX + buttonWidth / 2 + gap, buttonY, buttonWidth, 20)
                .build()
        )
    }

    override fun extractRenderState(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, delta: Float) {

        // Keep the button label in sync with actual playback state, in case
        // it changed from outside this screen (e.g. via keybind, or from
        // another app entirely).
        playPauseButton.message = Component.literal(playPauseLabel())

        super.extractRenderState(graphics, mouseX, mouseY, delta)

        val track = MediaBridge.current()
        val label = if (track.title.isEmpty()) "Nothing playing" else "${track.title} \u2014 ${track.artist}"
        val labelX = (width - font.width(label)) / 2
        graphics.text(font, label, labelX, (height / 2) - 30, 0xFFFFFFFF.toInt(), true)
    }

    private fun playPauseLabel(): String =
        if (MediaBridge.current().status == PlaybackStatus.PLAYING) "Pause" else "Play"

    override fun isPauseScreen(): Boolean = false
}
