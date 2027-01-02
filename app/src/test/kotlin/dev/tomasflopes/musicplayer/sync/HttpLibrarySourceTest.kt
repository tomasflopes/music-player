package dev.tomasflopes.musicplayer.sync

import dev.tomasflopes.musicplayer.core.sync.FakeLibraryServer
import dev.tomasflopes.musicplayer.core.sync.LibrarySource
import dev.tomasflopes.musicplayer.core.sync.LibrarySourceContract
import dev.tomasflopes.musicplayer.core.sync.ServerAddress
import dev.tomasflopes.musicplayer.core.sync.SourceFailure
import dev.tomasflopes.musicplayer.core.sync.SourceHarness
import dev.tomasflopes.musicplayer.core.sync.SourceResult
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.util.concurrent.TimeUnit

class HttpLibrarySourceTest {
    private val client = OkHttpClient()

    private fun harness(server: FakeLibraryServer = FakeLibraryServer()) =
        object : SourceHarness {
            override val source: LibrarySource = HttpLibrarySource(ServerAddress(server.baseUrl, server.token), client)
            override val wrongTokenSource: LibrarySource =
                HttpLibrarySource(ServerAddress(server.baseUrl, "wrong"), client)

            override fun put(
                path: String,
                bytes: ByteArray,
                modifiedMs: Long,
            ) = server.put(path, bytes, modifiedMs)

            override fun publish() = server.publish()

            override fun publishRaw(text: String) = server.publishRaw(text)

            override fun setProfiles(text: String) = server.setProfiles(text)

            override fun setStyles(text: String) = server.setStyles(text)

            override fun dropNextSongAfter(
                path: String,
                bytes: Int,
            ) = server.dropNextSongAfter(path, bytes)

            override fun close() = server.close()
        }

    @Test
    fun `the HTTP source meets the contract`() {
        val failures =
            LibrarySourceContract
                .checks { harness() }
                .mapNotNull { c -> runCatching { c.run() }.exceptionOrNull()?.let { "${c.name}: $it" } }
        assertTrue(failures.isEmpty()) { failures.joinToString("\n") }
    }

    @Test
    fun `a manifest that does not answer in time is unreachable`() {
        FakeLibraryServer().use { server ->
            server.publish()
            server.delayManifest(2_000)
            val slow = client.newBuilder().readTimeout(300, TimeUnit.MILLISECONDS).build()
            val source = HttpLibrarySource(ServerAddress(server.baseUrl, server.token), slow)
            val result = runBlocking { source.manifest(null) }
            assertTrue(result is SourceResult.Failed && result.failure is SourceFailure.Unreachable) { "got $result" }
        }
    }

    @Test
    fun `a server that is not there is unreachable`() {
        val source = HttpLibrarySource(ServerAddress("http://127.0.0.1:1", "t"), client)
        val result = runBlocking { source.manifest(null) }
        assertTrue((result as? SourceResult.Failed)?.failure is SourceFailure.Unreachable) { "got $result" }
    }

    @Test
    fun `a redirect is a status failure and the target is never asked`() {
        FakeLibraryServer().use { target ->
            FakeLibraryServer().use { origin ->
                target.publish()
                origin.redirectTo(target.baseUrl)
                val follower =
                    client
                        .newBuilder()
                        .followRedirects(true)
                        .followSslRedirects(true)
                        .build()
                val source = HttpLibrarySource(ServerAddress(origin.baseUrl, origin.token), follower)
                val result = runBlocking { source.manifest(null) }
                assertEquals(SourceFailure.HttpStatus(302), (result as? SourceResult.Failed)?.failure)
                assertTrue(target.requests.isEmpty())
            }
        }
    }

    @Test
    fun `plain http to a remote host is refused without the token in the message`() {
        val e =
            assertThrows<IllegalArgumentException> {
                HttpLibrarySource(ServerAddress("http://example.com:8443", "s3cret-token"), client)
            }
        assertFalse(e.message.orEmpty().contains("s3cret"))
    }

    @Test
    fun `https and loopback http are accepted`() {
        listOf("https://example.com", "http://127.0.0.1:8", "http://127.9.9.9", "http://localhost:8", "http://[::1]:8")
            .forEach { HttpLibrarySource(ServerAddress(it, "t"), client) }
    }
}
