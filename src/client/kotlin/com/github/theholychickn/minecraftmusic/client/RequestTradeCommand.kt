package com.github.theholychickn.minecraftmusic.client

import com.github.theholychickn.minecraftmusic.client.core.EnchantRequest
import com.github.theholychickn.minecraftmusic.client.core.LibrarianParser
import com.mojang.brigadier.arguments.StringArgumentType
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback
import net.fabricmc.fabric.api.client.command.v2.ClientCommands
import net.minecraft.client.Minecraft
import net.minecraft.commands.SharedSuggestionProvider
import net.minecraft.core.registries.Registries
import net.minecraft.network.chat.Component
import net.minecraft.resources.Identifier
import net.minecraft.resources.ResourceKey
import kotlin.streams.toList

/**
 * `/requesttrade <enchantment id>` — e.g. `/requesttrade minecraft:sharpness`.
 * Resolves the enchantment's max level via the registry and adds it to
 * LibrarianParser.requestTrades so LibrarianHud starts watching for it.
 * Also persisted to config so the watch list survives a restart — see
 * LibrarianParser.syncRequestedEnchantmentsToConfig().
 *
 * API NOTES:
 *  - Enchantments are data-driven (per-world registry, not a fixed built-in
 *    one) since 1.20.5ish, so we go through the player's registryAccess,
 *    not a static registry — confirmed shape:
 *    player.level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
 *  - HolderLookup#get(ResourceKey) returning Optional<Holder.Reference<T>>
 *    is the standard shape; if this doesn't resolve, getOrThrow(key) is the
 *    likely alternative (throws instead of returning empty).
 */
object RequestTradeCommand {

    fun register() {
        ClientCommandRegistrationCallback.EVENT.register { dispatcher, _ ->
            dispatcher.register(
                ClientCommands.literal("requesttrade")
                    .then(
                        ClientCommands.argument("enchantment", StringArgumentType.greedyString())
                            .suggests { _, builder -> suggestEnchantments(builder) }
                            .executes { context ->
                                requestTrade(StringArgumentType.getString(context, "enchantment"))
                                1
                            }
                    )
            )
        }
    }

    private fun requestTrade(raw: String) {
        val player = Minecraft.getInstance().player ?: return

        val id = Identifier.tryParse(raw)
        if (id == null) {
            player.sendSystemMessage(Component.literal("Not a valid identifier: $raw"))
            return
        }

        val key = ResourceKey.create(Registries.ENCHANTMENT, id)
        val lookup = player.level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
        val holder = lookup.get(key).orElse(null)

        if (holder == null) {
            player.sendSystemMessage(Component.literal("Unknown enchantment: $id"))
            return
        }

        val maxLevel = holder.value().maxLevel
        val request = EnchantRequest(holder, maxLevel)

        // Replace any existing watch on the same enchantment rather than
        // letting duplicates pile up.
        LibrarianParser.requestTrades.removeAll { it.enchantment.value() === holder.value() }
        LibrarianParser.requestTrades.add(request)
        LibrarianParser.syncRequestedEnchantmentsToConfig()

        player.sendSystemMessage(Component.literal("Watching for ${request.displayName()}"))
    }

    fun suggestEnchantments(
        builder: com.mojang.brigadier.suggestion.SuggestionsBuilder
    ): java.util.concurrent.CompletableFuture<com.mojang.brigadier.suggestion.Suggestions> {
        val player = Minecraft.getInstance().player
            ?: return builder.buildFuture()

        val ids = player.level().registryAccess()
            .lookupOrThrow(Registries.ENCHANTMENT)
            .listElementIds()
            .toList()
            .mapNotNull { it.identifier() }


        return SharedSuggestionProvider.suggestResource(ids, builder)
    }

}
