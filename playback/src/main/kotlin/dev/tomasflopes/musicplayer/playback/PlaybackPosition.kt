package dev.tomasflopes.musicplayer.playback

data class PlaybackPosition(
    val positionMs: Long = 0,
    val durationMs: Long = 0,
)

internal fun PlaybackPosition.notBehind(
    shown: PlaybackPosition,
    jitterMs: Long,
): PlaybackPosition =
    if (durationMs == shown.durationMs && shown.positionMs - positionMs in 1..jitterMs) shown else this
