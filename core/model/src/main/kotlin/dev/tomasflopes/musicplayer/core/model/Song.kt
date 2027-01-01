package dev.tomasflopes.musicplayer.core.model

data class Song(
    val id: SongId,
    val title: String,
    val artistId: ArtistId,
    val artistName: String,
    val albumId: AlbumId?,
    val albumTitle: String?,
    val albumArtist: String?,
    val trackNumber: Int?,
    val discNumber: Int?,
    val durationMs: Long,
    val volumeName: String,
    val path: String,
    val fileName: String,
    val folderPath: String,
    val dateAddedEpochSec: Long,
    val contentUri: String,
    val hasCover: Boolean,
    val borrowedCoverUri: String? = null,
    val keptCover: String? = null,
    val tagArtistName: String = artistName,
    val afterNumbered: Boolean = false,
)

data class SongRef(
    val songId: SongId,
    val mainArtistId: ArtistId,
)

val Song.ref: SongRef get() = SongRef(id, artistId)
