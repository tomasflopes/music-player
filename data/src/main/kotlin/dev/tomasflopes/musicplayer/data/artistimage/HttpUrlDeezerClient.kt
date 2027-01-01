package dev.tomasflopes.musicplayer.data.artistimage

import dev.tomasflopes.musicplayer.core.artistimage.DeezerClient
import dev.tomasflopes.musicplayer.core.artistimage.albumcover.DeezerAlbumClient
import dev.tomasflopes.musicplayer.core.artistimage.albumcover.ImageDownloader
import dev.tomasflopes.musicplayer.data.albumcover.MAX_COVER_BYTES
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

class HttpUrlDeezerClient(
    private val baseUrl: String = DEFAULT_BASE_URL,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
    maxParallel: Int = DEFAULT_PARALLEL,
) : DeezerClient,
    DeezerAlbumClient,
    ImageDownloader {
    private val gate = Semaphore(maxParallel)

    override suspend fun searchArtists(
        query: String,
        limit: Int,
    ): String? = search("artist", query, limit)

    override suspend fun searchAlbums(
        query: String,
        limit: Int,
    ): String? = search("album", query, limit)

    override suspend fun artistAlbums(
        artistId: Long,
        limit: Int,
    ): String? = json("$baseUrl/artist/$artistId/albums?limit=$limit")

    override suspend fun albumTracks(
        albumId: Long,
        limit: Int,
        index: Int,
    ): String? = json("$baseUrl/album/$albumId/tracks?limit=$limit&index=$index", MAX_TRACKS_BYTES)

    override suspend fun download(url: String): ByteArray? =
        get(url, "image/*") { if (responseCode == HttpURLConnection.HTTP_OK) readCapped(MAX_COVER_BYTES) else null }

    private suspend fun search(
        kind: String,
        query: String,
        limit: Int,
    ): String? {
        val encoded = URLEncoder.encode(query, "UTF-8")
        return json("$baseUrl/search/$kind?q=$encoded&limit=$limit")
    }

    private suspend fun json(
        url: String,
        max: Int = MAX_BODY_BYTES,
    ): String? =
        get(url, "application/json") {
            when (responseCode) {
                HttpURLConnection.HTTP_OK -> readCapped(max)?.toString(Charsets.UTF_8)
                HTTP_TOO_MANY_REQUESTS -> QUOTA_ANSWER
                else -> null
            }
        }

    @Suppress("SwallowedException") // a network failure answers null
    private suspend fun <T> get(
        url: String,
        accept: String,
        read: HttpURLConnection.() -> T?,
    ): T? =
        gate.withPermit {
            withContext(dispatcher) {
                try {
                    val connection = URL(url).openConnection() as HttpURLConnection
                    try {
                        connection.connectTimeout = TIMEOUT_MS
                        connection.readTimeout = TIMEOUT_MS
                        connection.setRequestProperty("Accept", accept)
                        connection.read()
                    } finally {
                        connection.disconnect()
                    }
                } catch (e: IOException) {
                    null
                }
            }
        }

    private fun HttpURLConnection.readCapped(max: Int): ByteArray? {
        val bytes = inputStream.use { it.readNBytes(max + 1) }
        return bytes.takeIf { it.size <= max }
    }

    companion object {
        const val DEFAULT_BASE_URL = "https://api.deezer.com"
        private const val DEFAULT_PARALLEL = 2
        private const val TIMEOUT_MS = 8_000
        private const val MAX_BODY_BYTES = 256 * 1024
        private const val MAX_TRACKS_BYTES = 1024 * 1024
        private const val HTTP_TOO_MANY_REQUESTS = 429
        private const val QUOTA_ANSWER = """{"error":{"code":4}}"""
    }
}
