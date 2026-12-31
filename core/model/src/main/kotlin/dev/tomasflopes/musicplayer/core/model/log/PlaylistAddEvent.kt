package dev.tomasflopes.musicplayer.core.model.log

import dev.tomasflopes.musicplayer.core.model.SongId

data class PlaylistAddEvent(
    val songId: SongId,
    val playlistId: Long,
    val atEpochMs: Long,
)
