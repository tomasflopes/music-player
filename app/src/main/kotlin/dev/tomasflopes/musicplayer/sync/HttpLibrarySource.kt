package dev.tomasflopes.musicplayer.sync

import dev.tomasflopes.musicplayer.core.sync.Fetched
import dev.tomasflopes.musicplayer.core.sync.HttpDates
import dev.tomasflopes.musicplayer.core.sync.LibrarySource
import dev.tomasflopes.musicplayer.core.sync.LibrarySourceFactory
import dev.tomasflopes.musicplayer.core.sync.Manifest
import dev.tomasflopes.musicplayer.core.sync.ManifestCodec
import dev.tomasflopes.musicplayer.core.sync.ManifestFormatException
import dev.tomasflopes.musicplayer.core.sync.ServerAddress
import dev.tomasflopes.musicplayer.core.sync.ServerUrl
import dev.tomasflopes.musicplayer.core.sync.SongBody
import dev.tomasflopes.musicplayer.core.sync.SourceFailure
import dev.tomasflopes.musicplayer.core.sync.SourceResult
import dev.tomasflopes.musicplayer.core.sync.StreamInterruptedException
import dev.tomasflopes.musicplayer.core.sync.asInterruptible
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.job
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.io.InputStream
import java.util.concurrent.TimeUnit

class HttpLibrarySource(
    private val address: ServerAddress,
    client: OkHttpClient,
) : LibrarySource {
    private val base = address.baseUrl.toHttpUrl()

    init {
        require(
            base.isHttps || ServerUrl.isLoopback(base.host),
        ) { "Plain http is allowed only to a loopback host; use https" }
    }

    private val streamClient =
        client
            .newBuilder()
            .followRedirects(false)
            .followSslRedirects(false)
            .build()

    private val manifestClient = streamClient.newBuilder().callTimeout(MANIFEST_TIMEOUT_S, TimeUnit.SECONDS).build()

    override suspend fun manifest(etag: String?): SourceResult<Fetched<Manifest>> =
        exchange(manifestClient, url("manifest.json"), etag) { response ->
            when (response.code) {
                NOT_MODIFIED -> SourceResult.Ok(Fetched.NotModified)
                OK -> {
                    val text =
                        try {
                            response.body!!.string()
                        } catch (e: IOException) {
                            return@exchange failed(SourceFailure.Interrupted(e.message.orEmpty()))
                        }
                    try {
                        SourceResult.Ok(Fetched.Changed(ManifestCodec.read(text), response.header("ETag")))
                    } catch (e: ManifestFormatException) {
                        failed(SourceFailure.BadManifest(e.message.orEmpty()))
                    }
                }
                else -> statusFailure(response)
            }
        }

    override suspend fun profiles(
        etag: String?,
        sink: suspend (InputStream) -> Unit,
    ): SourceResult<Fetched<Unit>> = file("profiles.jsonl", etag, sink)

    override suspend fun styles(
        etag: String?,
        sink: suspend (InputStream) -> Unit,
    ): SourceResult<Fetched<Unit>> = file("styles.json", etag, sink)

    private suspend fun file(
        name: String,
        etag: String?,
        sink: suspend (InputStream) -> Unit,
    ): SourceResult<Fetched<Unit>> =
        exchange(streamClient, url(name), etag) { response ->
            when (response.code) {
                NOT_MODIFIED -> SourceResult.Ok(Fetched.NotModified)
                OK ->
                    interruptible {
                        sink(response.body!!.byteStream().asInterruptible())
                        SourceResult.Ok(Fetched.Changed(Unit, response.header("ETag")))
                    }
                else -> statusFailure(response)
            }
        }

    override suspend fun <T> song(
        path: String,
        from: Long,
        modifiedMs: Long,
        read: suspend (SongBody) -> T,
    ): SourceResult<T> =
        exchange(streamClient, songUrl(path), null, rangeFrom(from, modifiedMs)) { response ->
            val startsAt: Long
            val total: Long
            when (response.code) {
                OK -> {
                    startsAt = 0
                    total = response.body!!.contentLength()
                }
                PARTIAL -> {
                    val range = response.header("Content-Range")?.let(CONTENT_RANGE::matchEntire)?.groupValues
                    startsAt = range?.get(1)?.toLong() ?: from
                    total = range?.get(2)?.toLong() ?: -1
                }
                else -> return@exchange statusFailure(response)
            }
            val stream = response.body!!.byteStream().asInterruptible()
            val body = SongBody(startsAt, total, response.headers.getDate("Last-Modified")?.time, stream)
            interruptible { SourceResult.Ok(read(body)) }
        }

    private fun url(vararg segments: String): HttpUrl =
        base.newBuilder().apply { segments.forEach(::addPathSegment) }.build()

    private fun songUrl(path: String) = url("music", *path.split('/').toTypedArray())

    private fun rangeFrom(
        from: Long,
        modifiedMs: Long,
    ): Map<String, String> =
        if (from > 0) mapOf("Range" to "bytes=$from-", "If-Range" to HttpDates.format(modifiedMs)) else emptyMap()

    private suspend fun <T> exchange(
        client: OkHttpClient,
        url: HttpUrl,
        etag: String?,
        extra: Map<String, String> = emptyMap(),
        handle: suspend (Response) -> SourceResult<T>,
    ): SourceResult<T> =
        withContext(Dispatchers.IO) {
            val request =
                Request
                    .Builder()
                    .url(url)
                    .header("Authorization", "Bearer ${address.token}")
                    .apply {
                        etag?.let { header("If-None-Match", it) }
                        extra.forEach { (k, v) -> header(k, v) }
                    }.build()
            val call = client.newCall(request)
            val registration = currentCoroutineContext().job.invokeOnCompletion { call.cancel() }
            try {
                val response =
                    try {
                        call.execute()
                    } catch (e: IOException) {
                        return@withContext failed(SourceFailure.Unreachable(e.message ?: e.javaClass.simpleName))
                    }
                response.use { handle(it) }
            } finally {
                registration.dispose()
            }
        }

    private fun statusFailure(response: Response): SourceResult<Nothing> =
        failed(
            when (response.code) {
                UNAUTHORIZED -> SourceFailure.Unauthorized
                NOT_FOUND -> SourceFailure.NotFound
                UNSATISFIABLE -> SourceFailure.RangeNotSatisfiable(sizeOf(response))
                else -> SourceFailure.HttpStatus(response.code)
            },
        )

    private fun sizeOf(response: Response) = response.header("Content-Range")?.substringAfterLast('/')?.toLongOrNull()

    private fun failed(failure: SourceFailure) = SourceResult.Failed(failure)

    private inline fun <T> interruptible(block: () -> SourceResult<T>): SourceResult<T> =
        try {
            block()
        } catch (e: StreamInterruptedException) {
            failed(SourceFailure.Interrupted(e.message.orEmpty()))
        }

    private companion object {
        const val MANIFEST_TIMEOUT_S = 15L
        const val OK = 200
        const val PARTIAL = 206
        const val NOT_MODIFIED = 304
        const val UNAUTHORIZED = 401
        const val NOT_FOUND = 404
        const val UNSATISFIABLE = 416
        val CONTENT_RANGE = Regex("bytes (\\d+)-\\d+/(\\d+)")
    }
}

class HttpLibrarySourceFactory(
    private val client: OkHttpClient,
) : LibrarySourceFactory {
    override fun create(address: ServerAddress): LibrarySource = HttpLibrarySource(address, client)
}
