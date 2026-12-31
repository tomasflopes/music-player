package dev.tomasflopes.musicplayer.core.taste.lists

import dev.tomasflopes.musicplayer.core.model.ArtistId
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.sound.IsolationGuard
import dev.tomasflopes.musicplayer.core.model.sound.SoundNeighbours
import dev.tomasflopes.musicplayer.core.model.sound.SoundSpace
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
    ): List<Song> = build(seed, library, space, recentlyPlayed, random, initial = listOf(seed))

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
    ): List<Song> = build(seed, library, space, recentlyPlayed, random, emptyList(), exclude, precedingArtists, level)

    @Suppress("LongParameterList") // each input of the pick is its own parameter
    private fun build(
        seed: Song,
        library: List<Song>,
        space: SoundSpace,
        recentlyPlayed: Set<SongId>,
        random: Random,
        initial: List<Song>,
        exclude: Collection<Song> = emptyList(),
        precedingArtists: List<ArtistId> = emptyList(),
        level: Double? = null,
    ): List<Song> {
        val seedRow = space.indexOf(seed.id.value)
        if (seedRow < 0) return emptyList()
        val candidates = candidates(seed, library, space)
        val distanceOf = { candidate: Candidate -> space.distance(seedRow, candidate.row) }
        val ownArtist = ownArtist(seed, space, seedRow)
        val seedLevel = space.levels?.let { it[seedRow].toDouble() }
        return builder.build(
            initial,
            candidates,
            distanceOf,
            recentlyPlayed,
            random,
            exclude,
            precedingArtists,
            ownArtist,
            outsideBand(space, level, listOfNotNull(seedLevel), config.loudnessTolerance),
        )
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
        return candidatesOf(library, space) { song ->
            song.id != seed.id &&
                SoundNeighbours.fileKey(song.fileName) != seedFile &&
                song.duplicateKey() != seedKey
        }
    }
}
