package dev.tomasflopes.musicplayer.playback

/** Where the current song is and how long it is, in milliseconds. Kept out of [PlaybackState] (ADR 0077). */
data class PlaybackPosition(
    val positionMs: Long = 0,
    val durationMs: Long = 0,
)

/**
 * This reading, or [shown] when it is only a little behind it in a song of the same length: a MediaController
 * estimates the position and each update from the session can pull the estimate back by some milliseconds.
 */
internal fun PlaybackPosition.notBehind(
    shown: PlaybackPosition,
    jitterMs: Long,
): PlaybackPosition =
    if (durationMs == shown.durationMs && shown.positionMs - positionMs in 1..jitterMs) shown else this
