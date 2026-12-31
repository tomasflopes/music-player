package dev.tomasflopes.musicplayer.core.taste.score

import dev.tomasflopes.musicplayer.core.model.SongId

data class SongScore(
    val songId: SongId,
    val score: Double,
    val lastPlayedAtEpochMs: Long,
)
