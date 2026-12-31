package dev.tomasflopes.musicplayer.core.sync

import kotlinx.coroutines.ensureActive
import java.io.InputStream
import kotlin.coroutines.cancellation.CancellationException
import kotlin.coroutines.coroutineContext

sealed interface DownloadOutcome {
    /** The song is committed. [index] says whether the MediaStore refresh worked; a failure does not fail the song. */
    data class Done(
        val bytes: Long,
        val index: IndexResult,
    ) : DownloadOutcome

    /** The file on the server no longer matches the manifest. Nothing was committed; the next publish fixes it. */
    data object Changed : DownloadOutcome

    /** The phone cannot store this name, or the size was wrong. The partial is gone. */
    data class Refused(
        val reason: String,
    ) : DownloadOutcome

    /** The stream broke. The partial stays, [partialBytes] long, for `PartialRecovery` to resume. */
    data class Interrupted(
        val partialBytes: Long,
    ) : DownloadOutcome

    data class Failed(
        val failure: SourceFailure,
    ) : DownloadOutcome
}

/**
 * Downloads one song at a time into the [LibraryWriter] (ADR 0127). Touches only the path it is given.
 * Cancellation keeps the partial and is rethrown.
 */
class SongDownloader(
    private val source: LibrarySource,
    private val writer: LibraryWriter,
    private val indexer: MediaIndexer,
    private val chunkSize: Int = CHUNK,
) {
    suspend fun download(
        file: ManifestFile,
        from: Long = 0,
    ): DownloadOutcome = attempt(file, from, mayRestart = true)

    /** A `PartialRecovery.Commit` step: the partial is whole, so commit and refresh, no network. */
    suspend fun commitExisting(file: ManifestFile): DownloadOutcome = commitAndIndex(file, file.size)

    private suspend fun attempt(
        file: ManifestFile,
        from: Long,
        mayRestart: Boolean,
    ): DownloadOutcome {
        var changed = false
        var refused: String? = null
        val result =
            source.song(file.path, from, file.modifiedMs) { body ->
                if (!matches(file, body) || !startsWhereAsked(body, from)) {
                    changed = true
                    return@song
                }
                try {
                    writer.writePartial(file.path, file.modifiedMs, resume = body.startsAt > 0) { out ->
                        copy(body.stream, out)
                    }
                } catch (e: WriteRefusedException) {
                    refused = e.message
                }
            }
        return when {
            result is SourceResult.Failed -> failed(file, from, mayRestart, result.failure)
            changed -> discarded(file, DownloadOutcome.Changed)
            refused != null -> discarded(file, DownloadOutcome.Refused(refused!!))
            else -> commitAndIndex(file, file.size)
        }
    }

    private suspend fun failed(
        file: ManifestFile,
        from: Long,
        mayRestart: Boolean,
        failure: SourceFailure,
    ): DownloadOutcome =
        when {
            failure is SourceFailure.Interrupted -> DownloadOutcome.Interrupted(partialBytes(file))
            failure is SourceFailure.RangeNotSatisfiable && from > 0 -> rangeRefused(file, from, mayRestart, failure)
            else -> DownloadOutcome.Failed(failure)
        }

    /** 416 on a resume: a partial of the whole size is whole; any other size starts again, once. */
    private suspend fun rangeRefused(
        file: ManifestFile,
        from: Long,
        mayRestart: Boolean,
        failure: SourceFailure.RangeNotSatisfiable,
    ): DownloadOutcome =
        when {
            failure.size != null && failure.size != file.size -> discarded(file, DownloadOutcome.Changed)
            from == file.size -> commitAndIndex(file, file.size)
            mayRestart -> {
                writer.discardPartial(file.path, file.modifiedMs)
                attempt(file, 0, mayRestart = false)
            }
            else -> DownloadOutcome.Failed(failure)
        }

    private suspend fun commitAndIndex(
        file: ManifestFile,
        size: Long,
    ): DownloadOutcome =
        try {
            writer.commit(file.path, file.modifiedMs, size)
            DownloadOutcome.Done(size, indexer.refreshSafely(file.path))
        } catch (e: WriteRefusedException) {
            discarded(file, DownloadOutcome.Refused(e.message.orEmpty()))
        }

    private suspend fun discarded(
        file: ManifestFile,
        outcome: DownloadOutcome,
    ): DownloadOutcome {
        writer.discardPartial(file.path, file.modifiedMs)
        return outcome
    }

    private suspend fun partialBytes(file: ManifestFile): Long =
        writer.partials().firstOrNull { it.path == file.path && it.version == file.modifiedMs }?.size ?: 0

    /** A 206 must continue exactly where the partial ends; a 200 (startsAt 0) restarts and is fine. */
    private fun startsWhereAsked(
        body: SongBody,
        from: Long,
    ) = body.startsAt == 0L || body.startsAt == from

    private fun matches(
        file: ManifestFile,
        body: SongBody,
    ) = body.totalSize == file.size &&
        (body.lastModifiedMs == null || body.lastModifiedMs / MS == file.modifiedMs / MS)

    private suspend fun copy(
        input: InputStream,
        out: java.io.OutputStream,
    ) {
        val buffer = ByteArray(chunkSize)
        while (true) {
            coroutineContext.ensureActive()
            val n = input.read(buffer)
            if (n < 0) return
            out.write(buffer, 0, n)
        }
    }

    private companion object {
        const val CHUNK = 64 * 1024
        const val MS = 1000L
    }
}

/** A downloader needs the source of one sync, so Hilt provides this and the sync builds the downloader (ADR 0127). */
fun interface SongDownloaderFactory {
    fun create(source: LibrarySource): SongDownloader
}

/** Deletes one phone-only song the owner picked in the review list (ADR 0120) and refreshes its path. */
class PhoneSongRemover(
    private val writer: LibraryWriter,
    private val indexer: MediaIndexer,
) {
    suspend fun remove(path: String): IndexResult {
        writer.delete(path)
        return indexer.refreshSafely(path)
    }
}

/** The indexer is an OS boundary: any failure is a result, not a crash. */
@Suppress("TooGenericExceptionCaught")
private suspend fun MediaIndexer.refreshSafely(path: String): IndexResult =
    try {
        refresh(path)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        IndexResult.Failed(e.message ?: e.javaClass.simpleName)
    }
