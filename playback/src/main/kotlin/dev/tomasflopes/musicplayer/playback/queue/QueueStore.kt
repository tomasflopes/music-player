package dev.tomasflopes.musicplayer.playback.queue

interface QueueStore {
    fun load(): SavedQueue?

    fun save(saved: SavedQueue?)
}
