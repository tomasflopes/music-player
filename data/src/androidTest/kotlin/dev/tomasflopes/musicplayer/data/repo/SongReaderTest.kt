package dev.tomasflopes.musicplayer.data.repo

import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.tomasflopes.musicplayer.core.model.AlbumId
import dev.tomasflopes.musicplayer.core.model.ArtistId
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.ports.SongReader
import dev.tomasflopes.musicplayer.data.db.MusicDatabase
import dev.tomasflopes.musicplayer.data.db.album
import dev.tomasflopes.musicplayer.data.db.artist
import dev.tomasflopes.musicplayer.data.db.inMemoryDatabase
import dev.tomasflopes.musicplayer.data.db.songEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

private const val TIMEOUT_MS = 5_000L

/** What every [SongReader] over Room must do; run once per implementation. */
abstract class SongReaderContract {
    protected val db: MusicDatabase = inMemoryDatabase()

    abstract fun reader(): SongReader

    @After
    fun close() = db.close()

    protected suspend fun add(
        fileName: String,
        artistId: Long,
        albumId: Long? = null,
        inLibrary: Boolean = true,
    ): Long = db.songScanDao().insert(songEntity(fileName, artistId, albumId, inLibrary = inLibrary))

    private fun List<Song>.titles() = map { it.title }

    @Test
    fun readsOnlyLibrarySongsInTitleOrder() =
        runBlocking {
            val artist = db.artist("A")
            add("b.mp3", artist)
            add("a.mp3", artist)
            add("gone.mp3", artist, inLibrary = false)
            assertEquals(listOf("a", "b"), reader().observeSongs().first().titles())
        }

    @Test
    fun anEmptyLibraryIsAnEmptyList() =
        runBlocking {
            assertEquals(emptyList<Song>(), reader().observeSongs().first())
        }

    @Test
    fun readsByAlbumArtistFolderDateAndId() =
        runBlocking {
            val artist = db.artist("A")
            val album = db.album("Al", "A")
            val b = add("b.mp3", artist, album)
            val a = add("a.mp3", artist, album)
            val reader = reader()
            val both = listOf("a", "b")
            assertEquals(both, reader.observeAlbumSongs(AlbumId(album)).first().titles())
            assertEquals(both, reader.observeArtistSongs(ArtistId(artist)).first().titles())
            assertEquals(both, reader.observeFolderSongs("Music/Album").first().titles())
            assertEquals(2, reader.observeAddedSince(0).first().size)
            assertEquals(emptyList<Song>(), reader.observeFeaturedOn(ArtistId(artist)).first())
            assertEquals(listOf("b", "a"), reader.songsByIds(listOf(SongId(b), SongId(a))).titles())
            assertEquals(2, reader.allSongRefs().size)
        }
}

@RunWith(AndroidJUnit4::class)
class RoomSongReaderTest : SongReaderContract() {
    override fun reader(): SongReader = RoomSongReader(db)
}

@RunWith(AndroidJUnit4::class)
class SharedRoomSongReaderTest : SongReaderContract() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun reader(): SongReader = SharedSongReader(RoomSongReader(db), scope) { throw AssertionError(it) }

    @After
    fun stop() = scope.cancel()

    @Test
    fun aWriteReachesTheKeptListAlsoWhenNobodyCollects() =
        runBlocking {
            val artist = db.artist("A")
            add("a.mp3", artist)
            val reader = reader()
            assertEquals(1, reader.observeSongs().first().size)
            val b = add("b.mp3", artist)
            // Nobody collects here. The old list may still be served for a moment, then the new one.
            withTimeout(TIMEOUT_MS) { reader.observeSongs().first { it.size == 2 } }
            db.songScanDao().setInLibrary(b, false)
            withTimeout(TIMEOUT_MS) { reader.observeSongs().first { it.size == 1 } }
            Unit
        }
}
