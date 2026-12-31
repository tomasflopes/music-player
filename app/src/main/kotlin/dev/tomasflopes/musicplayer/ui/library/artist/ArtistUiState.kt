package dev.tomasflopes.musicplayer.ui.library.artist

import dev.tomasflopes.musicplayer.core.model.Artist
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.ui.library.albums.AlbumListItem

enum class ArtistSection(
    val title: String,
) {
    ALBUMS("Albums"),
    SONGS("Songs"),
    FEATURED_ON("Featured on"),
}

sealed interface ArtistEntry {
    val key: String

    data class Header(
        val section: ArtistSection,
    ) : ArtistEntry {
        override val key: String get() = "header-${section.name}"
    }

    data class Albums(
        val items: List<AlbumListItem>,
    ) : ArtistEntry {
        override val key: String get() = "albums"
    }

    data class Track(
        val index: Int,
        val song: Song,
    ) : ArtistEntry {
        override val key: String get() = "track-${song.id.value}"
    }

    data class Featured(
        val index: Int,
        val song: Song,
    ) : ArtistEntry {
        override val key: String get() = "featured-${song.id.value}"
    }
}

sealed interface ArtistUiState {
    data object Loading : ArtistUiState

    data object NotFound : ArtistUiState

    data class Ready(
        val artist: Artist,
        val songs: List<Song>,
        val featuredOn: List<Song>,
        val entries: List<ArtistEntry>,
    ) : ArtistUiState
}
