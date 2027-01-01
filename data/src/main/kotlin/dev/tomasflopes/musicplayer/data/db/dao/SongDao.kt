package dev.tomasflopes.musicplayer.data.db.dao

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Query
import dev.tomasflopes.musicplayer.data.db.entity.SongEntity
import kotlinx.coroutines.flow.Flow

data class SongRow(
    @Embedded val song: SongEntity,
    @ColumnInfo(name = "artist_name") val artistName: String,
    @ColumnInfo(name = "album_title") val albumTitle: String?,
    @ColumnInfo(name = "donor_volume") val donorVolume: String?,
    @ColumnInfo(name = "donor_media_id") val donorMediaId: Long?,
    @ColumnInfo(name = "kept_kind") val keptKind: String?,
    @ColumnInfo(name = "kept_file") val keptFile: String?,
    @ColumnInfo(name = "counted_track") val countedTrack: Int?,
    @ColumnInfo(name = "counted_disc") val countedDisc: Int?,
    @ColumnInfo(name = "after_numbered") val afterNumbered: Boolean,
)

internal const val KEPT_KINDS = "('FETCHED', 'CHOSEN')"

internal const val SONG_COLUMNS =
    "song.*, artist.name AS artist_name, album.title AS album_title, donor.donor_volume, donor.donor_media_id, " +
        "album_cover.kind AS kept_kind, album_cover.file_name AS kept_file, " +
        "CASE WHEN fetched.fetched_id IS NULL THEN song.track_number ELSE album_track.track_number END " +
        "AS counted_track, COALESCE(album_track.disc_number, song.disc_number) AS counted_disc, " +
        "(fetched.fetched_id IS NOT NULL AND album_track.song_id IS NULL) AS after_numbered"

internal const val SONG_JOINS =
    "JOIN artist ON artist.id = song.artist_id LEFT JOIN album ON album.id = song.album_id " +
        "LEFT JOIN (SELECT album_id, volume_name AS donor_volume, media_store_id AS donor_media_id, " +
        "MIN(COALESCE(disc_number, 1) * 100000 + COALESCE(track_number, -1)) FROM song " +
        "WHERE in_library = 1 AND has_cover = 1 AND album_id IS NOT NULL GROUP BY album_id) AS donor " +
        "ON donor.album_id = song.album_id " +
        "LEFT JOIN album_cover ON album_cover.album_id = song.album_id AND album_cover.kind IN $KEPT_KINDS " +
        "LEFT JOIN (SELECT album_id AS fetched_id FROM album_track_lookup WHERE found = 1 AND album_id NOT IN " +
        "(SELECT album_id FROM song WHERE in_library = 1 AND track_number IS NOT NULL AND album_id IS NOT NULL)) " +
        "AS fetched ON fetched.fetched_id = song.album_id " +
        "LEFT JOIN album_track ON album_track.song_id = song.id AND album_track.album_id = fetched.fetched_id"

data class SongRefRow(
    val id: Long,
    @ColumnInfo(name = "artist_id") val artistId: Long,
)

private const val SELECT_ROWS = "SELECT $SONG_COLUMNS FROM song $SONG_JOINS WHERE song.in_library = 1"

@Dao
interface SongDao {
    @Query("$SELECT_ROWS ORDER BY song.sort_title, song.id")
    fun observeAll(): Flow<List<SongRow>>

    @Query("$SELECT_ROWS AND song.date_added >= :epochSec ORDER BY song.date_added DESC, song.id DESC")
    fun observeAddedSince(epochSec: Long): Flow<List<SongRow>>

    @Query(
        "$SELECT_ROWS AND song.album_id = :albumId " +
            "ORDER BY after_numbered, COALESCE(counted_disc, 1), counted_track IS NULL, counted_track, song.file_name",
    )
    fun observeAlbumSongs(albumId: Long): Flow<List<SongRow>>

    @Query("$SELECT_ROWS AND song.artist_id = :artistId ORDER BY song.sort_title, song.id")
    fun observeArtistSongs(artistId: Long): Flow<List<SongRow>>

    @Query(
        "$SELECT_ROWS AND song.id IN (SELECT song_id FROM song_feature WHERE artist_id = :artistId) " +
            "ORDER BY song.sort_title, song.id",
    )
    fun observeFeaturedOn(artistId: Long): Flow<List<SongRow>>

    @Query("$SELECT_ROWS AND song.folder_path = :folderPath ORDER BY song.file_name")
    fun observeFolderSongs(folderPath: String): Flow<List<SongRow>>

    @Query("$SELECT_ROWS AND song.id IN (:ids)")
    suspend fun songsByIds(ids: List<Long>): List<SongRow>

    @Query("SELECT id, artist_id FROM song WHERE in_library = 1")
    suspend fun allSongRefs(): List<SongRefRow>

    @Query(
        "SELECT song.id, song.title, artist.name AS main_artist FROM song " +
            "JOIN artist ON artist.id = song.artist_id WHERE song.in_library = 1",
    )
    suspend fun allSongTitles(): List<SongTitleRow>
}

data class SongTitleRow(
    val id: Long,
    val title: String,
    @ColumnInfo(name = "main_artist") val mainArtist: String,
)
