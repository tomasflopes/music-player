package dev.tomasflopes.musicplayer.data.albumcover

import dev.tomasflopes.musicplayer.core.artistimage.albumtrack.AlbumSong
import dev.tomasflopes.musicplayer.core.artistimage.albumtrack.KnownAlbum
import dev.tomasflopes.musicplayer.core.artistimage.albumtrack.LibrarySong
import dev.tomasflopes.musicplayer.core.artistimage.albumtrack.MissingSongStore
import dev.tomasflopes.musicplayer.core.artistimage.albumtrack.MissingTrack
import dev.tomasflopes.musicplayer.core.model.AlbumId
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.data.db.dao.AlbumTrackDao
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomMissingSongStore(
    private val dao: AlbumTrackDao,
    private val keysOf: (String) -> Set<String>,
) : MissingSongStore {
    override fun observeKnown(album: AlbumId?): Flow<List<KnownAlbum>> =
        dao.observeMissing(album?.value).map { rows ->
            val songs = dao.songsOfKnown(album?.value).groupBy { it.albumId }
            rows.groupBy { it.track.albumId }.map { (id, tracks) ->
                KnownAlbum(
                    AlbumId(id),
                    songs[id].orEmpty().map { AlbumSong(SongId(it.id), it.title, it.durationMs) },
                    tracks.first().signature,
                    tracks.first().matched,
                    tracks.map { (track) ->
                        MissingTrack(
                            track.trackId,
                            track.title,
                            track.artist,
                            track.trackNumber,
                            track.discNumber,
                            track.durationSec,
                            track.hidden,
                        )
                    },
                )
            }
        }

    override suspend fun songsBy(artistKeys: Set<String>): List<LibrarySong> {
        val wanted = dao.artistNames().filter { artist -> keysOf(artist.name).any { it in artistKeys } }
        val rows = dao.songsBy(wanted.mapNotNull { it.id }, wanted.filter { it.id == null }.map { it.name })
        return rows.groupBy { it.id }.values.map { song ->
            LibrarySong(song.first().albumId?.let(::AlbumId), song.first().title, song.map { it.artist })
        }
    }

    override suspend fun setHidden(
        album: AlbumId,
        trackId: Long,
        hidden: Boolean,
    ) = dao.setHidden(album.value, trackId, hidden)
}
