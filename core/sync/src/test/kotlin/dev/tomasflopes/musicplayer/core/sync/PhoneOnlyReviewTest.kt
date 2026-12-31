package dev.tomasflopes.musicplayer.core.sync

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class PhoneOnlyReviewTest {
    private val inner = InMemoryLibraryWriter()
    private var access: WriteAccess = WriteAccess.Ready
    private var onDelete: (String) -> Unit = {}
    private val writer =
        object : LibraryWriter by inner {
            override suspend fun access() = access

            override suspend fun delete(path: String) {
                onDelete(path)
                inner.delete(path)
            }
        }
    private val reviews = InMemoryReviewStore()
    private val records = mutableListOf<SyncRecord>()
    private val synced =
        object : SyncedFileStore {
            override suspend fun all() = records.toList()

            override suspend fun record(records: List<SyncRecord>) = error("unused")

            override suspend fun forget(paths: List<String>) = error("unused")
        }
    private var scans = 0
    private val refresh =
        object : LibraryRefresh {
            override suspend fun scanAndWait() = error("must not wait")

            override fun request() {
                scans++
            }
        }
    private val status = MutableStateFlow(SyncStatus())
    private var indexFails = false
    private val indexer =
        object : MediaIndexer {
            override suspend fun refresh(path: String): IndexResult {
                check(!indexFails) { "no MediaStore" }
                return IndexResult.Indexed
            }
        }
    private var otherFolder = false
    private val review =
        PhoneOnlyReview(
            writer,
            PhoneSongRemover(writer, indexer),
            reviews,
            synced,
            refresh,
            { status.first().running },
            { otherFolder },
        )

    private fun onPhone(vararg paths: String) =
        runBlocking {
            paths.forEach {
                inner.writePartial(it, 1, false) { out -> out.write(1) }
                inner.commit(it, 1, 1)
            }
            reviews.replacePending(paths.toList(), 1)
        }

    private fun delete(vararg paths: String) = runBlocking { review.delete(paths.toList()) }

    private fun files() = inner.snapshot().keys

    private fun pending() = runBlocking { reviews.pending() }

    @Test
    fun `a delete removes the files and rows and asks for one scan`() {
        onPhone("a.mp3", "b.mp3", "c.mp3")
        assertEquals(DeleteResult(deleted = 2), delete("a.mp3", "b.mp3"))
        assertEquals(setOf("c.mp3"), files())
        assertEquals(setOf("c.mp3"), pending())
        assertEquals(1, scans)
    }

    @Test
    fun `nothing is deleted while a sync runs or without write access`() {
        onPhone("a.mp3")
        status.value = SyncStatus(running = true)
        assertEquals(DeleteResult(blocked = DeleteBlock.SYNC_RUNNING), delete("a.mp3"))
        status.value = SyncStatus()
        access = WriteAccess.NoMusicRoot
        assertEquals(DeleteResult(blocked = DeleteBlock.NO_WRITE_ACCESS), delete("a.mp3"))
        assertEquals(setOf("a.mp3"), files())
        assertEquals(0, scans)
    }

    @Test
    fun `a list made for another music folder deletes nothing`() {
        onPhone("a.mp3")
        otherFolder = true
        assertEquals(DeleteResult(blocked = DeleteBlock.OTHER_FOLDER), delete("a.mp3"))
        assertEquals(setOf("a.mp3"), files())
        assertEquals(setOf("a.mp3"), pending())
    }

    @Test
    fun `only a path that is pending now is deleted`() {
        onPhone("a.mp3", "b.mp3")
        runBlocking {
            review.keep(listOf("a.mp3"))
            reviews.forget(listOf("b.mp3"))
        }
        assertEquals(DeleteResult(skipped = 2), delete("a.mp3", "b.mp3"))
        assertEquals(setOf("a.mp3", "b.mp3"), files())
        runBlocking { review.reopen(listOf("a.mp3")) }
        assertEquals(DeleteResult(deleted = 1), delete("a.mp3"))
    }

    @Test
    fun `a song the server has under another case is kept and leaves the list`() {
        onPhone("A/Song.mp3")
        records += SyncRecord("a/song.MP3", 1, 1, 1, 1, false, false)
        assertEquals(DeleteResult(onServer = 1), delete("A/Song.mp3"))
        assertEquals(setOf("A/Song.mp3"), files())
        assertEquals(emptySet<String>(), pending())
        assertEquals(0, scans)
    }

    @Test
    fun `one failure among several keeps that row and goes on`() {
        onPhone("a.mp3", "b.mp3", "c.mp3")
        onDelete = { check(it != "b.mp3") { "no" } }
        assertEquals(DeleteResult(deleted = 2, failed = 1), delete("a.mp3", "b.mp3", "c.mp3"))
        assertEquals(setOf("b.mp3"), pending())
    }

    @Test
    fun `a file already gone and a failed MediaStore refresh count as deleted`() {
        onPhone("a.mp3")
        runBlocking { inner.delete("a.mp3") }
        indexFails = true
        assertEquals(DeleteResult(deleted = 1), delete("a.mp3"))
        assertEquals(emptySet<String>(), pending())
    }

    @Test
    fun `cancelled halfway, what was done is recorded and one scan is asked for`() {
        onPhone("a.mp3", "b.mp3")
        runBlocking {
            var thrown: Throwable? = null
            var job: kotlinx.coroutines.Job? = null
            job =
                launch {
                    try {
                        review.delete(listOf("a.mp3", "b.mp3"))
                    } catch (e: CancellationException) {
                        thrown = e
                    }
                }
            onDelete = { job.cancel() }
            job.join()
            assertEquals(true, thrown != null)
        }
        assertEquals(setOf("b.mp3"), files())
        assertEquals(setOf("b.mp3"), pending())
        assertEquals(1, scans)
    }

    @Test
    fun `the in-memory store keeps the contract`() = runBlocking { ReviewStoreContract.check(InMemoryReviewStore()) }
}
