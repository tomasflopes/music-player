package dev.tomasflopes.musicplayer.core.model.queue

import dev.tomasflopes.musicplayer.core.model.SongId

data class Steering(
    val level: Double,
    val anchor: SongId? = null,
)
