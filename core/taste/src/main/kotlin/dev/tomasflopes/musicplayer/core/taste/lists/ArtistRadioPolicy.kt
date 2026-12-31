package dev.tomasflopes.musicplayer.core.taste.lists

import dev.tomasflopes.musicplayer.core.model.ArtistId
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.sound.SoundSpace
import dev.tomasflopes.musicplayer.core.taste.LoudnessBand
import dev.tomasflopes.musicplayer.core.taste.config.RadioConfig
import dev.tomasflopes.musicplayer.core.taste.config.SmartShuffleConfig
import dev.tomasflopes.musicplayer.core.taste.meanLevel
import dev.tomasflopes.musicplayer.core.taste.shuffle.BatchOrdering
import kotlin.random.Random

class ArtistRadioPolicy(
    private val config: RadioConfig = RadioConfig(),
    private val ordering: BatchOrdering = BatchOrdering.smart(SmartShuffleConfig(config.artistGap)),
) {
    private val builder = RadioBatchBuilder(config)

    fun pick(
        artistId: ArtistId,
        library: List<Song>,
        space: SoundSpace,
        recentlyPlayed: Set<SongId>,
        random: Random,
    ): List<Song> {
        val candidates =
            library.mapNotNull { song ->
                val row = space.indexOf(song.id.value)
                if (row < 0) null else Candidate(song, row)
            }
        val own = candidates.filter { it.song.artistId == artistId }
        if (own.isEmpty()) return emptyList()
        val centre = space.centroid(own.map { it.row })
        val distanceOf = { candidate: Candidate -> space.distanceTo(candidate.row, centre) }
        val opening = own.openingSongs(distanceOf)
        val target = space.meanLevel(own.map { it.row })
        val band = LoudnessBand(space, listOfNotNull(target), config.loudnessTolerance)
        val outside = { candidate: Candidate -> !band.contains(candidate.row) }
        val batch = builder.build(opening, candidates, distanceOf, recentlyPlayed, random, isOutside = outside)
        return if (config.shuffleBatch) ordering.order(batch, emptyList(), random) else batch
    }

    private fun List<Candidate>.openingSongs(distanceOf: (Candidate) -> Double): List<Song> =
        sortedWith(compareBy<Candidate> { distanceOf(it) }.thenBy { it.song.id.value })
            .distinctBy { it.song.duplicateKey() }
            .take(config.maxPerArtist)
            .map { it.song }
}
