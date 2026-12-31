package dev.tomasflopes.musicplayer.playback

import dev.tomasflopes.musicplayer.core.model.SongRef
import dev.tomasflopes.musicplayer.core.model.log.PlaySource
import dev.tomasflopes.musicplayer.core.model.queue.RefillSeed

data class RemovedQueueEntry(
    val index: Int,
    val ref: SongRef,
    val source: PlaySource,
    val manual: Boolean,
    val playlistId: Long?,
    val wasCurrent: Boolean,
    val positionMs: Long,
    val wasPlaying: Boolean,
    val seed: RefillSeed? = null,
)
