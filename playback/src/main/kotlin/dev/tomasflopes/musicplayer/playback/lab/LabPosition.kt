package dev.tomasflopes.musicplayer.playback.lab

import androidx.media3.exoplayer.ExoPlayer
import dev.tomasflopes.musicplayer.playback.crossfade.PositionClock

internal class LabPosition(
    private val player: ExoPlayer,
    now: () -> Long,
) {
    private val clock = PositionClock(now)
    private var rawMs: Long? = null

    var estimateMs = 0L
        private set
    var largestStepMs = 0L
        private set

    fun look() {
        val position = player.currentPosition
        val playing = player.isPlaying
        val previous = rawMs
        if (playing && previous != null) largestStepMs = maxOf(largestStepMs, position - previous)
        rawMs = position.takeIf { playing }
        estimateMs = clock.look(position, player.playbackParameters.speed, playing)
    }
}
