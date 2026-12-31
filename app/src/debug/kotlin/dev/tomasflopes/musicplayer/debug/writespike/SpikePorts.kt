package dev.tomasflopes.musicplayer.debug.writespike

import android.content.IntentSender
import kotlin.time.Duration

interface SpikeDisk {
    suspend fun files(): List<String>

    suspend fun read(path: String): ByteArray

    suspend fun fingerprint(path: String): Fingerprint

    suspend fun stat(path: String): FileStat
}

data class FileStat(
    val size: Long,
    val modifiedMs: Long,
) {
    val modifiedSec get() = modifiedMs / 1000
}

data class IndexedRow(
    val pending: Boolean,
    val size: Long?,
    val modifiedSec: Long?,
    val durationMs: Long?,
)

data class ConsentResult(
    val granted: Boolean,
    val focusLostMs: Long?,
) {
    val dialogShown: Boolean get() = focusLostMs != null && focusLostMs >= TAP_MS

    private companion object {
        const val TAP_MS = 500L
    }
}

fun interface ConsentHost {
    suspend fun show(sender: IntentSender): ConsentResult
}

interface MediaIndex {
    suspend fun count(): Int

    suspend fun await(expected: Map<String, Long?>): Duration?

    suspend fun row(path: String): IndexedRow?
}

interface BackgroundWork {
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
