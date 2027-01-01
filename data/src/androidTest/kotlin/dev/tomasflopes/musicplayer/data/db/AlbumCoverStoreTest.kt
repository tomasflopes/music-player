package dev.tomasflopes.musicplayer.data.db

import dev.tomasflopes.musicplayer.core.artistimage.albumcover.AlbumCover
import dev.tomasflopes.musicplayer.core.artistimage.albumcover.AlbumCoverKind
import dev.tomasflopes.musicplayer.core.model.AlbumId
import dev.tomasflopes.musicplayer.data.albumcover.RoomAlbumCoverStore
import dev.tomasflopes.musicplayer.data.db.entity.PlayEventEntity
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AlbumCoverStoreTest {
    private val db = inMemoryDatabase()
    private val store = RoomAlbumCoverStore(db.albumCoverDao())

    @After
    fun close() = db.close()

    private fun cover(kind: AlbumCoverKind) = AlbumCover(kind, "name", 5)

    @Test
    fun coverlessAlbumsComeMostPlayedFirstWithTheirSongArtists() =
        runBlocking {
            val a = db.artist("A")
            val b = db.artist("B")
            val quiet = db.album("Alpha", "A")
            val loved = db.album("Beta", "A")
            val covered = db.album("Gamma", "A")
            db.songScanDao().insert(songEntity("q.mp3", a, quiet))
            db.songScanDao().insert(songEntity("l1.mp3", a, loved))
            val played = db.songScanDao().insert(songEntity("l2.mp3", b, loved))
            db.songScanDao().insert(songEntity("c.mp3", a, covered).copy(hasCover = true))
            db.songScanDao().insert(songEntity("single.mp3", a))
            db.playEventDao().insert(
                PlayEventEntity(
                    songId = played,
                    startedAt = 1,
                    listenedMs = 1,
                    songDurationMs = 1,
                    endedBy = dev.tomasflopes.musicplayer.core.model.log.EndedBy.COMPLETED,
                    source = dev.tomasflopes.musicplayer.core.model.log.PlaySource.SONGS,
                    startedBy = dev.tomasflopes.musicplayer.core.model.log.StartedBy.PICKED,
                    shuffle = false,
                    mixId = null,
                    playlistId = null,
                ),
            )
            store.put(AlbumId(quiet), cover(AlbumCoverKind.NONE_FOUND))

            val albums = store.coverlessAlbums()

            assertEquals(listOf(loved, quiet), albums.map { it.id.value })
            assertEquals(listOf("A", "B"), albums.first().songArtists.sorted())
            assertNull(albums.first().cover)
            assertEquals(cover(AlbumCoverKind.NONE_FOUND), albums.last().cover)
        }

    @Test
    fun aChoiceIsNotOverwritten() =
        runBlocking {
            val id = AlbumId(db.album("Alpha", "A"))
            store.put(id, cover(AlbumCoverKind.HIDDEN))

            assertEquals(1, store.putUnlessChosen(mapOf(id to cover(AlbumCoverKind.FETCHED))).size)
            store.put(id, cover(AlbumCoverKind.NONE_FOUND))
            assertTrue(store.putUnlessChosen(mapOf(id to cover(AlbumCoverKind.FETCHED))).isEmpty())
        }

    @Test
    fun anAlbumThatIsDeletedOrLeavesTheLibraryTakesItsRowWithIt() =
        runBlocking {
            val artist = db.artist("A")
            val deleted = AlbumId(db.album("Alpha", "A"))
            val left = AlbumId(db.album("Beta", "A"))
            val leftChosen = AlbumId(db.album("Gamma", "A"))
            db.songScanDao().insert(songEntity("g.mp3", artist, left.value, inLibrary = false))
            store.put(deleted, cover(AlbumCoverKind.CHOSEN))
            store.put(left, cover(AlbumCoverKind.FETCHED))
            store.put(leftChosen, cover(AlbumCoverKind.CHOSEN))

            db.openHelper.writableDatabase.execSQL("DELETE FROM album WHERE id = ${deleted.value}")
            store.forgetDeparted()

            assertNull(store.get(deleted))
            assertNull(store.get(left))
            assertEquals(cover(AlbumCoverKind.CHOSEN), store.get(leftChosen))
        }
}
