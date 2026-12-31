package dev.tomasflopes.musicplayer.ui

import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.log.PlaySource
import dev.tomasflopes.musicplayer.core.model.ref
import dev.tomasflopes.musicplayer.playback.PlayRequest
import dev.tomasflopes.musicplayer.playback.PlaybackController

internal fun PlaybackController.playFrom(
    songs: List<Song>,
    index: Int,
    shuffle: Boolean,
    source: PlaySource,
    picked: Boolean,
    playlistId: Long? = null,
) {
    if (index !in songs.indices) return
    play(PlayRequest(songs.map { it.ref }, index, shuffle, source, picked, playlistId))
}
