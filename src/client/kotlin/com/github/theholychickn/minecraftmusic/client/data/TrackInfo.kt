package com.github.theholychickn.minecraftmusic.client.data

data class TrackInfo(
    val title: String,
    val artist: String,
    val status: PlaybackStatus,
    val color: Long,
) {
    companion object {
        val EMPTY = TrackInfo("", "", PlaybackStatus.UNKNOWN, 0)
    }
}
