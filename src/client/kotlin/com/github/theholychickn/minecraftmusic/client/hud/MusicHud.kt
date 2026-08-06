package com.github.theholychickn.minecraftmusic.client.hud

import com.github.theholychickn.minecraftmusic.client.config.AddonsConfig
import com.github.theholychickn.minecraftmusic.client.core.MediaBridge
import com.github.theholychickn.minecraftmusic.client.data.PlaybackStatus
import com.mojang.authlib.minecraft.client.MinecraftClient
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.resources.Identifier

/**
 * Renders the current track at the very top-center of the screen: title on
 * the first line (scrolling marquee-style if it doesn't fit a fixed-width
 * box), artist smaller/dimmer underneath.
 *
 * Gated on AddonsConfig.data.renderMusicGui — toggled from AddonsConfigScreen.
 *
 * API NOTES (verify against 26.1.2 decompile — these are the standard
 * modern Mojang-mapping shapes but param order / method presence has
 * shifted before):
 *  - GuiGraphics#drawString / #drawCenteredString: (Font, String, x, y, color)
 *    or with a trailing dropShadow boolean — check which overload exists.
 *  - GuiGraphics#enableScissor(x0,y0,x1,y1) / #disableScissor()
 *  - Font#width(String), Font#lineHeight
 *  - HudRenderCallback.EVENT lambda param types (GuiGraphics, DeltaTracker
 *    in newer versions vs. a float tickDelta in older ones)
 */
object MusicHud {

    private const val MAX_TITLE_WIDTH = 200
    private const val SIDE_PADDING = 20
    private const val TOP_MARGIN = 4
    private const val LINE_GAP = 2

    private const val HOLD_MS = 1200L
    private const val PIXELS_PER_SEC = 30.0

    // private val TITLE_COLOR = 0xFFFFFFFF.toInt()
    private val ARTIST_COLOR = 0xFFA0A0A0.toInt()

    private var lastTitle: String? = null
    private var scrollStartMs = 0L

    fun register() {
        HudElementRegistry.attachElementBefore(
            VanillaHudElements.CHAT,
            Identifier.fromNamespaceAndPath("theholychicknaddons", "now_playing"),
            HudElement { guiGraphics, _ -> renderNowPlaying(guiGraphics) }
        )
    }

    private fun renderNowPlaying(graphics: GuiGraphicsExtractor) {
        if (!AddonsConfig.data.renderMusicGui) return

        val track = MediaBridge.current()
        if (track.status == PlaybackStatus.UNKNOWN || track.title.isEmpty()) {
            lastTitle = null
            return
        }

        val minecraft = Minecraft.getInstance()
        val font = minecraft.font
        val screenWidth = minecraft.window.guiScaledWidth

        if (track.title != lastTitle) {
            lastTitle = track.title
            scrollStartMs = System.currentTimeMillis()
        }

        val titleWidth = font.width(track.title)
        val boxWidth = minOf(MAX_TITLE_WIDTH, screenWidth - SIDE_PADDING)
        val boxX = (screenWidth - boxWidth) / 2
        val titleY = TOP_MARGIN

        if (titleWidth <= boxWidth) {
            val x = (screenWidth - titleWidth) / 2
            graphics.text(font, track.title, x, titleY, track.color.toInt(), true)
        } else {
            val offset = scrollOffset(titleWidth - boxWidth)
            graphics.enableScissor(boxX, titleY, boxX + boxWidth, titleY + font.lineHeight)
            graphics.text(font, track.title, boxX - offset.toInt(), titleY, track.color.toInt(), true)
            graphics.disableScissor()
        }

        if (track.artist.isNotEmpty()) {
            val artistWidth = font.width(track.artist)
            val artistX = (screenWidth - artistWidth) / 2
            val artistY = titleY + font.lineHeight + LINE_GAP
            graphics.text(font, track.artist, artistX, artistY, track.color.toInt(), true)
        }
    }

    /** Hold at start -> scroll to end -> hold -> scroll back. Loops. */
    private fun scrollOffset(range: Int): Double {
        if (range <= 0) return 0.0
        val travelMs = (range / PIXELS_PER_SEC * 1000).toLong().coerceAtLeast(200L)
        val cycle = HOLD_MS * 2 + travelMs * 2
        val t = (System.currentTimeMillis() - scrollStartMs) % cycle

        return when {
            t < HOLD_MS -> 0.0
            t < HOLD_MS + travelMs -> (t - HOLD_MS).toDouble() / travelMs * range
            t < HOLD_MS * 2 + travelMs -> range.toDouble()
            else -> range - (t - HOLD_MS * 2 - travelMs).toDouble() / travelMs * range
        }
    }
}
