package dev.tomasflopes.musicplayer.core.sync

import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

interface LibrarySource {
    suspend fun manifest(etag: String?): SourceResult<Fetched<Manifest>>

    suspend fun profiles(
        etag: String?,
        sink: suspend (InputStream) -> Unit,
    ): SourceResult<Fetched<Unit>>

    suspend fun styles(
        etag: String?,
        sink: suspend (InputStream) -> Unit,
    ): SourceResult<Fetched<Unit>>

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
    data class Unreachable(
        val reason: String,
    ) : SourceFailure

    data object Unauthorized : SourceFailure

    data object NotFound : SourceFailure

    data class RangeNotSatisfiable(
        val size: Long?,
    ) : SourceFailure

    data class HttpStatus(
        val code: Int,
    ) : SourceFailure

    data class Interrupted(
        val reason: String,
    ) : SourceFailure

    data class BadManifest(
        val reason: String,
    ) : SourceFailure
}

class StreamInterruptedException(
    cause: IOException,
) : IOException(cause.message, cause)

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

object HttpDates {
    private val format =
        DateTimeFormatter.ofPattern("EEE, dd MMM yyyy HH:mm:ss 'GMT'", Locale.US).withZone(ZoneOffset.UTC)

    fun format(epochMs: Long): String = format.format(Instant.ofEpochMilli(epochMs))
}

class ServerAddress(
    val baseUrl: String,
    val token: String,
) {
    override fun toString() = "ServerAddress(baseUrl=$baseUrl, token=<hidden>)"
}

interface MediaIndexer {
    suspend fun refresh(path: String): IndexResult
}

sealed interface IndexResult {
    data object Indexed : IndexResult

    data object NotSupported : IndexResult

    data class Failed(
        val reason: String,
    ) : IndexResult
}
