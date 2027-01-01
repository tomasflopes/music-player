package dev.tomasflopes.musicplayer.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.PrimaryKey

@Entity(
    tableName = "album_cover",
    foreignKeys = [
        ForeignKey(
            entity = AlbumEntity::class,
            parentColumns = ["id"],
            childColumns = ["album_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class AlbumCoverEntity(
    @PrimaryKey @ColumnInfo(name = "album_id") val albumId: Long,
    val kind: String,
    @ColumnInfo(name = "file_name") val fileName: String?,
    @ColumnInfo(name = "checked_at") val checkedAt: Long,
)
