package dev.tomasflopes.musicplayer.core.model

fun testSong(
    id: Long,
    title: String = "Song $id",
    artistId: Long = 1,
    artistName: String = "Artist",
) = Song(
    id = SongId(id),
    title = title,
    artistId = ArtistId(artistId),
    artistName = artistName,
    albumId = null,
    albumTitle = null,
    albumArtist = null,
    trackNumber = null,
    discNumber = null,
    durationMs = 1_000,
    volumeName = "external_primary",
    path = "Music/$id.mp3",
    fileName = "$id.mp3",
    folderPath = "Music",
    dateAddedEpochSec = 0,
    contentUri = "content://media/external/audio/media/$id",
    hasCover = false,
)
