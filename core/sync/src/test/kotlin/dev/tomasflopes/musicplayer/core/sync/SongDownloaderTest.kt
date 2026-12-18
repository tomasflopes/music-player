package dev.tomasflopes.musicplayer.core.sync

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class SongDownloaderTest {
    private val bytes = ByteArray(200_000) { (it * 7).toByte() }
    private val file = ManifestFile("A/b c.mp3", bytes.size.toLong(), 1_700_000_000_000, 0)

    /** Records every path any call touches, so a stray path shows. */
    private class Spy(
        private val inner: InMemoryLibraryWriter,
    ) : LibraryWriter by inner {
        val touched = mutableSetOf<String>()

        override suspend fun writePartial(
            path: String,
            version: Long,
            resume: Boolean,
            body: suspend (java.io.OutputStream) -> Unit,
        ) {
            touched += path
            inner.writePartial(path, version, resume, body)
        }

        override suspend fun commit(
            path: String,
            version: Long,
            expectedSize: Long,
        ) {
            touched += path
            inner.commit(path, version, expectedSize)
        }

        override suspend fun discardPartial(
            path: String,
            version: Long,
        ) {
            touched += path
            inner.discardPartial(path, version)
        }

        override suspend fun delete(path: String) {
            touched += path
            inner.delete(path)
        }
    }

    private class RecordingIndexer(
        var result: () -> IndexResult = { IndexResult.Indexed },
    ) : MediaIndexer {
        val paths = mutableListOf<String>()

        override suspend fun refresh(path: String): IndexResult {
            paths += path
            return result()
        }
    }

    private val source =
        FakeLibrarySource().also { it.songs[file.path] = FakeLibrarySource.Song(bytes, file.modifiedMs) }
    private val disk = InMemoryLibraryWriter()
    private val writer = Spy(disk)
    private val indexer = RecordingIndexer()
    private val downloader = SongDownloader(source, writer, indexer, chunkSize = 4096)

    private fun stored() = disk.snapshot().mapValues { it.value.size }

    private fun partial(upTo: Int) =
        runBlocking { disk.writePartial(file.path, file.modifiedMs, false) { it.write(bytes, 0, upTo) } }

    @Test
    fun `a new download commits the exact bytes and refreshes`() {
        val out = runBlocking { downloader.download(file) }
        assertEquals(DownloadOutcome.Done(bytes.size.toLong(), IndexResult.Indexed), out)
        assertEquals(setOf(file.path), disk.snapshot().keys)
        assertTrue(disk.snapshot().getValue(file.path).contentEquals(bytes))
        assertEquals(listOf(file.path), indexer.paths)
        assertEquals(setOf(file.path), writer.touched)
    }

    @Test
    fun `a 206 resume appends exactly the missing bytes`() {
        partial(60_000)
        val out = runBlocking { downloader.download(file, from = 60_000) }
        assertTrue(out is DownloadOutcome.Done)
        assertEquals(60_000L, source.songCalls.single().from)
        assertTrue(disk.snapshot().getValue(file.path).contentEquals(bytes))
    }

    @Test
    fun `a 200 to a resume restarts from 0`() {
        partial(60_000)
        source.ignoreRange = true
        val out = runBlocking { downloader.download(file, from = 60_000) }
        assertTrue(out is DownloadOutcome.Done)
        assertTrue(disk.snapshot().getValue(file.path).contentEquals(bytes))
    }

    @Test
    fun `a 206 that starts elsewhere than the partial ends is changed and commits nothing`() {
        partial(60_000)
        source.startOverride = 30_000
        val out = runBlocking { downloader.download(file, from = 60_000) }
        assertEquals(DownloadOutcome.Changed, out)
        assertTrue(disk.snapshot().isEmpty())
        assertTrue(indexer.paths.isEmpty())
    }

    @Test
    fun `416 at the size commits the partial`() {
        partial(bytes.size)
        val out = runBlocking { downloader.download(file, from = bytes.size.toLong()) }
        assertTrue(out is DownloadOutcome.Done)
        assertEquals(listOf(bytes.size.toLong()), source.songCalls.map { it.from })
        assertTrue(disk.snapshot().getValue(file.path).contentEquals(bytes))
    }

    @Test
    fun `416 below the size restarts once from 0`() {
        partial(10)
        // The server says 416 for any resume; the second call (from 0) works.
        val flaky =
            object : LibrarySource by source {
                override suspend fun <T> song(
                    path: String,
                    from: Long,
                    modifiedMs: Long,
                    read: suspend (SongBody) -> T,
                ): SourceResult<T> =
                    if (from > 0) {
                        source.songCalls += FakeLibrarySource.SongCall(path, from, modifiedMs)
                        SourceResult.Failed(SourceFailure.RangeNotSatisfiable(bytes.size.toLong()))
                    } else {
                        source.song(path, from, modifiedMs, read)
                    }
            }
        val out = runBlocking { SongDownloader(flaky, writer, indexer, 4096).download(file, from = 10) }
        assertTrue(out is DownloadOutcome.Done)
        assertEquals(listOf(10L, 0L), source.songCalls.map { it.from })
        assertTrue(disk.snapshot().getValue(file.path).contentEquals(bytes))
    }

    @Test
    fun `a second 416 does not loop`() {
        val always =
            object : LibrarySource by source {
                override suspend fun <T> song(
                    path: String,
                    from: Long,
                    modifiedMs: Long,
                    read: suspend (SongBody) -> T,
                ): SourceResult<T> = SourceResult.Failed(SourceFailure.RangeNotSatisfiable(bytes.size.toLong()))
            }
        val out = runBlocking { SongDownloader(always, writer, indexer, 4096).download(file, from = 10) }
        assertTrue(out is DownloadOutcome.Failed)
    }

    @Test
    fun `a size mismatch is Changed with no commit and no partial`() {
        source.songs[file.path] = FakeLibrarySource.Song(bytes + 1, file.modifiedMs)
        val out = runBlocking { downloader.download(file) }
        assertEquals(DownloadOutcome.Changed, out)
        assertEquals(emptyMap<String, Int>(), stored())
        assertTrue(indexer.paths.isEmpty())
    }

    @Test
    fun `a Last-Modified mismatch is Changed and discards this versions partial`() {
        partial(60_000)
        source.ignoreRange = true
        source.songs[file.path] = FakeLibrarySource.Song(bytes, file.modifiedMs + 5_000)
        val out = runBlocking { downloader.download(file, from = 60_000) }
        assertEquals(DownloadOutcome.Changed, out)
        assertEquals(emptyMap<String, Int>(), stored())
    }

    @Test
    fun `a missing Last-Modified is accepted when the size matches`() {
        source.omitLastModified = true
        assertTrue(runBlocking { downloader.download(file) } is DownloadOutcome.Done)
    }

    @Test
    fun `a broken stream keeps the partial and says how many bytes`() {
        source.breakAfter = 50_000
        val out = runBlocking { downloader.download(file) }
        assertEquals(DownloadOutcome.Interrupted(50_000), out)
        assertEquals(mapOf(SyncPaths.partialPath(file.path, file.modifiedMs) to 50_000), stored())
        assertTrue(indexer.paths.isEmpty())
    }

    @Test
    fun `cancellation keeps the partial and is rethrown`() {
        val job =
            runBlocking {
                val d = async(start = CoroutineStart.LAZY) { downloader.download(file) }
                source.onBytesRead = { if (it >= 40_000) d.cancel() }
                d.start()
                d
            }
        assertThrows<CancellationException> { runBlocking { job.await() } }
        val size = stored().getValue(SyncPaths.partialPath(file.path, file.modifiedMs))
        assertTrue(size in 40_000 until bytes.size) { "partial $size" }
        assertFalse(stored().containsKey(file.path))
    }

    @Test
    fun `a name the phone cannot store is Refused`() {
        val odd = file.copy(path = "A/what?.mp3")
        source.songs[odd.path] = FakeLibrarySource.Song(bytes, odd.modifiedMs)
        val out = runBlocking { downloader.download(odd) }
        assertTrue(out is DownloadOutcome.Refused)
        assertEquals(emptyMap<String, Int>(), stored())
    }

    @Test
    fun `a failing refresh still gives Done and says so`() {
        indexer.result = { IndexResult.Failed("scanner busy") }
        val out = runBlocking { downloader.download(file) }
        assertEquals(DownloadOutcome.Done(bytes.size.toLong(), IndexResult.Failed("scanner busy")), out)
        indexer.result = { error("boom") }
        assertTrue((runBlocking { downloader.download(file) } as DownloadOutcome.Done).index is IndexResult.Failed)
    }

    @Test
    fun `the 0-byte song`() {
        val empty = ManifestFile("A/empty.mp3", 0, 1_700_000_000_000, 0)
        source.songs[empty.path] = FakeLibrarySource.Song(ByteArray(0), empty.modifiedMs)
        assertTrue(runBlocking { downloader.download(empty) } is DownloadOutcome.Done)
        assertEquals(mapOf(empty.path to 0), stored())
    }

    @Test
    fun `source failures come back as Failed and write nothing`() {
        source.failure = SourceFailure.Unauthorized
        assertEquals(DownloadOutcome.Failed(SourceFailure.Unauthorized), runBlocking { downloader.download(file) })
        source.failure = null
        assertEquals(
            DownloadOutcome.Failed(SourceFailure.NotFound),
            runBlocking { downloader.download(file.copy(path = "nope.mp3")) },
        )
        assertEquals(emptyMap<String, Int>(), stored())
    }

    @Test
    fun `commitExisting commits and refreshes without the network`() {
        partial(bytes.size)
        val out = runBlocking { downloader.commitExisting(file) }
        assertTrue(out is DownloadOutcome.Done)
        assertTrue(source.songCalls.isEmpty())
        assertEquals(listOf(file.path), indexer.paths)
        assertEquals(setOf(file.path), writer.touched)
    }

    @Test
    fun `removing a phone-only song deletes it, refreshes, and touches nothing else`() {
        runBlocking { downloader.download(file) }
        indexer.paths.clear()
        writer.touched.clear()
        val other = "Other/keep.mp3"
        runBlocking {
            disk.writePartial(other, 1, false) { it.write(1) }
            disk.commit(other, 1, 1)
        }
        val index = runBlocking { PhoneSongRemover(writer, indexer).remove(file.path) }
        assertEquals(IndexResult.Indexed, index)
        assertEquals(setOf(other), disk.snapshot().keys)
        assertEquals(listOf(file.path), indexer.paths)
        assertEquals(setOf(file.path), writer.touched)
    }
}
