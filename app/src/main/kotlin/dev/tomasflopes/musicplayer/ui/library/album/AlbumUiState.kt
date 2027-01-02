package dev.tomasflopes.musicplayer.ui.library.album

import dev.tomasflopes.musicplayer.core.artistimage.albumtrack.MissingTrack
import dev.tomasflopes.musicplayer.core.model.Album
import dev.tomasflopes.musicplayer.core.model.Song

sealed interface AlbumEntry {
    val key: String

    data class DiscHeader(
        val disc: Int,
    ) : AlbumEntry {
        override val key: String get() = "disc-$disc"
    }

    data class Track(
        val index: Int,
        val song: Song,
    ) : AlbumEntry {
        override val key: String get() = "track-${song.id.value}"
    }
}

sealed interface AlbumUiState {
    data object Loading : AlbumUiState

    data object NotFound : AlbumUiState

    data class Ready(
        val album: Album,
        val cover: Song?,
        val songs: List<Song>,
        val entries: List<AlbumEntry>,
        val order: AlbumOrderNotice?,
        val missing: List<MissingTrack> = emptyList(),
    ) : AlbumUiState {
        val canChangeCover: Boolean get() = songs.isNotEmpty() && songs.none { it.hasCover && it.keptCover == null }
    }
}
