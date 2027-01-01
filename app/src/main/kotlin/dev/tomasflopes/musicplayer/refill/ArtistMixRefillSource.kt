package dev.tomasflopes.musicplayer.refill

import dev.tomasflopes.musicplayer.core.model.ArtistId
import dev.tomasflopes.musicplayer.core.model.log.PlaySource
import dev.tomasflopes.musicplayer.core.model.mixes.MixSeed
import dev.tomasflopes.musicplayer.core.model.mixes.MixSeedKind
import dev.tomasflopes.musicplayer.core.model.ports.SoundVectorSource
import dev.tomasflopes.musicplayer.core.model.queue.RefillSeed
import dev.tomasflopes.musicplayer.core.taste.artistmix.ArtistMix
import dev.tomasflopes.musicplayer.core.taste.artistmix.ArtistMixScoreBoard
import dev.tomasflopes.musicplayer.core.taste.config.MixConfig
import dev.tomasflopes.musicplayer.core.taste.mix.MixEngine
import dev.tomasflopes.musicplayer.playback.RefillSignal
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Suppress("LongParameterList") // one argument per dependency, wired in a Hilt module
class ArtistMixRefillSource(
    private val vectors: SoundVectorSource,
    private val library: RefillLibrary,
    private val scores: ArtistMixScoreBoard,
    private val mix: ArtistMix,
    private val engine: MixEngine,
    private val config: MixConfig,
) : RefillSource {
    override fun handles(seed: RefillSeed) = seed is RefillSeed.ArtistMix

    override val lowWater: Int get() = config.refillLowWater

    override suspend fun enabled() = true

    override suspend fun batch(signal: RefillSignal): RefillBatch {
        val seed = signal.seed as? RefillSeed.ArtistMix ?: return RefillBatch.NONE
        return withContext(Dispatchers.Default) {
            val songs = library.library()
            if (songs.none { it.artistId.value == seed.artistId }) return@withContext RefillBatch.NONE
            val space = vectors.space()
            val recent = library.recentlyPlayed(config.recentDays)
            val learning = scores.of(library.now())
            val queued = library.queued(signal, songs)
            val random = randomFrom(config.seed)
            val steering = signal.steering
            val batch =
                if (steering == null) {
                    mix.batch(
                        ArtistId(seed.artistId),
                        songs,
                        space,
                        recent,
                        random,
                        learning,
                        exclude = queued,
                        precedingArtists = signal.lastArtists,
                    )
                } else {
                    val anchor = steering.anchor?.takeIf { anchor -> songs.any { it.id == anchor } }
                    engine.refill(
                        seeds =
                            listOf(
                                anchor?.let { MixSeed(MixSeedKind.SONG, it.value) }
                                    ?: MixSeed(MixSeedKind.ARTIST, seed.artistId),
                            ),
                        library = songs,
                        space = space,
                        recentlyPlayed = recent,
                        random = random,
                        exclude = queued,
                        precedingArtists = signal.lastArtists,
                        learning = learning.copy(liked = emptyList()),
                        level = steering.level,
                    )
                }
            RefillBatch(batch, PlaySource.ARTIST_MIX)
        }
    }
}
