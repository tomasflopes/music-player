package dev.tomasflopes.musicplayer.ui.library.albums

import dev.tomasflopes.musicplayer.core.model.Album
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.ports.SongReader

data class AlbumListItem(
    val album: Album,
    val cover: Song?,
)

data class MissingAlbum(
    val item: AlbumListItem,
    val missing: Int,
)

internal suspend fun SongReader.withCovers(albums: List<Album>): List<AlbumListItem> {
    val covers = songsByIds(albums.mapNotNull { it.coverSongId }).associateBy { it.id }
    return albums.map { album -> AlbumListItem(album, album.coverSongId?.let(covers::get)) }
}
