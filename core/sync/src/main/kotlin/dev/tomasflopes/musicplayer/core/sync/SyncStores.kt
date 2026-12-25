package dev.tomasflopes.musicplayer.core.sync

import kotlinx.coroutines.flow.Flow
import java.io.InputStream

/** What the last sync recorded for one published song. [path] is the manifest's spelling. */
data class SyncRecord(
    val path: String,
    val size: Long,
    val modifiedMs: Long,
    val firstSeenMs: Long,
    val syncedAt: Long,
    /** The file reached the phone through sync. */
    val downloaded: Boolean,
    /** Its first-seen date was written to the song (see [RecentlyAddedDates]). */
    val dateApplied: Boolean,
)

interface SyncedFileStore {
    suspend fun all(): List<SyncRecord>

    /** Upsert. One transaction for the whole list (the first sync writes about 14,000 rows). */
    suspend fun record(records: List<SyncRecord>)

    suspend fun forget(paths: List<String>)
}

/** A phone-only song on the review list. [path] is relative to the music root, spelled as stored on the phone. */
data class ReviewItem(
    val path: String,
    val kept: Boolean,
    val markedAt: Long,
)

interface ReviewStore {
    /** Every row, sorted by path. */
    fun observe(): Flow<List<ReviewItem>>

    /** `KEPT` becomes pending again; a path with no row is ignored. */
    suspend fun reopen(paths: List<String>)

    suspend fun kept(): Set<String>

    suspend fun pending(): Set<String>

    /** The pending set becomes exactly [paths] (kept rows are untouched). */
    suspend fun replacePending(
        paths: List<String>,
        now: Long,
    )

    suspend fun keep(paths: List<String>)

    /** Drops any row, pending or kept. */
    suspend fun forget(paths: List<String>)
}

/** Writes the manifest's first-seen date to songs that sync downloaded and that are now in `song`. Returns how many. */
interface RecentlyAddedDates {
    suspend fun applyFirstSeen(): Int
}

interface LibraryRefresh {
    /** Requests one library scan and returns when no scan runs or waits. */
    suspend fun scanAndWait()

    /** Requests one scan and returns at once (used when the run is cancelled). */
    fun request()
}

/** profiles.jsonl is saved first and imported after the scan, because the import matches rows in `song`. */
interface ProfileStaging {
    suspend fun save(stream: InputStream)

    /** Imports the saved file; returns the matched count. Throws on failure. */
    suspend fun importSaved(): Int
}

interface SyncMetaStore {
    suspend fun profilesEtag(): String?

    suspend fun setProfilesEtag(etag: String?)

    /** The `treeUri` of the music folder the sync records belong to (ADR 0137). */
    suspend fun syncedRoot(): String?

    suspend fun setSyncedRoot(root: String)
}

/** The `treeUri` of the music folder picked now. */
fun interface CurrentMusicRoot {
    suspend fun treeUri(): String?
}

fun interface FreeSpace {
    suspend fun bytesAvailable(): Long
}
