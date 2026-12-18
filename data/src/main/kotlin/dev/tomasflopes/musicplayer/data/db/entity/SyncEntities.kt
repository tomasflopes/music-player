package dev.tomasflopes.musicplayer.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * What the last library sync recorded for one published song (ADR 0128). [path] is the manifest's spelling,
 * [pathKey] its NFC lowercase form. No foreign key to `song`: a song is matched by path, as ADR 0037 did for playlists.
 */
@Entity(tableName = "synced_file", indices = [Index(value = ["path_key"])])
data class SyncedFileEntity(
    @PrimaryKey val path: String,
    @ColumnInfo(name = "path_key") val pathKey: String,
    val size: Long,
    @ColumnInfo(name = "modified_ms") val modifiedMs: Long,
    @ColumnInfo(name = "first_seen_ms") val firstSeenMs: Long,
    @ColumnInfo(name = "synced_at") val syncedAt: Long,
    @ColumnInfo(defaultValue = "0") val downloaded: Boolean,
    @ColumnInfo(name = "date_applied", defaultValue = "0") val dateApplied: Boolean,
)

/** A phone-only song the owner has not decided on (`PENDING`) or chose to keep (`KEPT`), ADR 0120. */
@Entity(tableName = "phone_only_review")
data class PhoneOnlyReviewEntity(
    @PrimaryKey val path: String,
    val state: String,
    @ColumnInfo(name = "marked_at") val markedAt: Long,
)
