package dev.tomasflopes.musicplayer.playback

import dev.tomasflopes.musicplayer.core.model.AlbumId
import dev.tomasflopes.musicplayer.core.model.testSong

internal fun song(
    id: Long,
    title: String = "Song $id",
    artist: String = "Artist",
    album: String? = "Album",
    hasCover: Boolean = false,
) = testSong(id, title, artistName = artist).copy(
    albumId = album?.let { AlbumId(1) },
    albumTitle = album,
    albumArtist = album?.let { artist },
    durationMs = 180_000,
    contentUri = "content://media/external_primary/audio/media/$id",
    hasCover = hasCover,
)
