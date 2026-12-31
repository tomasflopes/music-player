package dev.tomasflopes.musicplayer.core.model.playlists

import dev.tomasflopes.musicplayer.core.model.SongId
import kotlinx.coroutines.flow.Flow

interface PlaylistDismissals {
    fun observe(id: PlaylistId): Flow<Set<SongId>>

    suspend fun dismiss(
        id: PlaylistId,
        song: SongId,
        nowEpochMs: Long,
    )
}
