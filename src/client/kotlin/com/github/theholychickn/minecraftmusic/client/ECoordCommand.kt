package com.github.theholychickn.minecraftmusic.client

import com.github.theholychickn.minecraftmusic.client.config.AddonsConfig
import com.github.theholychickn.minecraftmusic.client.config.ECoord
import com.github.theholychickn.minecraftmusic.client.core.WaypointNavigator
import com.mojang.brigadier.arguments.IntegerArgumentType
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback
import net.fabricmc.fabric.api.client.command.v2.ClientCommands
import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Component

/**
 * `/addecoord <x> <y> <z>` and `/removeecoord <x> <y> <z>` manage the
 * eCoords list backing the elytra-waypoint HUD (WaypointHud /
 * WaypointNavigator). Both persist to config and rebuild the
 * nearest-neighbour walk immediately, so edits take effect without a
 * relog.
 */
object ECoordCommand {

    fun register() {
        ClientCommandRegistrationCallback.EVENT.register { dispatcher, _ ->
            dispatcher.register(
                ClientCommands.literal("addecoord")
                    .then(ClientCommands.argument("x", IntegerArgumentType.integer())
                        .then(ClientCommands.argument("y", IntegerArgumentType.integer())
                            .then(ClientCommands.argument("z", IntegerArgumentType.integer())
                                .executes { context ->
                                    addCoord(
                                        IntegerArgumentType.getInteger(context, "x"),
                                        IntegerArgumentType.getInteger(context, "y"),
                                        IntegerArgumentType.getInteger(context, "z")
                                    )
                                    1
                                }
                            )))
            )

            dispatcher.register(
                ClientCommands.literal("removeecoord")
                    .then(ClientCommands.argument("x", IntegerArgumentType.integer())
                        .then(ClientCommands.argument("y", IntegerArgumentType.integer())
                            .then(ClientCommands.argument("z", IntegerArgumentType.integer())
                                .executes { context ->
                                    removeCoord(
                                        IntegerArgumentType.getInteger(context, "x"),
                                        IntegerArgumentType.getInteger(context, "y"),
                                        IntegerArgumentType.getInteger(context, "z")
                                    )
                                    1
                                }
                            )))
            )
        }
    }

    private fun addCoord(x: Int, y: Int, z: Int) {
        val player = Minecraft.getInstance().player ?: return
        AddonsConfig.data.eCoords.add(ECoord(x, y, z))
        AddonsConfig.save()
        WaypointNavigator.rebuild()
        player.sendSystemMessage(Component.literal("Added elytra coordinate: $x, $y, $z"))
    }

    private fun removeCoord(x: Int, y: Int, z: Int) {
        val player = Minecraft.getInstance().player ?: return
        val removed = AddonsConfig.data.eCoords.removeAll { it.x == x && it.y == y && it.z == z }
        if (removed) {
            AddonsConfig.save()
            WaypointNavigator.rebuild()
            player.sendSystemMessage(Component.literal("Removed elytra coordinate: $x, $y, $z"))
        } else {
            player.sendSystemMessage(Component.literal("No matching coordinate found: $x, $y, $z"))
        }
    }
}