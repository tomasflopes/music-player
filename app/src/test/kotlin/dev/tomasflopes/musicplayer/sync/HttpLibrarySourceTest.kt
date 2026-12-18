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
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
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
}
