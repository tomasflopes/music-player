package dev.tomasflopes.musicplayer.core.model

data class Artist(
    val id: ArtistId,
    val name: String,
    val songCount: Int,
    val albumCount: Int,
)
