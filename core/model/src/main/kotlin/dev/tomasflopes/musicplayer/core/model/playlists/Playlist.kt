package dev.tomasflopes.musicplayer.core.model.playlists

import dev.tomasflopes.musicplayer.core.model.SongId

@JvmInline
value class PlaylistId(
    val value: Long,
)

data class Playlist(
    val id: PlaylistId,
    val name: String,
    val songCount: Int,
    val coverSongId: SongId?,
    val lastUsedAtEpochMs: Long,
)
