package dev.tomasflopes.musicplayer.playback

import dev.tomasflopes.musicplayer.core.model.SongRef
import dev.tomasflopes.musicplayer.core.model.log.PlaySource

data class PlayRequest(
    val songs: List<SongRef>,
    val startIndex: Int,
    val shuffle: Boolean,
    val source: PlaySource,
    val picked: Boolean,
    val playlistId: Long? = null,
    val mixId: Long? = null,
    val soloSeed: Long? = null,
    val laneSeed: Long? = null,
)
