package dev.tomasflopes.musicplayer.core.model.queue

import dev.tomasflopes.musicplayer.core.model.SongId

/**
 * Where the owner steered the queue (ADR 0147): the loudness [level] that the next batches aim at, and for "More like
 * this" the song that stands in for a mix's seeds.
 */
data class Steering(
    val level: Double,
    val anchor: SongId? = null,
)
