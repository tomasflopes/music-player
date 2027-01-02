package dev.tomasflopes.musicplayer.data.albumcover

import dev.tomasflopes.musicplayer.core.artistimage.albumtrack.AlbumSong
import dev.tomasflopes.musicplayer.core.artistimage.albumtrack.AlbumTrackProgress
import dev.tomasflopes.musicplayer.core.artistimage.albumtrack.AlbumTrackStore
import dev.tomasflopes.musicplayer.core.artistimage.albumtrack.AlbumTracks
import dev.tomasflopes.musicplayer.core.artistimage.albumtrack.TrackLookup
import dev.tomasflopes.musicplayer.core.artistimage.albumtrack.UnnumberedAlbum
import dev.tomasflopes.musicplayer.core.model.AlbumId
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.data.db.dao.AlbumCoverDao
import dev.tomasflopes.musicplayer.data.db.dao.AlbumTrackDao
import dev.tomasflopes.musicplayer.data.db.dao.KeptAlbum
import dev.tomasflopes.musicplayer.data.db.entity.AlbumMissingTrackEntity
import dev.tomasflopes.musicplayer.data.db.entity.AlbumTrackEntity
import dev.tomasflopes.musicplayer.data.db.entity.AlbumTrackLookupEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

class RoomAlbumTrackStore(
    private val dao: AlbumTrackDao,
    private val covers: AlbumCoverDao,
) : AlbumTrackStore {
    override suspend fun unnumberedAlbums(): List<UnnumberedAlbum> {
        val plays = covers.plays().associate { it.albumId to it.plays }
        return dao
            .unnumbered()
            .groupBy { it.id }
            .values
            .map { rows ->
                val first = rows.first()
                UnnumberedAlbum(
                    AlbumId(first.id),
                    first.title,
                    first.albumArtist,
                    rows.map { it.songArtist }.distinct(),
                    rows.map { AlbumSong(SongId(it.songId), it.songTitle, it.durationMs) },
                    first.signature?.let {
                        TrackLookup(first.found == true, first.checkedAt ?: 0, it, first.tracksKnown == true)
                    },
                )
            }.sortedByDescending { plays[it.id.value] ?: 0 }
    }

    override suspend fun keep(albums: List<AlbumTracks>) =
        dao.keep(
            albums.map { album ->
                val id = album.album.value
                val lookup = album.lookup
                KeptAlbum(
                    AlbumTrackLookupEntity(
                        id,
                        lookup.found,
                        lookup.checkedAtMs,
                        lookup.signature,
                        lookup.tracksKnown,
                    ),
                    album.numbers.map { AlbumTrackEntity(it.song.value, id, it.number, it.disc) },
                    album.missing.map {
                        AlbumMissingTrackEntity(
                            id,
                            it.trackId,
                            it.title,
                            it.artist,
                            it.number,
                            it.disc,
                            it.durationSec,
                        )
                    },
                )
            },
        )

    override suspend fun forgetDeparted() = dao.removeDeparted()

    override fun observeProgress(): Flow<AlbumTrackProgress> =
        dao.observeProgress().map { AlbumTrackProgress(it.total, it.found) }.distinctUntilChanged()

    override fun observeLookup(album: AlbumId): Flow<TrackLookup?> =
        dao
            .observeLookup(album.value)
            .map { row -> row?.let { TrackLookup(it.found, it.checkedAt, it.signature, it.tracksKnown) } }
            .distinctUntilChanged()
}
