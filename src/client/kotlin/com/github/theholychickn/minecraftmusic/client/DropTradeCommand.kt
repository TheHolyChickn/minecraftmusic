package com.github.theholychickn.minecraftmusic.client

import com.github.theholychickn.minecraftmusic.client.core.EnchantRequest
import com.github.theholychickn.minecraftmusic.client.core.LibrarianParser
import com.mojang.brigadier.arguments.StringArgumentType
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback
import net.fabricmc.fabric.api.client.command.v2.ClientCommands
import net.minecraft.client.Minecraft
import net.minecraft.core.registries.Registries
import net.minecraft.network.chat.Component
import net.minecraft.resources.Identifier
import net.minecraft.resources.ResourceKey

object DropTradeCommand {

    fun register() {
        ClientCommandRegistrationCallback.EVENT.register { dispatcher, _ ->
            dispatcher.register(
                ClientCommands.literal("droptrade")
                    .then(
                        ClientCommands.argument("enchantment", StringArgumentType.greedyString())
                            .suggests { _, builder -> RequestTradeCommand.suggestEnchantments(builder) }
                            .executes { context ->
                                dropTrade(StringArgumentType.getString(context, "enchantment"))
                                1
                            }
                    )
            )
        }
    }

    private fun dropTrade(raw: String) {
        val player = Minecraft.getInstance().player ?: return

        val id = Identifier.tryParse(raw)
        if (id == null) {
            player.sendSystemMessage(Component.literal("Not a valid identifier: $raw"))
            return
        }

        val key = ResourceKey.create(Registries.ENCHANTMENT, id)
        val lookup = player.level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
        val holder = lookup.get(key).orElse(null) ?: run {
            player.sendSystemMessage(Component.literal("Unknown enchantment: $id"))
            return
        }

        val maxLevel = holder.value().maxLevel
        LibrarianParser.requestTrades.removeAll { it.enchantment.value() == holder.value() }
    }
}