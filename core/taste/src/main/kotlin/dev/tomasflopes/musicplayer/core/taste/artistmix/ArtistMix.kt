package dev.tomasflopes.musicplayer.core.taste.artistmix

import dev.tomasflopes.musicplayer.core.model.ArtistId
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.mixes.MixSeed
import dev.tomasflopes.musicplayer.core.model.mixes.MixSeedKind
import dev.tomasflopes.musicplayer.core.model.sound.SoundSpace
import dev.tomasflopes.musicplayer.core.taste.config.ArtistMixConfig
import dev.tomasflopes.musicplayer.core.taste.lists.duplicateKey
import dev.tomasflopes.musicplayer.core.taste.lists.interleaveEvenly
import dev.tomasflopes.musicplayer.core.taste.mix.MixEngine
import dev.tomasflopes.musicplayer.core.taste.mix.MixLearning
import kotlin.random.Random

class ArtistMix(
    private val engine: MixEngine,
    private val config: ArtistMixConfig = ArtistMixConfig(),
) {
    @Suppress("LongParameterList") // each input of the pick is its own parameter
    fun batch(
        artistId: ArtistId,
        library: List<Song>,
        space: SoundSpace,
        recentlyPlayed: Set<SongId>,
        random: Random,
        learning: MixLearning,
        exclude: Collection<Song> = emptyList(),
        precedingArtists: List<ArtistId> = emptyList(),
    ): List<Song> {
        val (artistSongs, others) = library.partition { it.artistId == artistId }
        val own = own(artistSongs, space, recentlyPlayed, random, learning, exclude)
        val similar =
            engine.refill(
                seeds = listOf(MixSeed(MixSeedKind.ARTIST, artistId.value)),
                library = others,
                space = space,
                recentlyPlayed = recentlyPlayed,
                random = random,
                exclude = exclude,
                precedingArtists = precedingArtists,
                learning = learning.copy(liked = emptyList()),
                anchorLibrary = artistSongs,
            )
        return spread(own, similar.take(engine.batchSize - own.size))
    }

    private fun spread(
        own: List<Song>,
        similar: List<Song>,
    ): List<Song> =
        if (own.size > similar.size) {
            own.flatMapIndexed { index, song -> listOfNotNull(song, similar.getOrNull(index)) }
        } else {
            interleaveEvenly(similar.asReversed(), own).asReversed()
        }

    @Suppress("LongParameterList") // each input of the pick is its own parameter
    private fun own(
        songs: List<Song>,
        space: SoundSpace,
        recentlyPlayed: Set<SongId>,
        random: Random,
        learning: MixLearning,
        exclude: Collection<Song>,
    ): List<Song> {
        val queued = exclude.mapTo(HashSet()) { it.id }
        val queuedKeys = exclude.mapTo(HashSet()) { it.duplicateKey() }
        return songs
            .filter { space.indexOf(it.id.value) >= 0 && it.id !in learning.banned }
            .filter { it.id !in queued && it.duplicateKey() !in queuedKeys }
            .shuffled(random)
            .sortedWith(compareBy<Song> { it.id in recentlyPlayed }.thenBy { it.id in learning.playedInMix })
            .distinctBy { it.duplicateKey() }
            .take(config.ownSongs)
    }
}
