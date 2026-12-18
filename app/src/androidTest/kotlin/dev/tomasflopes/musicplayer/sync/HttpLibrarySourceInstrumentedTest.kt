package dev.tomasflopes.musicplayer.sync

import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.tomasflopes.musicplayer.core.sync.FakeLibraryServer
import dev.tomasflopes.musicplayer.core.sync.LibrarySource
import dev.tomasflopes.musicplayer.core.sync.LibrarySourceContract
import dev.tomasflopes.musicplayer.core.sync.ServerAddress
import dev.tomasflopes.musicplayer.core.sync.SourceHarness
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * `HttpLibrarySource` against `FakeLibraryServer` on loopback, on the device (ADR 0127). The contract covers 200,
 * 304, 401, 206 resume, 416 and `If-Range` answering 200 after a change; cancelling mid-stream is checked here.
 */
@RunWith(AndroidJUnit4::class)
class HttpLibrarySourceInstrumentedTest {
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
    fun meetsTheSourceContract() {
        val failures =
            LibrarySourceContract
                .checks { harness() }
                .mapNotNull { c -> runCatching { c.run() }.exceptionOrNull()?.let { "${c.name}: $it" } }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    @Test
    fun cancellingMidStreamStopsTheReadAndLeavesTheSourceUsable() {
        FakeLibraryServer().use { server ->
            val big = ByteArray(4_000_000) { it.toByte() }
            server.put("A/big.mp3", big, T0)
            server.publish()
            val source = HttpLibrarySource(ServerAddress(server.baseUrl, server.token), client)
            var read = 0L
            runBlocking {
                coroutineScope {
                    var job: Job? = null
                    job =
                        launch(start = CoroutineStart.LAZY) {
                            source.song("A/big.mp3", 0, T0) { body ->
                                val buffer = ByteArray(8192)
                                while (true) {
                                    val n = body.stream.read(buffer)
                                    if (n < 0) break
                                    read += n
                                    if (read > 100_000) job?.cancel()
                                    if (job?.isCancelled == true) ensureActive()
                                }
                            }
                        }
                    job.start()
                    job.join()
                    assertTrue("cancelled", job.isCancelled)
                }
            }
            assertTrue("stopped well before the end: $read", read < big.size)
            val again = runBlocking { source.manifest(null) }
            assertTrue("source still works: $again", again.toString().startsWith("Ok"))
            assertEquals(0, server.requests.count { it.authorization != "Bearer ${server.token}" })
        }
    }

    private companion object {
        const val T0 = 1_700_000_000_000L
    }
}
