package dev.tomasflopes.musicplayer.debug.labels

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

class LabelStoreTest {
    @TempDir lateinit var folder: File

    private val store by lazy { LabelStore(folder) }
    private val answered =
        testSession()
            .rateEnergy(3, 5)
            .rateMood(1, 6)
            .next()
            .skip(7)

    @Test
    fun `a saved session comes back whole, at the same item`() {
        store.save(answered)

        assertEquals(Stored.Session(answered), LabelStore(folder).load())
        assertEquals(Stored.Missing, LabelStore(File(folder, "other")).load())
    }

    @Test
    fun `a half written temp file is ignored`() {
        store.save(answered)
        File(folder, "session.json.tmp").writeText("{\"version\":1,\"ite")

        assertEquals(Stored.Session(answered), store.load())
    }

    @Test
    fun `a broken file is reported and left in place`() {
        store.save(answered)
        val file = File(folder, "session.json")
        val whole = file.readText()
        for (broken in listOf(
            "",
            whole.take(whole.length / 2),
            "[]",
            "{}",
            whole.replace("\"cursor\":2", "\"cursor\":99"),
        )) {
            file.writeText(broken)

            assertEquals(Stored.Broken, store.load())
            assertEquals(broken, file.readText())
        }
    }

    @Test
    fun `archiving keeps the old file under another name`() {
        store.save(answered)
        store.archive(now = 42)
        store.save(testSession())
        store.archive(now = 42)

        assertEquals(Stored.Missing, store.load())
        assertEquals(listOf("session-42-1.json", "session-42.json"), folder.list()!!.sorted())
    }
}
