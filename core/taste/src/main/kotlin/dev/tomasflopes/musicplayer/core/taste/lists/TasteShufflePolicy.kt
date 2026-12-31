package dev.tomasflopes.musicplayer.core.taste.lists

import dev.tomasflopes.musicplayer.core.model.ArtistId
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.taste.config.ShuffleRefillConfig
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.tanh
import kotlin.random.Random

class TasteShuffleInput(
    val library: List<Song>,
    val songScores: Map<SongId, Double>,
    val artistScores: Map<ArtistId, Double>,
    val recentlyPlayed: Set<SongId>,
    val queued: List<Song>,
    val precedingArtists: List<ArtistId> = emptyList(),
)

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

    private fun drawKey(
        weight: Double,
        random: Random,
    ): Double = ln(1.0 - random.nextDouble()) / weight
}

internal fun List<Song>.outside(taken: Collection<Song>): List<Song> {
    val ids = taken.mapTo(HashSet()) { it.id }
    val keys = taken.mapTo(HashSet()) { it.duplicateKey() }
    return filter { it.id !in ids && it.duplicateKey() !in keys }
        .groupBy { it.duplicateKey() }
        .values
        .map { copies -> copies.minBy { it.id.value } }
        .sortedBy { it.id.value }
}
