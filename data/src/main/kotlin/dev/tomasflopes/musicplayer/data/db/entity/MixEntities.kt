package dev.tomasflopes.musicplayer.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "mix")
data class MixEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

@Entity(
    tableName = "mix_seed",
    primaryKeys = ["mix_id", "kind", "ref_id"],
    foreignKeys = [
        ForeignKey(
            entity = MixEntity::class,
            parentColumns = ["id"],
            childColumns = ["mix_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["mix_id", "position"])],
)
data class MixSeedEntity(
    @ColumnInfo(name = "mix_id") val mixId: Long,
    val position: Int,
    val kind: String,
    @ColumnInfo(name = "ref_id") val refId: Long,
)
