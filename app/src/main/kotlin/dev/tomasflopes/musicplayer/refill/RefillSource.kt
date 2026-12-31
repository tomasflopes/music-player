package dev.tomasflopes.musicplayer.refill

import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.log.PlaySource
import dev.tomasflopes.musicplayer.core.model.queue.RefillSeed
import dev.tomasflopes.musicplayer.playback.RefillSignal

data class RefillBatch(
    val songs: List<Song>,
    val source: PlaySource,
) {
    companion object {
        val NONE = RefillBatch(emptyList(), PlaySource.RADIO)
    }
}

interface RefillSource {
    fun handles(seed: RefillSeed): Boolean

    val lowWater: Int

    suspend fun enabled(): Boolean

    suspend fun batch(signal: RefillSignal): RefillBatch
}
