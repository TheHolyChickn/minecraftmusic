package com.github.theholychickn.minecraftmusic.client.core

import com.github.theholychickn.minecraftmusic.client.config.AddonsConfig
import com.github.theholychickn.minecraftmusic.client.config.RequestedEnchantmentEntry
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.gui.screens.inventory.MerchantScreen
import net.minecraft.core.Holder
import net.minecraft.core.HolderLookup
import net.minecraft.core.component.DataComponents
import net.minecraft.core.registries.Registries
import net.minecraft.resources.Identifier
import net.minecraft.resources.ResourceKey
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.item.enchantment.Enchantment
import net.minecraft.world.item.trading.MerchantOffer

object LibrarianParser {
    /** cost in emeralds -> the enchanted book being offered for that cost */
    var emission: Map<Int, ItemStack> = emptyMap()

    val requestTrades: MutableList<EnchantRequest> = mutableListOf()

    /**
     * Checks if the open screen is a Librarian.
     * @param screen The GUI screen that was opened.
     * @return True iff the screen is a Librarian.
     */
    fun checkLibrarian(screen: Screen): Boolean
            = if (screen is MerchantScreen) {
        screen.title.string == "Librarian"
    } else {
        emission = emptyMap()
        false
    }

    fun send(offers: List<MerchantOffer>) {
        emission = accessTrades(offers).filter { (k, v) ->
            k.item == Items.EMERALD && v.item == Items.ENCHANTED_BOOK
        }.map { (k, v) -> k.count to v }.toMap()
    }

    /**
     * Returns a map of cost in emeralds to the output
     */
    private fun accessTrades(offers: List<MerchantOffer>): Map<ItemStack, ItemStack> = offers.associate { offer ->
        (if (offer.baseCostA.item == Items.EMERALD) offer.baseCostA else offer.costB) to offer.result
    }

    /**
     * Pushes the current watch list out to the config file as (id, level)
     * pairs. Call this any time requestTrades is added to or removed from
     * (see RequestTradeCommand / DropTradeCommand), so watched
     * enchantments survive a restart.
     */
    fun syncRequestedEnchantmentsToConfig() {
        AddonsConfig.data.requestedEnchantments = requestTrades.mapNotNull { it.toConfigEntry() }.toMutableList()
        AddonsConfig.save()
    }

    /**
     * Resolves the persisted (id, level) pairs from config back into live
     * Holders and loads them into requestTrades. Needs a registry lookup,
     * which is only available once a world is joined — call this once per
     * session as soon as the player exists, same timing constraint
     * RequestTradeCommand already works around. Overwrites whatever is
     * currently in requestTrades, so only call this on session start,
     * not after the player has already been actively adding requests.
     */
    fun loadRequestedEnchantmentsFromConfig(lookup: HolderLookup<Enchantment>) {
        requestTrades.clear()
        AddonsConfig.data.requestedEnchantments.forEach { entry ->
            val id = Identifier.tryParse(entry.enchantmentId) ?: return@forEach
            val key = ResourceKey.create(Registries.ENCHANTMENT, id)
            val holder = lookup.get(key).orElse(null) ?: return@forEach
            requestTrades.add(EnchantRequest(holder, entry.level))
        }
    }
}

data class EnchantRequest(val enchantment: Holder<Enchantment>, val level: Int) {

    /** True if the given book ItemStack carries this exact enchantment+level. */
    fun matches(bookStack: ItemStack): Boolean {
        val stored = bookStack.get(DataComponents.STORED_ENCHANTMENTS) ?: return false
        return stored.getLevel(enchantment) == level
    }

    fun displayName(): String = EnchantDisplay.name(enchantment, level)
}

/**
 * Recovers the registry id backing this Holder so it can be written to
 * config as a plain string. Holder#unwrapKey() is the standard way to do
 * this in current Mojang mappings; returns null for a holder that was
 * never registered (shouldn't happen for anything sourced from a
 * HolderLookup, but cheap to guard against).
 */
fun EnchantRequest.toConfigEntry(): RequestedEnchantmentEntry? {
    val key = enchantment.unwrapKey().orElse(null) ?: return null
    return RequestedEnchantmentEntry(key.identifier().toString(), level)
}

/** Formats an enchantment+level pair for display, e.g. "Sharpness V". */
object EnchantDisplay {
    fun name(enchantment: Holder<Enchantment>, level: Int): String {
        // Enchantment#description() is a reasonable bet for the plain
        // translated name (no level baked in) - worth a quick check if this
        // doesn't resolve, Mojang has moved name lookups around before.
        val name = enchantment.value().description().string
        return "$name ${toRoman(level)}"
    }

    private fun toRoman(n: Int): String {
        val numerals = listOf(10 to "X", 9 to "IX", 5 to "V", 4 to "IV", 1 to "I")
        var remaining = n
        val sb = StringBuilder()
        for ((value, symbol) in numerals) {
            while (remaining >= value) {
                sb.append(symbol)
                remaining -= value
            }
        }
        return if (sb.isEmpty()) n.toString() else sb.toString()
    }
}

/**
 * Reads the (enchantment, level) pair off an arbitrary enchanted book
 * ItemStack — as opposed to EnchantRequest.matches(), which checks a book
 * against a *known* enchantment, this is for displaying whatever book a
 * trade happens to be offering, sight-unseen. Librarian trades only ever
 * offer a single enchantment per book, so first entry is sufficient.
 */
fun ItemStack.singleEnchantmentOrNull(): Pair<Holder<Enchantment>, Int>? {
    val stored = get(DataComponents.STORED_ENCHANTMENTS) ?: return null
    val entry = stored.entrySet().firstOrNull() ?: return null
    return entry.key to entry.intValue
}