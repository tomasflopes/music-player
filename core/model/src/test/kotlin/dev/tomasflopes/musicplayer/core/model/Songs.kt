package dev.tomasflopes.musicplayer.core.model

internal fun song(
    fileName: String,
    disc: Int? = null,
    track: Int? = null,
    path: String = "Music/Album/$fileName",
    id: Long = path.hashCode().toLong(),
) = testSong(id, title = fileName).copy(
    albumId = AlbumId(1),
    albumTitle = "Album",
    albumArtist = "Artist",
    trackNumber = track,
    discNumber = disc,
    path = path,
    fileName = fileName,
    folderPath = path.substringBeforeLast('/'),
)
