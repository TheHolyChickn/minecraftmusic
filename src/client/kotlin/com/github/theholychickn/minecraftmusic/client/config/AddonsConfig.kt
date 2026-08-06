package com.github.theholychickn.minecraftmusic.client.config

import com.google.gson.GsonBuilder
import net.fabricmc.loader.api.FabricLoader
import java.io.File

/** A single elytra location: x/y/z of an end-city loot chest or item frame. */
data class ECoord(val x: Int, val y: Int, val z: Int)

/**
 * Persisted form of a librarian watch entry. We store the enchantment's
 * registry id (a string) rather than the live Holder<Enchantment> itself,
 * since a Holder isn't Gson-serializable and isn't meaningful outside the
 * specific world/registry it came from anyway. Resolved back into a
 * Holder in LibrarianParser.loadRequestedEnchantmentsFromConfig() once a
 * world is joined.
 */
data class RequestedEnchantmentEntry(val enchantmentId: String, val level: Int)

data class AddonsConfigData(
    var eCoords: MutableList<ECoord> = mutableListOf(),
    var renderMusicGui: Boolean = true,
    var requestedEnchantments: MutableList<RequestedEnchantmentEntry> = mutableListOf(),
    var renderECoordWaypoints: Boolean = false
)

/**
 * Loads/saves AddonsConfigData as JSON under the standard Fabric config
 * directory (config/theholychicknaddons.json).
 *
 * Uses com.google.gson directly instead of adding a new dependency —
 * Minecraft ships Gson already and Fabric Loader depends on it too, so
 * it's reliably on the classpath at runtime without touching build.gradle.
 */
object AddonsConfig {

    private val gson = GsonBuilder().setPrettyPrinting().create()

    private val configFile: File by lazy {
        File(FabricLoader.getInstance().configDir.toFile(), "theholychicknaddons.json")
    }

    var data: AddonsConfigData = AddonsConfigData()
        private set

    fun load() {
        val loaded = if (configFile.exists()) {
            runCatching {
                configFile.reader().use { gson.fromJson(it, AddonsConfigData::class.java) }
            }.getOrNull()
        } else {
            null
        }

        // Gson instantiates the target object without going through the
        // Kotlin constructor, so any field missing from an older/partial
        // JSON file comes back null instead of falling back to the
        // declared default value — guard the list fields explicitly
        // rather than trusting the data class defaults to kick in here.
        data = AddonsConfigData(
            eCoords = loaded?.eCoords ?: mutableListOf(),
            renderMusicGui = loaded?.renderMusicGui ?: true,
            requestedEnchantments = loaded?.requestedEnchantments ?: mutableListOf(),
            renderECoordWaypoints = loaded?.renderECoordWaypoints ?: false
        )

        save()
    }

    fun save() {
        runCatching {
            configFile.parentFile?.mkdirs()
            configFile.writer().use { gson.toJson(data, it) }
        }
    }
}
