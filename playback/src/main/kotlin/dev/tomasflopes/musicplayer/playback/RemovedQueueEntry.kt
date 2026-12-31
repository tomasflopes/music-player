package dev.tomasflopes.musicplayer.playback

import dev.tomasflopes.musicplayer.core.model.SongRef
import dev.tomasflopes.musicplayer.core.model.log.PlaySource

data class RemovedQueueEntry(
    val index: Int,
    val ref: SongRef,
    val source: PlaySource,
    val manual: Boolean,
    val playlistId: Long?,
    val wasCurrent: Boolean,
    val positionMs: Long,
    val wasPlaying: Boolean,
    val mixId: Long? = null,
    val soloSeed: Long? = null,
    val laneSeed: Long? = null,
)
