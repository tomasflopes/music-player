package dev.tomasflopes.musicplayer.ui.stats

import dev.tomasflopes.musicplayer.core.model.Album
import dev.tomasflopes.musicplayer.core.model.ArtistId
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.taste.stats.PeriodStats

data class RankedSong(
    val song: Song,
    val count: Int,
)

data class RankedArtist(
    val artistId: ArtistId,
    val name: String,
    val count: Int,
)

data class RankedAlbum(
    val album: Album,
    val cover: Song?,
    val count: Int,
)

data class ComebackData(
    val artist: RankedArtist,
    val previousPlays: Int,
)

data class WrappedData(
    val stats: PeriodStats,
    val topSongs: List<RankedSong>,
    val topArtists: List<RankedArtist>,
    val topAlbums: List<RankedAlbum>,
    val mostSkipped: List<RankedSong>,
    val newArtists: List<RankedArtist>,
    val comeback: ComebackData?,
    val artistCover: Song? = null,
    val running: Boolean = false,
    val closed: Boolean = false,
) {
    val isEmpty: Boolean get() = stats.isEmpty
}

sealed interface WrappedState {
    data object Loading : WrappedState

    data class Ready(
        val data: WrappedData,
    ) : WrappedState
}
