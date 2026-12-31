package dev.tomasflopes.musicplayer.playback

import dev.tomasflopes.musicplayer.core.model.SongRef
import dev.tomasflopes.musicplayer.core.model.log.PlaySource
import dev.tomasflopes.musicplayer.core.model.queue.RefillSeed

data class PlayRequest(
    val songs: List<SongRef>,
    val startIndex: Int,
    val shuffle: Boolean,
    val source: PlaySource,
    val picked: Boolean,
    val playlistId: Long? = null,
    val seed: RefillSeed? = null,
)
