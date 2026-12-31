package dev.tomasflopes.musicplayer.core.sync

import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.coroutines.cancellation.CancellationException
import kotlin.coroutines.coroutineContext

enum class DeleteBlock { SYNC_RUNNING, NO_WRITE_ACCESS, OTHER_FOLDER }

/** How many songs went each way. [skipped] were not pending any more; [onServer] are published after all. */
data class DeleteResult(
    val deleted: Int = 0,
    val failed: Int = 0,
    val skipped: Int = 0,
    val onServer: Int = 0,
    val blocked: DeleteBlock? = null,
)

/** The owner's choices about songs that are only on the phone (ADRs 0120, 0138). The only code that deletes a song. */
class PhoneOnlyReview(
    private val writer: LibraryWriter,
    private val remover: PhoneSongRemover,
    private val reviews: ReviewStore,
    private val synced: SyncedFileStore,
    private val refresh: LibraryRefresh,
    private val syncRunning: suspend () -> Boolean,
    private val otherFolder: suspend () -> Boolean,
) {
    /** The list's paths are relative to the folder last synced; in another one they name other files (ADR 0137). */
    suspend fun listIsForAnotherFolder() = otherFolder()

    suspend fun keep(paths: List<String>) = reviews.keep(paths)

    suspend fun reopen(paths: List<String>) = reviews.reopen(paths)

    @Suppress("ReturnCount")
    suspend fun delete(paths: List<String>): DeleteResult {
        if (syncRunning()) return DeleteResult(blocked = DeleteBlock.SYNC_RUNNING)
        if (writer.access() != WriteAccess.Ready) return DeleteResult(blocked = DeleteBlock.NO_WRITE_ACCESS)
        if (otherFolder()) return DeleteResult(blocked = DeleteBlock.OTHER_FOLDER)
        val pending = reviews.pending()
        val (chosen, skipped) = paths.partition { it in pending }
        val published = synced.all().mapTo(HashSet()) { SyncPaths.key(it.path) }
        val (onServer, phoneOnly) = chosen.partition { SyncPaths.key(it) in published }
        if (onServer.isNotEmpty()) reviews.forget(onServer)
        var deleted = 0
        var failed = 0
        try {
            for (path in phoneOnly) {
                coroutineContext.ensureActive()
                // A song is removed and recorded as one step; leaving the screen cancels only between songs.
                withContext(NonCancellable) { if (remove(path)) deleted++ else failed++ }
            }
        } finally {
            if (deleted > 0) refresh.request()
        }
        return DeleteResult(deleted, failed, skipped.size, onServer.size)
    }

    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    private suspend fun remove(path: String): Boolean =
        try {
            remover.remove(path)
            val gone = !writer.exists(path)
            if (gone) reviews.forget(listOf(path))
            gone
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            false
        }
}
