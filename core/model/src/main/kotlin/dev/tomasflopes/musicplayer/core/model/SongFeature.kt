package dev.tomasflopes.musicplayer.core.model

data class SongFeature(
    val songId: SongId,
    val artistId: ArtistId?,
    val rawName: String?,
)
