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
}

data class ConsentResult(
    val granted: Boolean,
    val dialogShown: Boolean,
)

fun interface ConsentHost {
    suspend fun show(sender: IntentSender): ConsentResult
}

interface MediaIndex {
    /** How many rows the spike folder has. Cheap, to poll while something deletes. */
    suspend fun count(): Int

    /** Time until MediaStore shows each path with that size (null: no row), or null after a time limit. */
    suspend fun await(expected: Map<String, Long?>): Duration?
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
)

fun interface LibraryProbe {
    suspend fun song(path: String): SongSnapshot?
}
