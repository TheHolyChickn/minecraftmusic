package com.github.theholychickn.minecraftmusic.client.core

import com.github.theholychickn.minecraftmusic.client.data.PlaybackStatus
import com.github.theholychickn.minecraftmusic.client.data.TrackInfo
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

/**
 * Bridges to any MPRIS-compatible player via the `playerctl` CLI, instead of
 * embedding a full D-Bus Java stack (dbus-java + jnr-unixsocket) just to poll
 * metadata. playerctl already talks MPRIS for us and is a single binary dep
 * on the user's system (not the mod jar).
 *
 * Requires `playerctl` installed and on PATH. If it's missing, `poll()` will
 * just fail quietly and current() will report TrackInfo.EMPTY.
 */
object MediaBridge {

    private val executor = Executors.newSingleThreadScheduledExecutor { r ->
        Thread(r, "minecraft-music-hud-poller").apply { isDaemon = true }
    }

    private val currentTrack = AtomicReference(TrackInfo.EMPTY)

    // unlikely to appear inside real metadata, used to split the format string
    private const val DELIM = "\u241F"

    private var pollTask: java.util.concurrent.ScheduledFuture<*>? = null

    /**
     * Starts polling playerctl to find the current song.
     * @param pollIntervalMs The delay between each poll, in ms.
     */
    fun start(pollIntervalMs: Long = 1000L) {
        pollTask?.cancel(false)
        pollTask = executor.scheduleWithFixedDelay({
            runCatching { poll() }.onFailure {
                // playerctl missing, no player running, D-Bus session absent, etc.
                currentTrack.set(TrackInfo.EMPTY)
            }
        }, 0L, pollIntervalMs, TimeUnit.MILLISECONDS)
    }

    /**
     * Stops the current polling process if running.
     */
    fun stop() = pollTask?.cancel(false)

    /**
     * Returns a [TrackInfo] for the current track.
     * Only reads cached data, so it's safe to call from the render thread.
     * Only updates if [pollTask] is running.
     */
    fun current(): TrackInfo = currentTrack.get()

    /** Play/pause the current track */
    fun playPause() = runAsync("play-pause")
    /** Skip to the next track */
    fun next() = runAsync("next")
    /** Goes back to the previous track */
    fun previous() = runAsync("previous")


    // helper function to run a playerctl command
    private fun runAsync(vararg args: String) {
        executor.execute {
            runCatching {
                ProcessBuilder("playerctl", *args)
                    .redirectErrorStream(true)
                    .start()
                    .waitFor(2, TimeUnit.SECONDS)
            }
        }
    }

    // polls for track info
    private fun poll() {
        val format = listOf("{{status}}", "{{title}}", "{{artist}}").joinToString(DELIM)
        val process = ProcessBuilder("playerctl", "metadata", "--format", format)
            .redirectErrorStream(true)
            .start()

        val finished = process.waitFor(2, TimeUnit.SECONDS)
        if (!finished) {
            process.destroyForcibly()
            currentTrack.set(TrackInfo.EMPTY)
            return
        }

        val output = process.inputStream.bufferedReader().readText().trim()
        if (process.exitValue() != 0 || output.isEmpty()) {
            // no player running or nothing playing
            currentTrack.set(TrackInfo.EMPTY)
            return
        }

        val parts = output.split(DELIM)
        val status = parts.getOrNull(0)?.trim().orEmpty().trim().run {
            when (this) {
                "playing" -> PlaybackStatus.PLAYING
                "paused" -> PlaybackStatus.PAUSED
                "stopped" -> PlaybackStatus.STOPPED
                else -> PlaybackStatus.UNKNOWN
            }
        }
        val title = parts.getOrNull(1)?.trim().orEmpty()
        val artist = parts.getOrNull(2)?.trim().orEmpty()

        currentTrack.set(TrackInfo(title, artist, status))
    }
}