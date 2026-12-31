package dev.tomasflopes.musicplayer.core.model

data class SongArtists(
    val main: ArtistId,
    val featured: List<ArtistId> = emptyList(),
)
