package dev.tomasflopes.musicplayer.core.taste.lists

import dev.tomasflopes.musicplayer.core.model.ArtistId
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.sound.IsolationGuard
import dev.tomasflopes.musicplayer.core.model.sound.SoundNeighbours
import dev.tomasflopes.musicplayer.core.model.sound.SoundSpace
import dev.tomasflopes.musicplayer.core.taste.LoudnessBand
import dev.tomasflopes.musicplayer.core.taste.config.RadioConfig
import kotlin.random.Random

class RadioPolicy(
    private val config: RadioConfig = RadioConfig(),
    private val guard: IsolationGuard = IsolationGuard(),
) {
    private val builder = RadioBatchBuilder(config)

    fun pick(
        seed: Song,
        library: List<Song>,
        space: SoundSpace,
        recentlyPlayed: Set<SongId>,
        random: Random,
    ): List<Song> {
        val seedRow = space.indexOf(seed.id.value)
        if (seedRow < 0) return emptyList()
        val candidates = candidates(seed, library, space)
        val distanceOf = { candidate: Candidate -> space.distance(seedRow, candidate.row) }
        val ownArtist = ownArtist(seed, space, seedRow)
        return builder.build(
            listOf(seed),
            candidates,
            distanceOf,
            recentlyPlayed,
            random,
            ownArtist = ownArtist,
            isOutside = outsideBand(space, seedRow),
        )
    }

    @Suppress("LongParameterList") // each input of the pick is its own parameter
    fun refill(
        seed: Song,
        library: List<Song>,
        space: SoundSpace,
        recentlyPlayed: Set<SongId>,
        random: Random,
        exclude: Collection<Song>,
        precedingArtists: List<ArtistId>,
        level: Double? = null,
    ): List<Song> {
        val seedRow = space.indexOf(seed.id.value)
        if (seedRow < 0) return emptyList()
        val candidates = candidates(seed, library, space)
        val distanceOf = { candidate: Candidate -> space.distance(seedRow, candidate.row) }
        val ownArtist = ownArtist(seed, space, seedRow)
        return builder.build(
            emptyList(),
            candidates,
            distanceOf,
            recentlyPlayed,
            random,
            exclude,
            precedingArtists,
            ownArtist,
            outsideBand(space, seedRow, level),
        )
    }

    private fun outsideBand(
        space: SoundSpace,
        seedRow: Int,
        level: Double? = null,
    ): (Candidate) -> Boolean {
        val target = level ?: space.levels?.let { it[seedRow].toDouble() }
        val band = LoudnessBand(space, listOfNotNull(target), config.loudnessTolerance)
        return { !band.contains(it.row) }
    }

    private fun ownArtist(
        seed: Song,
        space: SoundSpace,
        seedRow: Int,
    ): OwnArtistPart? =
        if (guard.isIsolated(space, seedRow)) {
            OwnArtistPart(guard::artistSlots) { it.song.artistId == seed.artistId }
        } else {
            null
        }

    private fun candidates(
        seed: Song,
        library: List<Song>,
        space: SoundSpace,
    ): List<Candidate> {
        val seedFile = SoundNeighbours.fileKey(seed.fileName)
        val seedKey = seed.duplicateKey()
        return library.mapNotNull { song ->
            val row = space.indexOf(song.id.value)
            val copy =
                song.id == seed.id ||
                    SoundNeighbours.fileKey(song.fileName) == seedFile ||
                    song.duplicateKey() == seedKey
            if (row < 0 || copy) null else Candidate(song, row)
        }
    }
}
