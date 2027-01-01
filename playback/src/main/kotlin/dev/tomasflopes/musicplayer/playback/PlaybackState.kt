package dev.tomasflopes.musicplayer.playback

import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.log.PlaySource
import dev.tomasflopes.musicplayer.core.model.queue.Steering
import dev.tomasflopes.musicplayer.playback.queue.RepeatMode

data class PlaybackState(
    val current: Song? = null,
    val isPlaying: Boolean = false,
    val upcoming: List<Song> = emptyList(),
    val manualUpcoming: Int = 0,
    val played: List<Song> = emptyList(),
    val playedIndices: List<Int> = emptyList(),
    val currentIndex: Int = -1,
    val upcomingIndices: List<Int> = emptyList(),
    val hasPrevious: Boolean = false,
    val hasNext: Boolean = false,
    val shuffle: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val refill: RefillSignal? = null,
    val steering: Steering? = null,
    val epoch: Int = 0,
    val source: PlaySource? = null,
    val mixId: Long? = null,
    val playlistId: Long? = null,
    val laneId: Int? = null,
    val artistMixId: Long? = null,
) {
    fun isManualUpcoming(index: Int): Boolean = index in 0 until manualUpcoming
}
