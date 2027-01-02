package dev.tomasflopes.musicplayer.core.sync

import kotlinx.coroutines.flow.Flow
import java.io.InputStream

data class SyncRecord(
    val path: String,
    val size: Long,
    val modifiedMs: Long,
    val firstSeenMs: Long,
    val syncedAt: Long,
    val downloaded: Boolean,
    val dateApplied: Boolean,
)

interface SyncedFileStore {
    suspend fun all(): List<SyncRecord>

    suspend fun record(records: List<SyncRecord>)

    suspend fun forget(paths: List<String>)
}

data class ReviewItem(
    val path: String,
    val kept: Boolean,
    val markedAt: Long,
)

interface ReviewStore {
    fun observe(): Flow<List<ReviewItem>>

    suspend fun reopen(paths: List<String>)

    suspend fun kept(): Set<String>

    suspend fun pending(): Set<String>

    suspend fun replacePending(
        paths: List<String>,
        now: Long,
    )

    suspend fun keep(paths: List<String>)

    suspend fun forget(paths: List<String>)
}

interface RecentlyAddedDates {
    suspend fun applyFirstSeen(): Int
}

interface LibraryRefresh {
    suspend fun scanAndWait()

    fun request()
}

interface ProfileStaging {
    suspend fun save(stream: InputStream)

    suspend fun importSaved(): Int
}

interface StyleStaging {
    suspend fun save(stream: InputStream)

    suspend fun importSaved(): Int
}

interface SyncMetaStore {
    suspend fun stylesEtag(): String?

    suspend fun setStylesEtag(etag: String?)

    suspend fun profilesEtag(): String?

    suspend fun setProfilesEtag(etag: String?)

    suspend fun syncedRoot(): String?

    suspend fun setSyncedRoot(root: String)
}

fun interface CurrentMusicRoot {
    suspend fun treeUri(): String?
}

fun interface FreeSpace {
    suspend fun bytesAvailable(): Long
}
