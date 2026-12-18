package dev.tomasflopes.musicplayer.core.sync

import okhttp3.Headers
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import okhttp3.mockwebserver.SocketPolicy
import okio.Buffer
import java.net.InetAddress
import java.text.Normalizer
import java.util.concurrent.CopyOnWriteArrayList

/** One request the server saw. */
data class ServedRequest(
    val method: String,
    val path: String,
    val authorization: String?,
    val range: String?,
    val ifRange: String?,
    val ifNoneMatch: String?,
)

/**
 * The mini's static server as measured on 2026-12-18 (ADR 0125), on MockWebServer: bearer token, ETag and 304, Range
 * and 206, `If-Range` by date or ETag, 416, 401 and 404 with empty bodies, `Last-Modified` from each file, no
 * compression, 0-byte files, percent-encoded paths that resolve in NFC and NFD. It serves an in-memory library.
 * Tests, instrumented tests and the debug screen share it (ADR 0127).
 */
class FakeLibraryServer(
    val token: String = "test-token",
) : AutoCloseable {
    private class Entry(
        val bytes: ByteArray,
        val modifiedMs: Long,
        val version: Int,
    )

    private val server = MockWebServer()
    private val files = LinkedHashMap<String, Entry>()
    private val log = CopyOnWriteArrayList<ServedRequest>()
    private var manifestText = ""
    private var manifestVersion = 0
    private var profilesText = ""
    private var profilesVersion = 0
    private var dropAfter: Pair<String, Int>? = null
    private var manifestHeadersDelayMs = 0L
    private var counter = 0
    private var redirect: String? = null

    /** `http://127.0.0.1:<port>`. Starts the server on first use. */
    val baseUrl: String by lazy {
        server.dispatcher = dispatcher
        server.start(InetAddress.getByName("127.0.0.1"), 0)
        server.url("/").toString().trimEnd('/')
    }

    val requests: List<ServedRequest> get() = log.toList()

    fun clearRequests() = log.clear()

    /** Adds or changes a song. The manifest keeps saying what it said until [publish]. */
    @Synchronized
    fun put(
        path: String,
        bytes: ByteArray,
        modifiedMs: Long,
    ) {
        files[nfc(path)] = Entry(bytes, modifiedMs, ++counter)
    }

    @Synchronized
    fun remove(path: String) {
        files.remove(nfc(path))
    }

    /** Rewrites `manifest.json` from the library as it is now and gives it a new ETag. */
    @Synchronized
    fun publish(generatedAt: Long = 0) {
        val list = files.map { (p, e) -> ManifestFile(p, e.bytes.size.toLong(), e.modifiedMs, e.modifiedMs) }
        manifestText = ManifestCodec.write(Manifest(generatedAt, 1, "Music", list))
        manifestVersion++
    }

    /** Serves [text] as the manifest, even if it is not one. */
    @Synchronized
    fun publishRaw(text: String) {
        manifestText = text
        manifestVersion++
    }

    @Synchronized
    fun setProfiles(text: String) {
        profilesText = text
        profilesVersion++
    }

    /** The next response for [path] is cut after [bytes] body bytes. */
    @Synchronized
    fun dropNextSongAfter(
        path: String,
        bytes: Int,
    ) {
        dropAfter = nfc(path) to bytes
    }

    /** The manifest answers only after [ms]. */
    @Synchronized
    fun delayManifest(ms: Long) {
        manifestHeadersDelayMs = ms
    }

    /** Every authorised request is answered with a 302 to this base URL (same path). */
    @Synchronized
    fun redirectTo(baseUrl: String) {
        redirect = baseUrl
    }

    override fun close() = server.shutdown()

    private val dispatcher =
        object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val h = request.headers
                log +=
                    ServedRequest(
                        request.method.orEmpty(),
                        request.path.orEmpty(),
                        h["Authorization"],
                        h["Range"],
                        h["If-Range"],
                        h["If-None-Match"],
                    )
                if (h["Authorization"] != "Bearer $token") return MockResponse().setResponseCode(401)
                val segments = request.requestUrl?.pathSegments.orEmpty()
                return synchronized(this@FakeLibraryServer) {
                    when {
                        redirect != null ->
                            MockResponse().setResponseCode(302).setHeader("Location", redirect + request.path)
                        segments ==
                            listOf(
                                "manifest.json",
                            )
                        -> document(h, manifestText, manifestVersion, "application/json", manifestHeadersDelayMs)
                        segments ==
                            listOf(
                                "profiles.jsonl",
                            )
                        -> document(h, profilesText, profilesVersion, "application/x-ndjson", 0)
                        segments.size > 1 && segments[0] == "music" -> song(h, segments.drop(1).joinToString("/"))
                        else -> MockResponse().setResponseCode(404)
                    }
                }
            }
        }

    private fun document(
        h: Headers,
        text: String,
        version: Int,
        type: String,
        delayMs: Long,
    ): MockResponse {
        val etag = "\"d$version\""
        val response =
            if (h["If-None-Match"] == etag) {
                MockResponse().setResponseCode(304)
            } else {
                MockResponse().setResponseCode(200).setBody(Buffer().writeUtf8(text)).setHeader("Content-Type", type)
            }
        return response.setHeader("ETag", etag).setHeadersDelay(delayMs, java.util.concurrent.TimeUnit.MILLISECONDS)
    }

    private fun song(
        h: Headers,
        path: String,
    ): MockResponse {
        val entry = files[nfc(path)] ?: return MockResponse().setResponseCode(404)
        val size = entry.bytes.size
        val date = HttpDates.format(entry.modifiedMs)
        val etag = "\"s${entry.version}\""
        val start =
            h["Range"]?.let {
                Regex("bytes=(\\d+)-")
                    .matchEntire(it)
                    ?.groupValues
                    ?.get(1)
                    ?.toLong()
            }
        val ifRange = h["If-Range"]
        val rangeApplies = start != null && (ifRange == null || ifRange == date || ifRange == etag)
        val base =
            when {
                rangeApplies && start!! >= size ->
                    return MockResponse()
                        .setResponseCode(416)
                        .setHeader("Content-Range", "bytes */$size")
                        .setHeader("Content-Type", "text/plain; charset=utf-8")
                        .setBody("invalid range: failed to overlap\n")
                rangeApplies ->
                    body(path, entry.bytes, start!!.toInt())
                        .setResponseCode(206)
                        .setHeader("Content-Range", "bytes $start-${size - 1}/$size")
                else -> body(path, entry.bytes, 0).setResponseCode(200)
            }
        return base
            .setHeader("Content-Type", "audio/mpeg")
            .setHeader("Last-Modified", date)
            .setHeader("ETag", etag)
            .setHeader("Accept-Ranges", "bytes")
    }

    /** The bytes from [start]; if a drop is set for [path], declares them all but sends only [dropAfter] of them. */
    private fun body(
        path: String,
        bytes: ByteArray,
        start: Int,
    ): MockResponse {
        val rest = bytes.copyOfRange(start, bytes.size)
        val drop = dropAfter?.takeIf { it.first == nfc(path) && it.second < rest.size }
        val response = MockResponse()
        if (drop == null) return response.setBody(Buffer().write(rest))
        dropAfter = null
        // MockWebServer closes the socket halfway through the body it holds, so hold twice what must get out.
        val held = rest.copyOf(minOf(rest.size, drop.second * 2))
        return response
            .setBody(Buffer().write(held))
            .setHeader("Content-Length", rest.size)
            .setSocketPolicy(SocketPolicy.DISCONNECT_DURING_RESPONSE_BODY)
    }

    private fun nfc(path: String) = Normalizer.normalize(path, Normalizer.Form.NFC)
}
