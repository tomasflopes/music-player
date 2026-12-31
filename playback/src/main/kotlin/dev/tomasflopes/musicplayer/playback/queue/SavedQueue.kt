package dev.tomasflopes.musicplayer.playback.queue

data class SavedQueue(
    val snapshot: QueueSnapshot,
    val positionMs: Long,
)
