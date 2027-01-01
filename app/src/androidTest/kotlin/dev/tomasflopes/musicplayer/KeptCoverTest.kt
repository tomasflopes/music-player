package dev.tomasflopes.musicplayer

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.test.platform.app.InstrumentationRegistry
import dev.tomasflopes.musicplayer.core.model.AlbumId
import dev.tomasflopes.musicplayer.core.model.ArtistId
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.ui.art.CoverArtBitmapSource
import dev.tomasflopes.musicplayer.ui.art.MediaStoreCoverArtLoader
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File

class KeptCoverTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val root = File(context.cacheDir, "kept-cover-test")
    private val loader = MediaStoreCoverArtLoader(context.contentResolver, root)

    @After
    fun clean() {
        root.deleteRecursively()
    }

    private fun picture(
        name: String,
        colour: Int,
    ): String {
        val file = File(root, "album_covers/$name")
        file.parentFile?.mkdirs()
        val bitmap = Bitmap.createBitmap(1000, 1000, Bitmap.Config.ARGB_8888).apply { eraseColor(colour) }
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return "album_covers/$name"
    }

    private fun song(kept: String?) =
        Song(
            id = SongId(1),
            title = "Song",
            artistId = ArtistId(1),
            artistName = "Artist",
            albumId = AlbumId(1),
            albumTitle = "Album",
            albumArtist = "Artist",
            trackNumber = 1,
            discNumber = 1,
            durationMs = 1_000,
            volumeName = "external_primary",
            path = "Music/s.mp3",
            fileName = "s.mp3",
            folderPath = "Music",
            dateAddedEpochSec = 0,
            contentUri = "content://media/external_primary/audio/media/1",
            hasCover = kept != null,
            keptCover = kept,
        )

    @Test
    fun aCoverThatArrivesChangesAndIsHiddenIsNeverAnsweredFromAnOldCache() =
        runBlocking {
            val red = 0xffff0000.toInt()
            val blue = 0xff0000ff.toInt()

            assertNull(loader.load(song(null), 96))
            val first = checkNotNull(loader.load(song(picture("a", red)), 96)).asAndroidBitmap()
            assertEquals(96 to red, first.width to first.getPixel(0, 0))
            val changed = checkNotNull(loader.load(song(picture("b", blue)), 96)).asAndroidBitmap()
            assertEquals(blue, changed.getPixel(0, 0))
            assertNull(loader.load(song(null), 96))
        }

    @Test
    fun theNotificationGetsTheKeptCoverAtItsSize() =
        runBlocking {
            val bitmap = CoverArtBitmapSource(loader).cover(song(picture("a", 0xff00ff00.toInt())), 256)

            assertEquals(256, bitmap?.width)
        }

    @Test
    fun aMissingFileShowsNothing() = runBlocking { assertNull(loader.load(song("album_covers/gone"), 96)) }
}
