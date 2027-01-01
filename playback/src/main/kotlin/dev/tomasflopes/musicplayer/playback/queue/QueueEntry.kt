package dev.tomasflopes.musicplayer.playback.queue

import dev.tomasflopes.musicplayer.core.model.SongRef
import dev.tomasflopes.musicplayer.core.model.log.PlaySource
import dev.tomasflopes.musicplayer.core.model.queue.RefillSeed

data class QueueEntry(
    val ref: SongRef,
    val source: PlaySource,
    val manual: Boolean,
    val playlistId: Long? = null,
    val seed: RefillSeed? = null,
) {
    val mixId: Long? get() = (seed as? RefillSeed.Mix)?.id
}

internal fun RefillSeed.keptOnEntry(): RefillSeed? =
    when (this) {
        is RefillSeed.Mix, is RefillSeed.Song, is RefillSeed.Lane, is RefillSeed.ArtistMix -> this
        RefillSeed.Discover, RefillSeed.Shuffle -> null
    }

enum class RepeatMode { OFF, ALL, ONE }

data class QueueSnapshot(
    val entries: List<QueueEntry>,
    val originalOrder: List<SongRef>,
    val index: Int,
    val shuffled: Boolean,
    val repeatMode: RepeatMode,
)
