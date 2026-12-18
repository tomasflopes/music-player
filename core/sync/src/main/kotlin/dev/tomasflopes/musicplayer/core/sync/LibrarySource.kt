package dev.tomasflopes.musicplayer.core.sync

import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Where the published library is read from (ADRs 0117, 0125, 0127). The one implementation is HTTP. */
interface LibrarySource {
    /** Fetches `manifest.json`; with [etag] from an earlier fetch the answer may be [Fetched.NotModified]. */
    suspend fun manifest(etag: String?): SourceResult<Fetched<Manifest>>

    /** Streams `profiles.jsonl` to [sink]. A broken stream is [SourceFailure.Interrupted]. */
    suspend fun profiles(
        etag: String?,
        sink: suspend (InputStream) -> Unit,
    ): SourceResult<Fetched<Unit>>

    /**
     * Opens [path] from byte [from] (0 is the whole file). With `from > 0` the request is a range guarded by
     * `If-Range` on [modifiedMs], so a changed file comes back whole. [read] runs while the body is open.
     */
    suspend fun <T> song(
        path: String,
        from: Long,
        modifiedMs: Long,
        read: suspend (SongBody) -> T,
    ): SourceResult<T>
}

fun interface LibrarySourceFactory {
    fun create(address: ServerAddress): LibrarySource
}

/** [startsAt] is [from][LibrarySource.song] for a 206 and 0 for a 200. [lastModifiedMs] is the server's, when sent. */
class SongBody(
    val startsAt: Long,
    val totalSize: Long,
    val lastModifiedMs: Long?,
    val stream: InputStream,
)

sealed interface Fetched<out T> {
    data object NotModified : Fetched<Nothing>

    data class Changed<T>(
        val value: T,
        val etag: String?,
    ) : Fetched<T>
}

sealed interface SourceResult<out T> {
    data class Ok<T>(
        val value: T,
    ) : SourceResult<T>

    data class Failed(
        val failure: SourceFailure,
    ) : SourceResult<Nothing>
}

sealed interface SourceFailure {
    /** DNS failure, connection refused or timed out, no route: nothing came back. */
    data class Unreachable(
        val reason: String,
    ) : SourceFailure

    data object Unauthorized : SourceFailure

    data object NotFound : SourceFailure

    /** 416; [size] is the file's size from `Content-Range: bytes * /size`. */
    data class RangeNotSatisfiable(
        val size: Long?,
    ) : SourceFailure

    data class HttpStatus(
        val code: Int,
    ) : SourceFailure

    /** The stream broke after the response started. */
    data class Interrupted(
        val reason: String,
    ) : SourceFailure

    /** The manifest body was rejected by [ManifestCodec]. */
    data class BadManifest(
        val reason: String,
    ) : SourceFailure
}

/** A read of a [LibrarySource] stream failed. Sources turn it into [SourceFailure.Interrupted]. */
class StreamInterruptedException(
    cause: IOException,
) : IOException(cause.message, cause)

/** Makes read failures of this stream a [StreamInterruptedException], so they differ from disk failures. */
fun InputStream.asInterruptible(): InputStream =
    object : FilterInputStream(this) {
        override fun read(): Int = guard { super.read() }

        override fun read(
            b: ByteArray,
            off: Int,
            len: Int,
        ): Int = guard { super.read(b, off, len) }

        private inline fun guard(block: () -> Int): Int =
            try {
                block()
            } catch (e: StreamInterruptedException) {
                throw e
            } catch (e: IOException) {
                throw StreamInterruptedException(e)
            }
    }

/** HTTP dates (RFC 9110 IMF-fixdate), whole seconds, for `If-Range` and `Last-Modified`. */
object HttpDates {
    private val format =
        DateTimeFormatter.ofPattern("EEE, dd MMM yyyy HH:mm:ss 'GMT'", Locale.US).withZone(ZoneOffset.UTC)

    fun format(epochMs: Long): String = format.format(Instant.ofEpochMilli(epochMs))
}

/** [token] is a secret: it is kept out of [toString]. */
class ServerAddress(
    val baseUrl: String,
    val token: String,
) {
    override fun toString() = "ServerAddress(baseUrl=$baseUrl, token=<hidden>)"
}

/** Asks the system to re-read one path, so a committed file gets its MediaStore row and a deleted one loses it. */
interface MediaIndexer {
    /** [path] is relative to the music root, with `/`. Never throws except on cancellation. */
    suspend fun refresh(path: String): IndexResult
}

sealed interface IndexResult {
    data object Indexed : IndexResult

    /** The music root is on a volume this indexer cannot reach. */
    data object NotSupported : IndexResult

    data class Failed(
        val reason: String,
    ) : IndexResult
}
