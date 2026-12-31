package dev.tomasflopes.musicplayer.mix

import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.log.PlaySource
import dev.tomasflopes.musicplayer.core.model.mixes.MixId
import dev.tomasflopes.musicplayer.core.model.mixes.MixReader
import dev.tomasflopes.musicplayer.core.model.ports.PlayedSinceSource
import dev.tomasflopes.musicplayer.core.model.ports.SongReader
import dev.tomasflopes.musicplayer.core.model.ports.SoundVectorSource
import dev.tomasflopes.musicplayer.core.model.queue.RefillSeed
import dev.tomasflopes.musicplayer.core.model.ref
import dev.tomasflopes.musicplayer.core.taste.config.MixConfig
import dev.tomasflopes.musicplayer.core.taste.mix.MixEngine
import dev.tomasflopes.musicplayer.core.taste.mix.MixScoreBoard
import dev.tomasflopes.musicplayer.playback.PlayRequest
import dev.tomasflopes.musicplayer.playback.PlaybackController
import dev.tomasflopes.musicplayer.radio.ShortMessages
import dev.tomasflopes.musicplayer.refill.playedInLastDays
import dev.tomasflopes.musicplayer.refill.randomFrom
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.time.Clock

class StartMix(
    private val mixes: MixReader,
    private val songs: SongReader,
    private val vectors: SoundVectorSource,
    private val played: PlayedSinceSource,
    private val scores: MixScoreBoard,
    private val playback: PlaybackController,
    private val messages: ShortMessages,
    private val engine: MixEngine,
    private val config: MixConfig,
    private val clock: Clock,
) {
    suspend operator fun invoke(id: MixId) {
        val mix = mixes.mix(id) ?: return
        val space = vectors.space()
        val library = songs.observeSongs().first()
        val recent = played.playedInLastDays(config.recentDays, clock)
        val random = randomFrom(config.seed)
        val batch =
            withContext(Dispatchers.Default) {
                val learning = scores.of(id, clock.millis())
                engine.pick(mix.seeds, library, space, recent, random, learning)
            }
        if (batch.isEmpty()) messages.show(NO_PROFILE) else playback.play(mixRequest(batch, id))
    }

    companion object {
        const val NO_PROFILE = "No sound profile for this mix yet"
    }
}

internal fun mixRequest(
    batch: List<Song>,
    id: MixId,
) = PlayRequest(
    songs = batch.map { it.ref },
    startIndex = 0,
    shuffle = false,
    source = PlaySource.MIX,
    picked = true,
    seed = RefillSeed.Mix(id.value),
)
