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

/** What a refill reads, shared by the sources: every call must be made from `Dispatchers.Default` (finding D3). */
class RefillLibrary(
    private val songs: SongReader,
    private val played: PlayedSinceSource,
    private val clock: Clock,
) {
    /** The clock the refill sources use, so what a mix learned is read as of the same moment. */
    fun now(): Long = clock.millis()

    suspend fun library(): List<Song> = songs.observeSongs().first()

    suspend fun recentlyPlayed(recentDays: Int): Set<SongId> =
        played.observePlayedIdsSince(clock.millis() - recentDays * MS_PER_DAY).first()

    /** The songs already queued, as library songs, so copies of them are recognised by their duplicate key too. */
    fun queued(
        signal: RefillSignal,
        library: List<Song>,
    ): List<Song> {
        val ids = signal.queued.mapTo(HashSet()) { it.songId }
        return library.filter { it.id in ids }
    }

    /** The queued songs as library songs, in queue order (a song queued twice appears twice). */
    fun queuedInOrder(
        signal: RefillSignal,
        library: List<Song>,
    ): List<Song> {
        val byId = library.associateBy { it.id }
        return signal.queued.mapNotNull { byId[it.songId] }
    }
}

/** True when the sound space has a point for [songId]. */
internal fun SoundSpace.has(songId: Long): Boolean = indexOf(songId) >= 0
