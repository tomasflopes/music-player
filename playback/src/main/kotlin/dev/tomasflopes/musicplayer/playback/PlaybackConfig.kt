package dev.tomasflopes.musicplayer.playback

/** Every tunable number about playback, in one place. */
data class PlaybackConfig(
    /** How many queue entries each side of the current song the player holds (plan C3). */
    val windowAhead: Int = 20,
    val windowBehind: Int = 20,
    /** How often the "pending play" checkpoint is written while a song plays (plan D6). */
    val pendingCheckpointMs: Long = 10_000,
    val queueSaveDebounceMs: Long = 1_000,
    /** How often the position of the playing song is saved to the queue file, while it plays (ADR 0036). */
    val positionSaveIntervalMs: Long = 15_000,
    /** Previous restarts the song when it has played longer than this, and goes back only before it. */
    val restartThresholdMs: Long = 3_000,
    /** How many played songs the queue screen shows above the current one; older ones are still in the queue. */
    val historyShown: Int = 200,
    /** How often the position shown on screen refreshes while playing. */
    val positionTickMs: Long = 500,
    /** A step back up to this long is the controller correcting its estimate, not a seek: it is not shown. */
    val positionJitterMs: Long = 100,
    /** The side of the cover the media session asks for: big enough for the lock screen and a car's display. */
    val notificationCoverPx: Int = 512,
)
