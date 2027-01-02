package dev.tomasflopes.musicplayer.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "album_track",
    foreignKeys = [
        ForeignKey(
            entity = SongEntity::class,
            parentColumns = ["id"],
            childColumns = ["song_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = AlbumEntity::class,
            parentColumns = ["id"],
            childColumns = ["album_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("album_id")],
)
data class AlbumTrackEntity(
    @PrimaryKey @ColumnInfo(name = "song_id") val songId: Long,
    @ColumnInfo(name = "album_id") val albumId: Long,
    @ColumnInfo(name = "track_number") val trackNumber: Int,
    @ColumnInfo(name = "disc_number") val discNumber: Int,
)

@Entity(
    tableName = "album_track_lookup",
    foreignKeys = [
        ForeignKey(
            entity = AlbumEntity::class,
            parentColumns = ["id"],
            childColumns = ["album_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class AlbumTrackLookupEntity(
    @PrimaryKey @ColumnInfo(name = "album_id") val albumId: Long,
    val found: Boolean,
    @ColumnInfo(name = "checked_at") val checkedAt: Long,
    val signature: String,
    @ColumnInfo(name = "tracks_known", defaultValue = "0") val tracksKnown: Boolean = false,
)

@Entity(
    tableName = "album_missing_track",
    primaryKeys = ["album_id", "track_id"],
    foreignKeys = [
        ForeignKey(
            entity = AlbumEntity::class,
            parentColumns = ["id"],
            childColumns = ["album_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class AlbumMissingTrackEntity(
    @ColumnInfo(name = "album_id") val albumId: Long,
    @ColumnInfo(name = "track_id") val trackId: Long,
    val title: String,
    val artist: String,
    @ColumnInfo(name = "track_number") val trackNumber: Int,
    @ColumnInfo(name = "disc_number") val discNumber: Int,
    @ColumnInfo(name = "duration_sec") val durationSec: Int,
    val hidden: Boolean = false,
)
