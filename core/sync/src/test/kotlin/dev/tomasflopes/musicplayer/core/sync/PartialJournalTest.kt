package dev.tomasflopes.musicplayer.core.sync

import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

/** What the next `partials()` says after a process died at each step (ADR 0136). */
class PartialJournalTest {
    private val journal = InMemoryPartialJournal()
    private val writer = InMemoryLibraryWriter(journal)

    private fun partials() = runBlocking { writer.partials() }

    private fun entries() = runBlocking { journal.all(InMemoryLibraryWriter.ROOT) }

    private fun write(text: String) =
        runBlocking { writer.writePartial("d/a.mp3", 3, false) { it.write(text.toByteArray()) } }

    @Test
    fun `the in-memory journal keeps the contract`() =
        runBlocking { PartialJournalContract.check(InMemoryPartialJournal()) }

    @Test
    fun `killed after add, before the file exists`() {
        runBlocking { journal.add(InMemoryLibraryWriter.ROOT, "d/a.mp3", 3) }
        assertEquals(emptyList<PartialFile>(), partials())
        assertEquals(emptyList<PartialEntry>(), entries())
    }

    @Test
    fun `killed while writing`() {
        assertThrows<IllegalStateException> {
            runBlocking {
                writer.writePartial("d/a.mp3", 3, false) {
                    it.write("abc".toByteArray())
                    error("killed")
                }
            }
        }
        assertEquals(listOf(PartialFile("d/a.mp3", 3, 3)), partials())
    }

    @Test
    fun `killed between the delete and the rename keeps the whole partial`() {
        write("old")
        runBlocking { writer.commit("d/a.mp3", 3, 3) }
        write("newer!")
        writer.beforeRename = { error("killed") }
        assertThrows<IllegalStateException> { runBlocking { writer.commit("d/a.mp3", 3, 6) } }
        assertEquals(listOf(PartialFile("d/a.mp3", 3, 6)), partials())
    }

    @Test
    fun `killed after the rename, before remove`() {
        write("abc")
        runBlocking {
            writer.commit("d/a.mp3", 3, 3)
            journal.add(InMemoryLibraryWriter.ROOT, "d/a.mp3", 3)
        }
        assertEquals(emptyList<PartialFile>(), partials())
        assertEquals(emptyList<PartialEntry>(), entries())
    }

    @Test
    fun `an entry is kept while the music root cannot be read, and other roots are left alone`() {
        runBlocking {
            journal.add(InMemoryLibraryWriter.ROOT, "gone.mp3", 1)
            journal.add("other/", "x.mp3", 1)
        }
        writer.rootReadable = false
        assertEquals(emptyList<PartialFile>(), partials())
        assertEquals(listOf(PartialEntry("gone.mp3", 1)), entries())
        writer.rootReadable = true
        partials()
        assertEquals(listOf(PartialEntry("x.mp3", 1)), runBlocking { journal.all("other/") })
    }

    @Test
    fun `discard without a file removes the entry`() {
        runBlocking {
            journal.add(InMemoryLibraryWriter.ROOT, "a.mp3", 1)
            writer.discardPartial("a.mp3", 1)
        }
        assertEquals(emptyList<PartialEntry>(), entries())
    }
}
