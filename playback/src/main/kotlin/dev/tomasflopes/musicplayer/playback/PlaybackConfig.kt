package dev.tomasflopes.musicplayer.playback

data class PlaybackConfig(
    val windowAhead: Int = 20,
    val windowBehind: Int = 20,
    val pendingCheckpointMs: Long = 10_000,
    val queueSaveDebounceMs: Long = 1_000,
    val positionSaveIntervalMs: Long = 15_000,
    val restartThresholdMs: Long = 3_000,
    val historyShown: Int = 200,
    val positionTickMs: Long = 500,
    val positionJitterMs: Long = 100,
    val notificationCoverPx: Int = 512,
)
