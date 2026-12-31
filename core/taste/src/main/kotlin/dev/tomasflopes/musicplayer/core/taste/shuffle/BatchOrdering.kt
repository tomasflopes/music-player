package dev.tomasflopes.musicplayer.core.taste.shuffle

import dev.tomasflopes.musicplayer.core.model.ArtistId
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.SongRef
import dev.tomasflopes.musicplayer.core.model.ref
import dev.tomasflopes.musicplayer.core.taste.config.SmartShuffleConfig
import kotlin.random.Random

fun interface BatchOrdering {
    fun order(
        batch: List<Song>,
        preceding: List<ArtistId>,
        random: Random,
    ): List<Song>

    companion object {
        val Identity = BatchOrdering { batch, _, _ -> batch }

        fun smart(config: SmartShuffleConfig = SmartShuffleConfig()): BatchOrdering =
            ShuffledBatchOrdering(SmartShuffle(config))
    }
}

class ShuffledBatchOrdering(
    private val strategy: ShuffleStrategy,
) : BatchOrdering {
    override fun order(
        batch: List<Song>,
        preceding: List<ArtistId>,
        random: Random,
    ): List<Song> {
        val before = preceding.map { SongRef(NO_SONG, it) }
        val byId = batch.associateBy { it.id }
        return strategy.orderAfter(before, batch.map { it.ref }, random).map { byId.getValue(it.songId) }
    }

    private companion object {
        val NO_SONG = SongId(-1)
    }
}
