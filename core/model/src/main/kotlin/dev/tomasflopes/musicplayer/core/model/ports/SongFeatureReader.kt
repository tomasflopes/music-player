package dev.tomasflopes.musicplayer.core.model.ports

import dev.tomasflopes.musicplayer.core.model.SongId

interface SongFeatureReader {
    suspend fun namesFor(songId: SongId): List<String>

    suspend fun all(): Map<SongId, List<String>>
}
