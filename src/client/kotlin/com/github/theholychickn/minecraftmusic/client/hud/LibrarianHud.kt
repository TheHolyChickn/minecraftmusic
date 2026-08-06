package com.github.theholychickn.minecraftmusic.client

import com.github.theholychickn.minecraftmusic.client.core.EnchantDisplay
import com.github.theholychickn.minecraftmusic.client.core.EnchantRequest
import com.github.theholychickn.minecraftmusic.client.core.LibrarianParser
import com.github.theholychickn.minecraftmusic.client.core.singleEnchantmentOrNull
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.gui.screens.inventory.MerchantScreen
import net.minecraft.client.resources.sounds.SimpleSoundInstance
import net.minecraft.resources.Identifier
import net.minecraft.sounds.SoundEvents
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import org.lwjgl.glfw.GLFW

/**
 * While a Librarian's trade screen is open, renders each watched
 * EnchantRequest: green with the price if it's currently on offer for
 * <=21 emeralds (plus a ding + brief close-block the first time), red
 * (name only) otherwise.
 *
 * UNCONFIRMED SPOTS (flagging rather than guessing silently, per the
 * pattern that's bitten us before on this project):
 *  - GuiGraphicsExtractor#renderItem(ItemStack, x, y) — item-icon draw
 *    call, same idea as #text() but unverified exact signature/overload.
 *  - ScreenEvents.afterTick(screen) — per-instance tick event; same one
 *    used to fix the trade-offers-empty timing bug earlier, so fairly
 *    trusted at this point, but still not doc-confirmed for 26.1.2.
 *
 * Escape/inventory-key blocking only covers keyboard-driven closes —
 * clicking outside the GUI bounds closes it through a different path
 * (mouse handling) that this doesn't intercept. Flagging rather than
 * quietly pretending the close-block is airtight.
 */
object LibrarianHud {

    private const val MAX_GOOD_PRICE = 21
    private const val CLOSE_BLOCK_MS = 1000L
    private const val ICON_SIZE = 16
    private const val LINE_HEIGHT = 18
    private const val START_Y = 40

    private val GREEN = 0xFF55FF55.toInt()
    private val RED = 0xFFFF5555.toInt()

    private var closeBlockedUntil = 0L
    private val alreadyDinged = mutableSetOf<EnchantRequest>()

    fun register() {
        ScreenEvents.AFTER_INIT.register { _, screen, _, _ ->
            if (screen is MerchantScreen && LibrarianParser.checkLibrarian(screen)) {
                onLibrarianOpened(screen)
            }
        }
    }

    private fun onLibrarianOpened(screen: MerchantScreen) {
        LibrarianParser.emission = emptyMap()
        alreadyDinged.clear()
        closeBlockedUntil = 0L

        ScreenKeyboardEvents.allowKeyPress(screen).register { _, key ->
            val blocked = System.currentTimeMillis() < closeBlockedUntil &&
                    (key.input() == GLFW.GLFW_KEY_ESCAPE || key.input() == GLFW.GLFW_KEY_E)
            !blocked
        }

        // Trade offers arrive on a separate packet after the screen opens —
        // same async-timing issue as before, so keep refreshing until (and
        // after) they show up rather than reading them once.
        ScreenEvents.afterTick(screen).register {
            LibrarianParser.send(screen.menu.offers)
        }

        ScreenEvents.afterBackground(screen).register { _, graphics, _, _, _ -> render(graphics) }
    }

    private fun render(graphics: GuiGraphicsExtractor) {
        val screen = Minecraft.getInstance().screen
        if (screen !is MerchantScreen || !LibrarianParser.checkLibrarian(screen)) return

        val trades = LibrarianParser.emission
        if (trades.isEmpty()) return

        val font = Minecraft.getInstance().font
        val screenWidth = Minecraft.getInstance().window.guiScaledWidth
        var y = START_Y

        for ((cost, book) in trades.entries.sortedBy { it.key }) {
            val (enchantment, level) = book.singleEnchantmentOrNull() ?: continue

            val requested = LibrarianParser.requestTrades.firstOrNull { it.matches(book) }
            val isGoodDeal = requested != null && cost <= MAX_GOOD_PRICE
            val color = if (isGoodDeal) GREEN else RED

            if (isGoodDeal) {
                if (requested !in alreadyDinged) {
                    alreadyDinged.add(requested)
                    closeBlockedUntil = System.currentTimeMillis() + CLOSE_BLOCK_MS
                    Minecraft.getInstance().soundManager.play(
                        SimpleSoundInstance.forUI(SoundEvents.EXPERIENCE_ORB_PICKUP, 1.0f)
                    )
                }
            }


            val label = "${EnchantDisplay.name(enchantment, level)}  -  $cost emeralds"
            val labelWidth = font.width(label)
            val totalWidth = ICON_SIZE + 4 + labelWidth + 4 + ICON_SIZE

            var x = (screenWidth - totalWidth) / 2
            val textY = y + (ICON_SIZE - font.lineHeight) / 2

            graphics.item(book, x, y)
            x += ICON_SIZE + 4

            graphics.text(font, label, x, textY, color, true)
            x += labelWidth + 4

            graphics.item(ItemStack(Items.EMERALD), x, y)

            y += LINE_HEIGHT

        }
    }
}