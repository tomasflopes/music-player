package dev.tomasflopes.musicplayer.playback

import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.log.PlaySource
import dev.tomasflopes.musicplayer.core.model.queue.Steering
import dev.tomasflopes.musicplayer.playback.queue.RepeatMode

data class PlaybackState(
    val current: Song? = null,
    val isPlaying: Boolean = false,
    val upcoming: List<Song> = emptyList(),
    /** How many of the first [upcoming] songs came from Play next / Add to queue (ADR 0010: they come first). */
    val manualUpcoming: Int = 0,
    /** The songs already played in this queue, oldest first, and each one's place in the whole queue. */
    val played: List<Song> = emptyList(),
    val playedIndices: List<Int> = emptyList(),
    /** The current song's place in the whole queue (-1 when nothing is queued), and that of each of [upcoming]. */
    val currentIndex: Int = -1,
    val upcomingIndices: List<Int> = emptyList(),
    val hasPrevious: Boolean = false,
    val hasNext: Boolean = false,
    val shuffle: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    /** What the refiller needs; null unless the queue is seeded and repeat is OFF (ADR 0078). */
    val refill: RefillSignal? = null,
    /** The level the queue was steered to, or null (ADR 0147). */
    val steering: Steering? = null,
    /** Moves when the queue is replaced, restored or steered (ADR 0147). */
    val epoch: Int = 0,
    /** Where the current song's queue entry came from, and its mix, if it is in one. */
    val source: PlaySource? = null,
    val mixId: Long? = null,
    /** Its playlist and its sound lane, if it came from one. */
    val playlistId: Long? = null,
    val laneId: Int? = null,
) {
    /** Whether the song at [index] of [upcoming] was queued by hand. */
    fun isManualUpcoming(index: Int): Boolean = index in 0 until manualUpcoming
}
