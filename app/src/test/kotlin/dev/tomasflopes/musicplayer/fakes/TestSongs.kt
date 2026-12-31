package dev.tomasflopes.musicplayer.fakes

import dev.tomasflopes.musicplayer.core.model.Album
import dev.tomasflopes.musicplayer.core.model.AlbumId
import dev.tomasflopes.musicplayer.core.model.Artist
import dev.tomasflopes.musicplayer.core.model.ArtistId
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.testSong as baseSong

fun testSong(
    id: Long,
    albumId: Long? = 1L,
    hasCover: Boolean = false,
    title: String = "Song $id",
    artistId: Long = 1L,
    artistName: String = "Artist",
    albumTitle: String? = albumId?.let { "Album $it" },
    dateAddedEpochSec: Long = 0,
    trackNumber: Int? = null,
    discNumber: Int? = null,
) = baseSong(id, title, artistId, artistName).copy(
    albumId = albumId?.let(::AlbumId),
    albumTitle = albumTitle,
    albumArtist = "Artist",
    trackNumber = trackNumber,
    discNumber = discNumber,
    path = "Music/Song $id.mp3",
    fileName = "Song $id.mp3",
    dateAddedEpochSec = dateAddedEpochSec,
    hasCover = hasCover,
)

fun testArtist(
    id: Long,
    name: String,
    songCount: Int = 1,
) = Artist(ArtistId(id), name, songCount, albumCount = 1)

fun testAlbum(
    id: Long,
    title: String,
    albumArtist: String,
    coverSongId: Long? = null,
) = Album(AlbumId(id), title, albumArtist, songCount = 1, coverSongId = coverSongId?.let(::SongId))
