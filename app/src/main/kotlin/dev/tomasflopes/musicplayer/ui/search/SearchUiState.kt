package dev.tomasflopes.musicplayer.ui.search

import dev.tomasflopes.musicplayer.core.model.Album
import dev.tomasflopes.musicplayer.core.model.Artist
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.log.SearchItemType

sealed interface SearchItem {
    val type: SearchItemType
    val id: Long

    val key: String get() = "${type.name}-$id"
}

data class ArtistItem(
    val artist: Artist,
) : SearchItem {
    override val type: SearchItemType get() = SearchItemType.ARTIST
    override val id: Long get() = artist.id.value
}

data class AlbumItem(
    val album: Album,
    val cover: Song?,
) : SearchItem {
    override val type: SearchItemType get() = SearchItemType.ALBUM
    override val id: Long get() = album.id.value
}

data class SongItem(
    val song: Song,
) : SearchItem {
    override val type: SearchItemType get() = SearchItemType.SONG
    override val id: Long get() = song.id.value
}

data class SearchSections(
    val top: SearchItem,
    val artists: List<ArtistItem>,
    val albums: List<AlbumItem>,
    val songs: List<SongItem>,
    val moreArtists: Boolean,
    val moreAlbums: Boolean,
    val moreSongs: Boolean,
)

sealed interface SearchUiState {
    data object Idle : SearchUiState

    data object Indexing : SearchUiState

    data class NoResults(
        val query: String,
    ) : SearchUiState

    data class Results(
        val sections: SearchSections,
    ) : SearchUiState

    data class SeeAll(
        val type: SearchItemType,
        val items: List<SearchItem>,
    ) : SearchUiState
}

internal fun SearchUiState.shownSongs(): List<Song> =
    when (this) {
        is SearchUiState.Results -> sections.songs.map { it.song }
        is SearchUiState.SeeAll -> items.filterIsInstance<SongItem>().map { it.song }
        else -> emptyList()
    }
