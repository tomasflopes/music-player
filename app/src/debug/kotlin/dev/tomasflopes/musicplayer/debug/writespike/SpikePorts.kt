package dev.tomasflopes.musicplayer.debug.writespike

import android.content.IntentSender
import kotlin.time.Duration

/** What the runner needs from the phone, apart from the candidate. All of it only reads. */
interface SpikeDisk {
    /** Every file under the spike folder, relative to it, whatever its kind. */
    suspend fun files(): List<String>

    suspend fun read(path: String): ByteArray

    /** Size and hash of a file, read as a stream. */
    suspend fun fingerprint(path: String): Fingerprint

    /** Size and modified time from a query: opening a file would make Android scan it. */
    suspend fun stat(path: String): FileStat
}

data class FileStat(
    val size: Long,
    val modifiedMs: Long,
) {
    /** As MediaStore counts it. */
    val modifiedSec get() = modifiedMs / 1000
}

/** What MediaStore holds for one file, pending rows included. */
data class IndexedRow(
    val pending: Boolean,
    val size: Long?,
    val modifiedSec: Long?,
    val durationMs: Long?,
)

data class ConsentResult(
    val granted: Boolean,
    /** How long the screen was away from focus; null when it never was. */
    val focusLostMs: Long?,
) {
    /** A person cannot read and tap a dialog faster than this; a silent request also takes the focus, briefly. */
    val dialogShown: Boolean get() = focusLostMs != null && focusLostMs >= TAP_MS

    private companion object {
        const val TAP_MS = 500L
    }
}

fun interface ConsentHost {
    suspend fun show(sender: IntentSender): ConsentResult
}

interface MediaIndex {
    /** How many rows the spike folder has. Cheap, to poll while something deletes. */
    suspend fun count(): Int

    /** Time until MediaStore shows each path with that size (null: no row), or null after a time limit. */
    suspend fun await(expected: Map<String, Long?>): Duration?

    suspend fun row(path: String): IndexedRow?
}

interface BackgroundWork {
    /** Cancels the app's own jobs that would compete with a timed run, and waits until none runs. */
    suspend fun quiet()

    suspend fun running(): Set<String>
}

object NoBackgroundWork : BackgroundWork {
    override suspend fun quiet() = Unit

    override suspend fun running() = emptySet<String>()
}

data class SongSnapshot(
    val id: Long,
    val title: String,
    val dateAdded: Long,
    val mediaStoreId: Long,
    val inLibrary: Boolean,
    val plays: Int,
    val fileSize: Long = 0,
    val fileModified: Long = 0,
    val durationMs: Long = 0,
)

fun interface LibraryProbe {
    suspend fun song(path: String): SongSnapshot?
}
