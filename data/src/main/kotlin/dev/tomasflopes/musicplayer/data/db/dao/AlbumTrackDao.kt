package dev.tomasflopes.musicplayer.data.db.dao

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import dev.tomasflopes.musicplayer.data.db.entity.AlbumMissingTrackEntity
import dev.tomasflopes.musicplayer.data.db.entity.AlbumTrackEntity
import dev.tomasflopes.musicplayer.data.db.entity.AlbumTrackLookupEntity
import kotlinx.coroutines.flow.Flow

data class UnnumberedSongRow(
    val id: Long,
    val title: String,
    @ColumnInfo(name = "album_artist") val albumArtist: String,
    @ColumnInfo(name = "song_artist") val songArtist: String,
    @ColumnInfo(name = "song_id") val songId: Long,
    @ColumnInfo(name = "song_title") val songTitle: String,
    @ColumnInfo(name = "duration_ms") val durationMs: Long,
    val found: Boolean?,
    @ColumnInfo(name = "checked_at") val checkedAt: Long?,
    val signature: String?,
    @ColumnInfo(name = "tracks_known") val tracksKnown: Boolean?,
)

data class AlbumTrackProgressRow(
    val total: Int,
    val found: Int,
)

data class KeptAlbum(
    val lookup: AlbumTrackLookupEntity,
    val tracks: List<AlbumTrackEntity>,
    val missing: List<AlbumMissingTrackEntity>,
)

private const val UNNUMBERED =
    "SELECT album_id FROM song WHERE in_library = 1 AND album_id IS NOT NULL " +
        "GROUP BY album_id HAVING COUNT(*) >= 2 AND COUNT(track_number) = 0"

private const val DEPARTED =
    "album_id NOT IN (SELECT album_id FROM song WHERE in_library = 1 AND album_id IS NOT NULL)"

@Dao
abstract class AlbumTrackDao {
    @Query(
        "SELECT album.id, album.title, album.album_artist, artist.name AS song_artist, song.id AS song_id, " +
            "song.title AS song_title, song.duration_ms, lookup.found, lookup.checked_at, lookup.signature, " +
            "lookup.tracks_known " +
            "FROM album JOIN song ON song.album_id = album.id AND song.in_library = 1 " +
            "JOIN artist ON artist.id = song.artist_id " +
            "LEFT JOIN album_track_lookup AS lookup ON lookup.album_id = album.id " +
            "WHERE album.id IN ($UNNUMBERED) OR lookup.found = 1 ORDER BY album.sort_title, album.id, song.id",
    )
    abstract suspend fun unnumbered(): List<UnnumberedSongRow>

    @Query(
        "SELECT COUNT(*) AS total, IFNULL(SUM(lookup.found), 0) AS found FROM ($UNNUMBERED) AS album " +
            "LEFT JOIN album_track_lookup AS lookup ON lookup.album_id = album.album_id",
    )
    abstract fun observeProgress(): Flow<AlbumTrackProgressRow>

    @Query("SELECT * FROM album_track_lookup WHERE album_id = :albumId")
    abstract fun observeLookup(albumId: Long): Flow<AlbumTrackLookupEntity?>

    @Query("SELECT id FROM song WHERE album_id = :albumId AND in_library = 1")
    protected abstract suspend fun songsOf(albumId: Long): List<Long>

    @Upsert
    protected abstract suspend fun put(lookup: AlbumTrackLookupEntity)

    @Upsert
    protected abstract suspend fun put(tracks: List<AlbumTrackEntity>)

    @Query("DELETE FROM album_track WHERE album_id = :albumId")
    protected abstract suspend fun removeTracks(albumId: Long)

    @Query("SELECT track_id FROM album_missing_track WHERE album_id = :albumId AND hidden = 1")
    protected abstract suspend fun hiddenOf(albumId: Long): List<Long>

    @Upsert
    protected abstract suspend fun putMissing(tracks: List<AlbumMissingTrackEntity>)

    @Query("DELETE FROM album_missing_track WHERE album_id = :albumId")
    protected abstract suspend fun removeMissing(albumId: Long)

    @Transaction
    open suspend fun keep(albums: List<KeptAlbum>) {
        albums.forEach { (lookup, tracks, missing) ->
            val songs = songsOf(lookup.albumId).toSet()
            if (songs.isNotEmpty()) {
                removeTracks(lookup.albumId)
                put(lookup)
                put(tracks.filter { it.songId in songs })
                val hidden = hiddenOf(lookup.albumId).toSet()
                removeMissing(lookup.albumId)
                putMissing(missing.map { it.copy(hidden = it.trackId in hidden) })
            }
        }
    }

    @Query("DELETE FROM album_track WHERE $DEPARTED")
    protected abstract suspend fun removeDepartedTracks()

    @Query("DELETE FROM album_track_lookup WHERE $DEPARTED")
    protected abstract suspend fun removeDepartedLookups()

    @Query("DELETE FROM album_missing_track WHERE $DEPARTED")
    protected abstract suspend fun removeDepartedMissing()

    @Transaction
    open suspend fun removeDeparted() {
        removeDepartedMissing()
        removeDepartedTracks()
        removeDepartedLookups()
    }
}
