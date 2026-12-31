package dev.tomasflopes.musicplayer.radio

import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.ports.PlayedSinceSource
import dev.tomasflopes.musicplayer.core.model.ports.SongReader
import dev.tomasflopes.musicplayer.core.model.ports.SoundVectorSource
import dev.tomasflopes.musicplayer.core.taste.config.RadioConfig
import dev.tomasflopes.musicplayer.core.taste.lists.RadioPolicy
import dev.tomasflopes.musicplayer.playback.PlaybackController
import dev.tomasflopes.musicplayer.refill.playedInLastDays
import dev.tomasflopes.musicplayer.refill.randomFrom
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.time.Clock

class StartRadio(
    private val songs: SongReader,
    private val vectors: SoundVectorSource,
    private val played: PlayedSinceSource,
    private val playback: PlaybackController,
    private val messages: ShortMessages,
    private val policy: RadioPolicy,
    private val config: RadioConfig,
    private val clock: Clock,
) {
    suspend operator fun invoke(seedId: SongId) {
        val seed = songs.songsByIds(listOf(seedId)).firstOrNull() ?: return
        val batch = batchFor(seed)
        if (batch.isEmpty()) messages.show(NO_PROFILE) else playback.play(radioRequest(batch))
    }

    private suspend fun batchFor(seed: Song): List<Song> {
        val space = vectors.space()
        if (space.indexOf(seed.id.value) < 0) return emptyList()
        val library = songs.observeSongs().first()
        val recent = played.playedInLastDays(config.recentDays, clock)
        val random = randomFrom(config.seed)
        return withContext(Dispatchers.Default) { policy.pick(seed, library, space, recent, random) }
    }

    companion object {
        const val NO_PROFILE = "No sound profile for this song yet"
    }
}
