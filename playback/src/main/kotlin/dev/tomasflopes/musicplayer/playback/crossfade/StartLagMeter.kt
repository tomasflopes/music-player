package dev.tomasflopes.musicplayer.playback.crossfade

import androidx.media3.exoplayer.ExoPlayer
import dev.tomasflopes.musicplayer.core.model.transition.TransitionConfig
import kotlin.math.abs
import kotlin.math.roundToLong

internal class StartLagMeter(
    private val now: () -> Long,
    private val config: TransitionConfig,
    private val startMs: Long,
    private val speed: Float,
) {
    private val askedAt = now()
    private val clock = PositionClock(now)
    private var over = false

    fun look(player: ExoPlayer): Long? {
        val elapsed = now() - askedAt
        val settled = elapsed >= config.startLagSettleMs
        val stalled = !player.playWhenReady || (settled && !player.isPlaying)
        over = over || stalled || player.playbackParameters.speed != speed
        return if (over || !settled) null else measure(player, elapsed)
    }

    private fun measure(
        player: ExoPlayer,
        elapsed: Long,
    ): Long? {
        val before = clock.offsetMs
        clock.look(player.currentPosition, speed, true)
        val offset = checkNotNull(clock.offsetMs)
        val jumped = before != null && abs(offset - before) > JUMP_MS
        val done = !jumped && elapsed >= config.startLagLearnMs
        over = jumped || done
        val lag = (offset + startMs / speed.toDouble() - askedAt).roundToLong()
        return if (done) lag.coerceIn(0, config.maxStartLagMs) else null
    }

    private companion object {
        const val JUMP_MS = 600.0
    }
}
