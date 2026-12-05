package dev.tomasflopes.musicplayer.core.taste.lists

import dev.tomasflopes.musicplayer.core.model.ArtistId
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.taste.config.ShuffleRefillConfig
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.tanh
import kotlin.random.Random

/**
 * Everything the shuffle refill reads (ADR 0116).
 *
 * @param library every song in the library.
 * @param songScores decayed global score per song; a song with no entry counts as 0.
 * @param artistScores global score per main artist; an artist with no entry counts as 0.
 * @param recentlyPlayed songs played in the last [ShuffleRefillConfig.recentDays] days.
 * @param queued every song already in the queue, played ones included, in queue order.
 * @param precedingArtists main artists of the songs that play right before the batch, oldest first.
 */
class TasteShuffleInput(
    val library: List<Song>,
    val songScores: Map<SongId, Double>,
    val artistScores: Map<ArtistId, Double>,
    val recentlyPlayed: Set<SongId>,
    val queued: List<Song>,
    val precedingArtists: List<ArtistId> = emptyList(),
)

/**
 * The next batch of a shuffled queue (ADR 0116). Pure Kotlin.
 *
 * 1. Candidates are the library songs not queued, counting a copy of a recording as the same song (ADR 0070) and
 *    keeping one copy. Songs played in the last few days are left out while a whole batch can be made without them.
 *    When every song has been queued, the candidates are the songs outside the last [ShuffleRefillConfig.repeatWindow]
 *    queued ones, so the queue never ends.
 * 2. Each candidate gets a weight `exp(a·tanh(artist/scale) + s·tanh(song/scale))`: liked songs and artists come
 *    up more often, skipped ones less, unknown ones at 1. Songs are drawn without replacement in proportion to their
 *    weight (a random key `ln(u) / weight` per song, best first).
 * 3. At most [ShuffleRefillConfig.maxPerArtist] songs per main artist, up to [ShuffleRefillConfig.batchSize], spread
 *    so no main artist repeats within the gap, across the seam with the songs before the batch too.
 */
class TasteShufflePolicy(
    private val config: ShuffleRefillConfig = ShuffleRefillConfig(),
) {
    fun pick(
        input: TasteShuffleInput,
        random: Random,
    ): List<Song> {
        val pool = pool(input)
        val drawn =
            pool
                .map { song -> song to drawKey(weight(song, input), random) }
                .sortedWith(compareByDescending<Pair<Song, Double>> { it.second }.thenBy { it.first.id.value })
                .map { it.first }
        return drawn
            .cappedPerArtist(config.maxPerArtist, config.batchSize)
            .spreadByArtist(config.artistGap, input.precedingArtists)
    }

    private fun pool(input: TasteShuffleInput): List<Song> {
        val unqueued = input.library.outside(input.queued)
        val fresh = unqueued.filter { it.id !in input.recentlyPlayed }
        return when {
            fresh.size >= config.batchSize -> fresh
            unqueued.isNotEmpty() -> unqueued
            else -> input.library.outside(input.queued.takeLast(config.repeatWindow))
        }
    }

    private fun weight(
        song: Song,
        input: TasteShuffleInput,
    ): Double {
        val artist = tanh((input.artistScores[song.artistId] ?: 0.0) / config.tasteScale)
        val own = tanh((input.songScores[song.id] ?: 0.0) / config.tasteScale)
        return exp(config.artistWeight * artist + config.songWeight * own)
    }

    /** Efraimidis-Spirakis: the largest keys are a weighted sample without replacement. */
    private fun drawKey(
        weight: Double,
        random: Random,
    ): Double = ln(1.0 - random.nextDouble()) / weight
}

/** The songs not in [taken] and not a copy of one of them, one copy of each recording, ordered by song id. */
internal fun List<Song>.outside(taken: Collection<Song>): List<Song> {
    val ids = taken.mapTo(HashSet()) { it.id }
    val keys = taken.mapTo(HashSet()) { it.duplicateKey() }
    return filter { it.id !in ids && it.duplicateKey() !in keys }
        .groupBy { it.duplicateKey() }
        .values
        .map { copies -> copies.minBy { it.id.value } }
        .sortedBy { it.id.value }
}
