package dev.tomasflopes.musicplayer.core.model.playlists

import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.SongRef
import kotlinx.coroutines.flow.Flow

interface PlaylistReader {
    fun observePlaylists(): Flow<List<Playlist>>

    fun observePlaylist(id: PlaylistId): Flow<Playlist?>

    fun observeSongs(id: PlaylistId): Flow<List<Song>>

    suspend fun songRefs(id: PlaylistId): List<SongRef>
}

interface PlaylistStore {
    suspend fun create(
        name: String,
        nowEpochMs: Long,
    ): PlaylistId

    suspend fun rename(
        id: PlaylistId,
        name: String,
        nowEpochMs: Long,
    )

    suspend fun delete(id: PlaylistId)

    suspend fun addSongs(
        id: PlaylistId,
        songs: List<SongId>,
        nowEpochMs: Long,
    ): Int

    suspend fun removeSong(
        id: PlaylistId,
        songId: SongId,
    )

    suspend fun reorder(
        id: PlaylistId,
        order: List<SongId>,
    )
}
