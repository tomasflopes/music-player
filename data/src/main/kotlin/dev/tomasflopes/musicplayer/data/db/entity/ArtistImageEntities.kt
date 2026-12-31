package dev.tomasflopes.musicplayer.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "artist_image_override")
data class ArtistImageOverrideEntity(
    @PrimaryKey @ColumnInfo(name = "artist_id") val artistId: Long,
    val kind: String,
    val value: String?,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

@Entity(tableName = "artist_image_lookup")
data class ArtistImageLookupEntity(
    @PrimaryKey @ColumnInfo(name = "artist_id") val artistId: Long,
    @ColumnInfo(name = "picture_url") val pictureUrl: String?,
    @ColumnInfo(name = "checked_at") val checkedAt: Long,
)
