package dev.tomasflopes.musicplayer.core.artistimage.albumtrack

import dev.tomasflopes.musicplayer.core.model.AlbumId
import dev.tomasflopes.musicplayer.core.model.SongId
import kotlinx.coroutines.flow.Flow

data class AlbumSong(
    val id: SongId,
    val title: String,
    val durationMs: Long,
)

data class TrackLookup(
    val found: Boolean,
    val checkedAtMs: Long,
    val signature: String,
    val tracksKnown: Boolean = false,
)

data class UnnumberedAlbum(
    val id: AlbumId,
    val title: String,
    val albumArtist: String,
    val songArtists: List<String>,
    val songs: List<AlbumSong>,
    val lookup: TrackLookup?,
) {
    val artists: List<String> get() = (listOf(albumArtist) + songArtists).filter { it.isNotBlank() }.distinct()
}

data class SongNumber(
    val song: SongId,
    val number: Int,
    val disc: Int,
)

data class MissingTrack(
    val trackId: Long,
    val title: String,
    val artist: String,
    val number: Int,
    val disc: Int,
    val durationSec: Int,
    val hidden: Boolean = false,
)

data class AlbumTracks(
    val album: AlbumId,
    val lookup: TrackLookup,
    val numbers: List<SongNumber>,
    val missing: List<MissingTrack> = emptyList(),
)

data class AlbumTrackProgress(
    val total: Int,
    val found: Int,
)

interface AlbumTrackStore {
    suspend fun unnumberedAlbums(): List<UnnumberedAlbum>

    suspend fun keep(albums: List<AlbumTracks>)

    suspend fun forgetDeparted()

    fun observeProgress(): Flow<AlbumTrackProgress>

    fun observeLookup(album: AlbumId): Flow<TrackLookup?>
}
