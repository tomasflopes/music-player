package dev.tomasflopes.musicplayer.data.artistimage

import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.net.InetAddress
import java.net.InetSocketAddress

class HttpUrlDeezerClientTest {
    private val server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0)
    private val requests = mutableListOf<String>()
    private var status = 200
    private var body = """{"data":[]}"""

    init {
        server.createContext("/") { exchange ->
            requests += exchange.requestURI.toString()
            val bytes = body.toByteArray()
            exchange.sendResponseHeaders(status, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.start()
    }

    @AfterEach
    fun stop() {
        runCatching { server.stop(0) }
    }

    private fun client(url: String = "http://127.0.0.1:${server.address.port}") = HttpUrlDeezerClient(baseUrl = url)

    @Test
    fun `asks the artist search with the encoded name and the limit, and returns the body`() =
        runBlocking {
            body = """{"data":[{"name":"Beyoncé"}]}"""
            assertEquals(body, client().searchArtists("Beyoncé & Co", 5))
            assertEquals(listOf("/search/artist?q=Beyonc%C3%A9+%26+Co&limit=5"), requests)
        }

    @Test
    fun `a status other than 200 is a failure`() =
        runBlocking {
            status = 500
            assertNull(client().searchArtists("Ed", 5))
            status = 403
            assertNull(client().searchArtists("Ed", 5))
        }

    @Test
    fun `an unreachable server is a failure, not an exception`() =
        runBlocking {
            val port = server.address.port
            server.stop(0)
            assertNull(client("http://127.0.0.1:$port").searchArtists("Ed", 5))
        }

    @Test
    fun `a body past the size cap is a failure`() =
        runBlocking {
            body = "x".repeat(300 * 1024)
            assertNull(client().searchArtists("Ed", 5))
        }

    @Test
    fun `asks the album search and tells a refusal by quota`() =
        runBlocking {
            assertEquals(body, client().searchAlbums("Queen 17", 5))
            assertEquals(listOf("/search/album?q=Queen+17&limit=5"), requests)

            status = 429
            assertEquals("""{"error":{"code":4}}""", client().searchAlbums("Queen", 5))
        }

    @Test
    fun `asks an artist's albums and tells a refusal by quota`() =
        runBlocking {
            assertEquals(body, client().artistAlbums(7, 100))
            assertEquals(listOf("/artist/7/albums?limit=100"), requests)

            status = 429
            assertEquals("""{"error":{"code":4}}""", client().artistAlbums(7, 100))
        }

    @Test
    fun `downloads a picture under the size limit only`() =
        runBlocking {
            val url = "http://127.0.0.1:${server.address.port}/cover.jpg"
            assertEquals(body, client().download(url)?.toString(Charsets.UTF_8))

            body = "x".repeat(2 * 1024 * 1024 + 1)
            assertNull(client().download(url))
        }
}
