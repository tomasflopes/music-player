package dev.tomasflopes.musicplayer.data.db.dao

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import dev.tomasflopes.musicplayer.data.db.entity.AlbumCoverEntity
import kotlinx.coroutines.flow.Flow

data class CoverlessAlbumRow(
    val id: Long,
    val title: String,
    @ColumnInfo(name = "album_artist") val albumArtist: String,
    @ColumnInfo(name = "song_artist") val songArtist: String,
    val kind: String?,
    @ColumnInfo(name = "file_name") val fileName: String?,
    @ColumnInfo(name = "checked_at") val checkedAt: Long?,
)

data class AlbumPlaysRow(
    @ColumnInfo(name = "album_id") val albumId: Long,
    val plays: Int,
)

data class AlbumCoverProgressRow(
    val total: Int,
    val checked: Int,
    val found: Int,
)

@Dao
abstract class AlbumCoverDao {
    @Query(
        "SELECT album.id, album.title, album.album_artist, artist.name AS song_artist, " +
            "album_cover.kind, album_cover.file_name, album_cover.checked_at FROM album " +
            "JOIN song ON song.album_id = album.id AND song.in_library = 1 " +
            "JOIN artist ON artist.id = song.artist_id " +
            "LEFT JOIN album_cover ON album_cover.album_id = album.id " +
            "WHERE album.id NOT IN (SELECT album_id FROM song " +
            "WHERE in_library = 1 AND has_cover = 1 AND album_id IS NOT NULL) " +
            "ORDER BY album.sort_title, album.id",
    )
    abstract suspend fun coverless(): List<CoverlessAlbumRow>

    @Query(
        "SELECT song.album_id, COUNT(*) AS plays FROM play_event JOIN song ON song.id = play_event.song_id " +
            "WHERE song.album_id IS NOT NULL AND play_event.ended_by != 'skipped' GROUP BY song.album_id",
    )
    abstract suspend fun plays(): List<AlbumPlaysRow>

    @Query("SELECT * FROM album_cover WHERE album_id = :albumId")
    abstract suspend fun get(albumId: Long): AlbumCoverEntity?

    @Query("SELECT * FROM album_cover")
    abstract suspend fun all(): List<AlbumCoverEntity>

    @Query("SELECT COUNT(*) + IFNULL(SUM(checked_at), 0) FROM album_cover")
    abstract fun observeStamp(): Flow<Long>

    @Query(
        "SELECT COUNT(*) AS total, COUNT(album_cover.kind) AS checked, " +
            "IFNULL(SUM(album_cover.kind IN ('FETCHED', 'CHOSEN')), 0) AS found FROM album " +
            "LEFT JOIN album_cover ON album_cover.album_id = album.id " +
            "WHERE album.id IN (SELECT album_id FROM song WHERE in_library = 1 AND album_id IS NOT NULL) " +
            "AND album.id NOT IN (SELECT album_id FROM song " +
            "WHERE in_library = 1 AND has_cover = 1 AND album_id IS NOT NULL)",
    )
    abstract fun observeProgress(): Flow<AlbumCoverProgressRow>

    @Upsert
    abstract suspend fun put(cover: AlbumCoverEntity)

    @Transaction
    open suspend fun putUnlessChosen(
        covers: List<AlbumCoverEntity>,
        chosenKinds: List<String>,
    ): List<AlbumCoverEntity> {
        val (rejected, accepted) = covers.partition { get(it.albumId)?.kind in chosenKinds }
        accepted.forEach { put(it) }
        return rejected
    }

    @Query("DELETE FROM album_cover WHERE album_id = :albumId")
    abstract suspend fun remove(albumId: Long)

    @Query(
        "DELETE FROM album_cover WHERE kind IN (:kinds) " +
            "AND album_id NOT IN (SELECT album_id FROM song WHERE in_library = 1 AND album_id IS NOT NULL)",
    )
    abstract suspend fun removeDeparted(kinds: List<String>)
}
