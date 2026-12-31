package dev.tomasflopes.musicplayer.mix

import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.log.PlaySource
import dev.tomasflopes.musicplayer.core.model.mixes.MixId
import dev.tomasflopes.musicplayer.core.model.mixes.MixReader
import dev.tomasflopes.musicplayer.core.model.ports.PlayedSinceSource
import dev.tomasflopes.musicplayer.core.model.ports.SongReader
import dev.tomasflopes.musicplayer.core.model.ports.SoundVectorSource
import dev.tomasflopes.musicplayer.core.model.ref
import dev.tomasflopes.musicplayer.core.taste.config.MixConfig
import dev.tomasflopes.musicplayer.core.taste.mix.MixEngine
import dev.tomasflopes.musicplayer.core.taste.mix.MixScoreBoard
import dev.tomasflopes.musicplayer.playback.PlayRequest
import dev.tomasflopes.musicplayer.playback.PlaybackController
import dev.tomasflopes.musicplayer.radio.ShortMessages
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.time.Clock
import kotlin.random.Random

private const val MS_PER_DAY = 86_400_000L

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
        val recent = recentlyPlayed()
        val random = config.seed?.let { Random(it) } ?: Random.Default
        val batch =
            withContext(Dispatchers.Default) {
                val learning = scores.of(id, clock.millis())
                engine.pick(mix.seeds, library, space, recent, random, learning)
            }
        if (batch.isEmpty()) messages.show(NO_PROFILE) else playback.play(mixRequest(batch, id))
    }

    private suspend fun recentlyPlayed(): Set<SongId> =
        played.observePlayedIdsSince(clock.millis() - config.recentDays * MS_PER_DAY).first()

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
    mixId = id.value,
)
