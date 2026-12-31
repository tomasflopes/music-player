package dev.tomasflopes.musicplayer.playback.queue

import dev.tomasflopes.musicplayer.core.model.SongRef
import dev.tomasflopes.musicplayer.core.model.log.PlaySource
import dev.tomasflopes.musicplayer.core.model.queue.LaneDay
import dev.tomasflopes.musicplayer.core.model.queue.RefillSeed

data class QueueEntry(
    val ref: SongRef,
    val source: PlaySource,
    val manual: Boolean,
    val playlistId: Long? = null,
    val mixId: Long? = null,
    val soloSeed: Long? = null,
    val laneSeed: Long? = null,
) {
    val refillSeed: RefillSeed?
        get() =
            mixId?.let(RefillSeed::Mix)
                ?: soloSeed?.let(RefillSeed::Song)
                ?: laneSeed?.let(LaneDay::unpack)?.let(RefillSeed::Lane)
}

enum class RepeatMode { OFF, ALL, ONE }

data class QueueSnapshot(
    val entries: List<QueueEntry>,
    val originalOrder: List<SongRef>,
    val index: Int,
    val shuffled: Boolean,
    val repeatMode: RepeatMode,
)
