package dev.tomasflopes.musicplayer.core.taste.lists

import dev.tomasflopes.musicplayer.core.model.ArtistId
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.taste.config.DiscoverConfig
import kotlin.math.tanh
import kotlin.random.Random

class DiscoverPolicy(
    private val config: DiscoverConfig = DiscoverConfig(),
) : DiscoverRule {
    override fun pick(
        input: DiscoverInput,
        random: Random,
    ): List<Song> = pick(input.library, input.heard, input.artistScores, random)

    fun pick(
        library: List<Song>,
        heard: Set<SongId>,
        artistScores: Map<ArtistId, Double>,
        random: Random,
    ): List<Song> {
        val salt = random.nextLong()
        val ranked =
            library
                .unheard(heard)
                .map { Ranked(it, rank(it, artistScores, salt)) }
                .sortedWith(compareByDescending<Ranked> { it.rank }.thenBy { it.song.id.value })
        val best = ranked.map { it.song }.cappedPerArtist(config.maxPerArtist, config.size)
        return best.spreadByArtist(config.artistGap)
    }

    private class Ranked(
        val song: Song,
        val rank: Double,
    )

    private fun rank(
        song: Song,
        artistScores: Map<ArtistId, Double>,
        salt: Long,
    ): Double {
        val taste = tanh((artistScores[song.artistId] ?: 0.0) / config.tasteScale)
        return taste + config.randomWeight * seededUnit(salt, song.id.value)
    }
}
