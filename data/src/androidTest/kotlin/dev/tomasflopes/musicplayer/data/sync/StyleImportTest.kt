package dev.tomasflopes.musicplayer.data.sync

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.ports.MusicRoot
import dev.tomasflopes.musicplayer.core.model.styles.SongStyle
import dev.tomasflopes.musicplayer.core.model.styles.Style
import dev.tomasflopes.musicplayer.data.db.artist
import dev.tomasflopes.musicplayer.data.db.inMemoryDatabase
import dev.tomasflopes.musicplayer.data.db.songEntity
import dev.tomasflopes.musicplayer.data.styles.RoomStyleSource
import dev.tomasflopes.musicplayer.data.styles.StyleFileReader
import dev.tomasflopes.musicplayer.data.styles.StyleImporter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayInputStream
import java.io.File

@RunWith(AndroidJUnit4::class)
class StyleImportTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val db = inMemoryDatabase()
    private val dir = File(context.cacheDir, "styles-${System.nanoTime()}").apply { mkdirs() }
    private val importer = StyleImporter(db, FakeSettings(MusicRoot("content://tree", "external_primary", "Music/")))

    @After
    fun close() {
        db.close()
        dir.deleteRecursively()
    }

    private fun file(
        songs: String,
        styles: String = """{"id":11,"name":"One"},{"id":12,"name":"Two"}""",
    ) = """{"version":1,"styles":[$styles],"songs":[$songs]}"""

    private suspend fun import(
        text: String,
        maxBytes: Long = 10_000,
    ): Int {
        val staging = FileStyleStaging(dir, importer, maxBytes)
        staging.save(ByteArrayInputStream(text.toByteArray()))
        return staging.importSaved()
    }

    @Test
    fun matchesByPathIgnoringCaseSkipsUnknownAndReplacesBoth() =
        runBlocking {
            val artist = db.artist("A")
            val one = db.songScanDao().insert(songEntity("One.mp3", artist, folderPath = "Music/Album"))
            val two = db.songScanDao().insert(songEntity("two.mp3", artist, folderPath = "Music/Album"))
            val songs =
                """{"p":"album/one.MP3","s":11,"m":0.5},{"p":"Album/two.mp3","s":19,"m":1},""" +
                    """{"p":"Album/none.mp3","s":12,"m":1}"""

            assertEquals(1, import(file(songs)))
            val source = RoomStyleSource(db)
            assertEquals(listOf(Style(11, "One"), Style(12, "Two")), source.observe().first().styles)
            assertEquals(listOf(SongStyle(SongId(one), 11, 0.5)), source.observe().first().songs)

            assertEquals(1, import(file("""{"m":2.5,"s":12,"p":"Album/two.mp3"}""", """{"id":12,"name":"New"}""")))
            assertEquals(listOf(Style(12, "New")), source.observe().first().styles)
            assertEquals(listOf(SongStyle(SongId(two), 12, 2.5)), source.observe().first().songs)
        }

    @Test
    fun aBrokenOrTooLargeFileChangesNothing() =
        runBlocking {
            import(file(""))
            val broken =
                listOf(
                    """{"version":2,"styles":[],"songs":[]}""",
                    """{"version":1,"styles":[]}""",
                    file("", """{"id":10,"name":"x"}"""),
                    file("", """{"id":31,"name":"x"}"""),
                    file("", """{"id":11,"name":" "}"""),
                    file("", """{"id":11,"name":"${"x".repeat(41)}"}"""),
                    file("", """{"id":11,"name":"a"},{"id":11,"name":"b"}"""),
                    file("""{"p":"a","s":"11","m":1}"""),
                    file("""{"p":"a","s":11,"m":1e999}"""),
                    file("""{"p":"a","s":11}"""),
                    file("") + "{}",
                    file("").dropLast(1),
                )
            for (text in broken) {
                assertTrue(text, runCatching { StyleFileReader.read(text.byteInputStream()) }.isFailure)
                assertTrue(text, runCatching { import(text) }.isFailure)
            }
            assertTrue(runCatching { import(file(""), maxBytes = 10) }.isFailure)
            assertEquals(
                2,
                RoomStyleSource(db)
                    .observe()
                    .first()
                    .styles.size,
            )
        }
}
