package dev.tomasflopes.musicplayer.playback.queue

import dev.tomasflopes.musicplayer.core.model.SongRef
import dev.tomasflopes.musicplayer.core.model.log.PlaySource
import dev.tomasflopes.musicplayer.core.taste.shuffle.ShuffleStrategy
import kotlin.random.Random

internal class QueueOrdering(
    private val strategy: ShuffleStrategy,
    private val random: Random,
    private val artistShuffle: ShuffleStrategy = strategy,
    private val recentlyAdded: ShuffleStrategy = strategy,
) {
    private fun strategyFor(source: PlaySource?): ShuffleStrategy =
        when (source) {
            PlaySource.ARTIST,
            PlaySource.ARTIST_SHUFFLE,
            -> artistShuffle
            PlaySource.RECENTLY_ADDED -> recentlyAdded
            null,
            PlaySource.SHUFFLE_ALL,
            PlaySource.SEARCH,
            PlaySource.ALBUM,
            PlaySource.FOLDER,
            PlaySource.MIX,
            PlaySource.RADIO,
            PlaySource.DISCOVER,
            PlaySource.REWIND,
            PlaySource.TOP100,
            PlaySource.PLAYLIST,
            PlaySource.QUEUE,
            PlaySource.SONGS,
            PlaySource.LANE,
            PlaySource.ARTIST_MIX,
            PlaySource.STATS,
            PlaySource.STYLE_MIX,
            -> strategy
        }

    fun reorder(
        automatic: List<QueueEntry>,
        preceding: List<SongRef> = emptyList(),
    ): List<QueueEntry> {
        val byRef = automatic.associateBy { it.ref }
        val strategy = strategyFor(automatic.firstOrNull()?.source)
        return strategy.orderAfter(preceding, automatic.map { it.ref }, random).mapNotNull { byRef[it] }
    }

    fun initial(
        songs: List<SongRef>,
        startIndex: Int,
        source: PlaySource,
        shuffled: Boolean,
        randomStart: Boolean,
        manualAhead: List<SongRef> = emptyList(),
    ): List<SongRef> {
        val strategy = strategyFor(source)
        return when {
            !shuffled -> songs
            randomStart -> strategy.order(songs, random)
            else -> {
                val first = listOfNotNull(songs.getOrNull(startIndex))
                val rest = songs.filterIndexed { i, _ -> i != startIndex }
                first + strategy.orderAfter(first + manualAhead, rest, random)
            }
        }
    }

    fun restoreOriginal(
        all: List<QueueEntry>,
        originalOrder: List<SongRef>,
    ): List<QueueEntry> {
        val byRef = all.filter { !it.manual }.associateBy { it.ref }
        return originalOrder.mapNotNull { byRef[it] }
    }

    fun relabel(
        entries: List<QueueEntry>,
        shuffled: Boolean,
    ): List<QueueEntry> = entries.map { if (it.manual) it else it.copy(source = it.source.withShuffle(shuffled)) }
}
