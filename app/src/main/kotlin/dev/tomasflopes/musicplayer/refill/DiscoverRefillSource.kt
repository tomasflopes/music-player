package dev.tomasflopes.musicplayer.refill

import dev.tomasflopes.musicplayer.core.model.log.PlaySource
import dev.tomasflopes.musicplayer.core.model.ports.PlayedSongSource
import dev.tomasflopes.musicplayer.core.model.ports.SettingsRepository
import dev.tomasflopes.musicplayer.core.model.ports.SoundVectorSource
import dev.tomasflopes.musicplayer.core.model.queue.RefillSeed
import dev.tomasflopes.musicplayer.core.taste.config.DiscoverConfig
import dev.tomasflopes.musicplayer.core.taste.lists.DiscoverInput
import dev.tomasflopes.musicplayer.core.taste.lists.DiscoverRefill
import dev.tomasflopes.musicplayer.core.taste.score.ScoreBoard
import dev.tomasflopes.musicplayer.playback.RefillSignal
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlin.random.Random

/**
 * Keeps a Discover queue going (ADR 0116): the next unheard songs the Discover rule ranks best, not already queued,
 * logged as `discover` so the queue stays a Discover one. Off with "Keep playing when the queue ends". When every
 * song has been heard or queued the batch is empty and the queue ends.
 */
class DiscoverRefillSource(
    private val settings: SettingsRepository,
    private val library: RefillLibrary,
    private val played: PlayedSongSource,
    private val board: ScoreBoard,
    private val vectors: SoundVectorSource,
    private val refill: DiscoverRefill,
    private val config: DiscoverConfig,
) : RefillSource {
    override fun handles(seed: RefillSeed) = seed == RefillSeed.Discover

    override val lowWater: Int get() = config.refillLowWater

    override suspend fun enabled(): Boolean = settings.extendSingleSongs.first()

    override suspend fun batch(signal: RefillSignal): RefillBatch =
        withContext(Dispatchers.Default) {
            val songs = library.library()
            val input =
                DiscoverInput(
                    library = songs,
                    played = played.observePlayedIds().first(),
                    artistScores = board.observeArtistRanked().first().associate { it.artistId to it.score },
                    songScores = board.observeRanked().first(),
                    space = vectors.space(),
                )
            val batch = refill.batch(input, library.queued(signal, songs), signal.lastArtists, Random.Default)
            RefillBatch(batch, PlaySource.DISCOVER)
        }
}
