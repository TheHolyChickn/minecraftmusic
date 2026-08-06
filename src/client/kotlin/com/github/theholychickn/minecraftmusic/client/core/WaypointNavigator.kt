package com.github.theholychickn.minecraftmusic.client.core

import com.github.theholychickn.minecraftmusic.client.config.AddonsConfig
import com.github.theholychickn.minecraftmusic.client.config.ECoord

/**
 * Builds a nearest-neighbour walk over the configured eCoords list:
 * starts at the coordinate closest to (0,0), then always steps to
 * whichever remaining coordinate is closest to the current one. Each
 * coordinate is removed from the remaining pool once visited, so the walk
 * never repeats one.
 *
 * Distance is horizontal (x,z) only — "closest to (0,0)" is a 2D
 * reference, and an elytra pickup is found by walking to a horizontal
 * position, not by matching height.
 *
 * rebuild() recomputes the whole walk and resets to the first waypoint.
 * Call it whenever eCoords changes (config screen toggle, /addecoord,
 * /removeecoord) or at startup after the config loads.
 */
object WaypointNavigator {

    private var order: List<ECoord> = emptyList()
    private var index: Int = -1

    fun rebuild() {
        val remaining = AddonsConfig.data.eCoords.toMutableList()
        val path = mutableListOf<ECoord>()

        if (remaining.isEmpty()) {
            order = emptyList()
            index = -1
            return
        }

        var current = remaining.minByOrNull { horizontalDistSq(it, 0, 0) }!!
        path.add(current)
        remaining.remove(current)

        while (remaining.isNotEmpty()) {
            val next = remaining.minByOrNull { horizontalDistSq(it, current.x, current.z) }!!
            path.add(next)
            remaining.remove(next)
            current = next
        }

        order = path
        index = 0
    }

    /** Currently displayed waypoint, or null if the list is empty / exhausted. */
    fun current(): ECoord? = order.getOrNull(index)

    /** True once every waypoint in the current walk has already been shown. */
    fun exhausted(): Boolean = order.isNotEmpty() && index >= order.size

    /**
     * Advances to the next waypoint in the walk. Stops at the last one
     * rather than wrapping back to the start — looping would mean
     * showing a coordinate a second time, which is exactly what this is
     * meant to avoid.
     */
    fun advance() {
        if (order.isEmpty()) return
        if (index < order.size - 1) index++ else index = order.size
    }

    private fun horizontalDistSq(coord: ECoord, x: Int, z: Int): Long {
        val dx = (coord.x - x).toLong()
        val dz = (coord.z - z).toLong()
        return dx * dx + dz * dz
    }
}
