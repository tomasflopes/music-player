package dev.tomasflopes.musicplayer.core.model

data class Album(
    val id: AlbumId,
    val title: String,
    val albumArtist: String,
    val songCount: Int,
    val coverSongId: SongId?,
)
