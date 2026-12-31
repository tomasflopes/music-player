package dev.tomasflopes.musicplayer.playback

import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.SongRef
import dev.tomasflopes.musicplayer.core.model.log.PlaySource
import dev.tomasflopes.musicplayer.core.model.queue.RefillSeed
import dev.tomasflopes.musicplayer.core.model.queue.Steering
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

interface PlaybackController {
    val state: StateFlow<PlaybackState>

    val position: Flow<PlaybackPosition>

    fun play(request: PlayRequest)

    fun queueContent(): QueueContent

    fun playNext(songs: List<SongRef>)

    fun addToQueue(songs: List<SongRef>)

    fun appendBatch(
        songs: List<SongRef>,
        seed: RefillSeed,
        epoch: Int,
        source: PlaySource,
    )

    // Main thread only.
    fun steerSignal(): RefillSignal?

    fun steer(
        songs: List<SongRef>,
        seed: RefillSeed,
        source: PlaySource,
        steering: Steering,
        epoch: Int,
    )

    fun undoSteer()

    fun togglePlayPause()

    fun next()

    fun previous()

    fun seekTo(positionMs: Long)

    fun jumpToUpcoming(index: Int)

    fun jumpToQueueIndex(
        index: Int,
        songId: SongId,
    )

    // Main thread only: it reads the player's position.
    fun removeFromQueue(
        index: Int,
        songId: SongId,
    ): RemovedQueueEntry?

    fun moveInQueue(
        from: Int,
        to: Int,
        songId: SongId,
    )

    fun restoreToQueue(entry: RemovedQueueEntry)

    fun setShuffle(on: Boolean)

    fun cycleRepeatMode()
}
