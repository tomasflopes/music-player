package dev.tomasflopes.musicplayer.ui.stats

import dev.tomasflopes.musicplayer.core.model.AlbumId
import dev.tomasflopes.musicplayer.core.model.ArtistId
import dev.tomasflopes.musicplayer.core.model.ports.AlbumReader
import dev.tomasflopes.musicplayer.core.model.ports.ArtistReader
import dev.tomasflopes.musicplayer.core.model.ports.SongReader
import dev.tomasflopes.musicplayer.core.model.stats.SongPlays
import dev.tomasflopes.musicplayer.core.taste.stats.PeriodStats
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/**
 * Turns the ids of a [PeriodStats] into names and covers. It asks for the few ids a card shows (a handful of songs,
 * artists and albums), never for the library. Something no longer in the library, such as a retired song, is left
 * out and the others keep their order.
 */
class WrappedDataResolver
    @Inject
    constructor(
        private val songs: SongReader,
        private val artists: ArtistReader,
        private val albums: AlbumReader,
    ) {
        suspend fun resolve(stats: PeriodStats): WrappedData {
            val albumsById = albumsOf(stats.topAlbums.map { it.albumId })
            val songIds =
                (
                    stats.topSongs.map { it.songId } + stats.mostSkipped.map { it.songId } +
                        albumsById.values.mapNotNull { it.coverSongId } +
                        stats.topArtistSongs.map { it.songId }
                ).distinct()
            val songsById = songs.songsByIds(songIds).associateBy { it.id }
            val newArtistIds = stats.newDiscoveries.artists.map { it.artistId }
            val artistsById =
                artistsOf(listOfNotNull(stats.comeback?.artistId) + stats.topArtists.map { it.artistId } + newArtistIds)
            return WrappedData(
                stats = stats,
                topSongs =
                    stats.topSongs.mapNotNull { plays ->
                        songsById[plays.songId]?.let { RankedSong(it, plays.plays) }
                    },
                topArtists =
                    stats.topArtists.mapNotNull { plays ->
                        artistsById[plays.artistId]?.let { RankedArtist(plays.artistId, it, plays.plays) }
                    },
                topAlbums =
                    stats.topAlbums.mapNotNull { plays ->
                        albumsById[plays.albumId]?.let {
                            RankedAlbum(
                                it,
                                it.coverSongId?.let(songsById::get),
                                plays.plays,
                            )
                        }
                    },
                mostSkipped =
                    stats.mostSkipped.mapNotNull { skips ->
                        songsById[skips.songId]?.let { RankedSong(it, skips.skips) }
                    },
                newArtists = newArtistIds.mapNotNull(artistsById::get),
                comeback =
                    stats.comeback?.let { comeback ->
                        artistsById[comeback.artistId]?.let {
                            ComebackData(RankedArtist(comeback.artistId, it, comeback.plays), comeback.previousPlays)
                        }
                    },
                artistCover =
                    artistCoverSong(
                        stats.topArtistSongs.mapNotNull { plays ->
                            songsById[plays.songId]?.let { RankedSong(it, plays.plays) }
                        },
                    ),
            )
        }

        /** [plays] as library songs, in their order; a song no longer there is left out. */
        suspend fun rank(plays: List<SongPlays>): List<RankedSong> {
            val byId = songs.songsByIds(plays.map { it.songId }).associateBy { it.id }
            return plays.mapNotNull { play -> byId[play.songId]?.let { RankedSong(it, play.plays) } }
        }

        private suspend fun artistsOf(ids: List<ArtistId>): Map<ArtistId, String> =
            ids.distinct().mapNotNull { id -> artists.observeArtist(id).first()?.let { id to it.name } }.toMap()

        private suspend fun albumsOf(ids: List<AlbumId>) =
            ids.distinct().mapNotNull { id -> albums.observeAlbum(id).first() }.associateBy { it.id }
    }
