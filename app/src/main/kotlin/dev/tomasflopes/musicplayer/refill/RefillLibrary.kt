package dev.tomasflopes.musicplayer.refill

import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.ports.PlayedSinceSource
import dev.tomasflopes.musicplayer.core.model.ports.SongReader
import dev.tomasflopes.musicplayer.core.model.sound.SoundSpace
import dev.tomasflopes.musicplayer.playback.RefillSignal
import kotlinx.coroutines.flow.first
import java.time.Clock

private const val MS_PER_DAY = 86_400_000L

// Call from Dispatchers.Default only.
class RefillLibrary(
    private val songs: SongReader,
    private val played: PlayedSinceSource,
    private val clock: Clock,
) {
    fun now(): Long = clock.millis()

    suspend fun library(): List<Song> = songs.observeSongs().first()

    suspend fun recentlyPlayed(recentDays: Int): Set<SongId> =
        played.observePlayedIdsSince(clock.millis() - recentDays * MS_PER_DAY).first()

    fun queued(
        signal: RefillSignal,
        library: List<Song>,
    ): List<Song> {
        val ids = signal.queued.mapTo(HashSet()) { it.songId }
        return library.filter { it.id in ids }
    }

    fun queuedInOrder(
        signal: RefillSignal,
        library: List<Song>,
    ): List<Song> {
        val byId = library.associateBy { it.id }
        return signal.queued.mapNotNull { byId[it.songId] }
    }
}

internal fun SoundSpace.has(songId: Long): Boolean = indexOf(songId) >= 0
