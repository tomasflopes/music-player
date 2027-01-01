package dev.tomasflopes.musicplayer.data.db

import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.data.db.entity.SongEntity
import dev.tomasflopes.musicplayer.data.repo.RoomSongReader
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AlbumCoverBorrowingTest {
    private val db = inMemoryDatabase()

    @After
    fun close() = db.close()

    private suspend fun insert(
        entity: SongEntity,
        cover: Boolean,
    ) = db.songScanDao().insert(entity.copy(hasCover = cover))

    private suspend fun songs(): Map<String, Song> =
        RoomSongReader(db).observeSongs().first().associateBy { it.fileName }

    @Test
    fun aSongWithoutACoverBorrowsTheFirstCoverOfItsAlbum() =
        runBlocking {
            val artist = db.artist("A")
            val album = db.album("One", "A")
            val other = db.album("Two", "A")
            insert(songEntity("bare.mp3", artist, album, track = 1), cover = false)
            insert(songEntity("third.mp3", artist, album, track = 3), cover = true)
            insert(songEntity("second.mp3", artist, album, track = 2), cover = true)
            insert(songEntity("gone.mp3", artist, other, inLibrary = false), cover = true)
            insert(songEntity("alone.mp3", artist, other), cover = false)
            insert(songEntity("single.mp3", artist), cover = false)

            val songs = songs()

            assertTrue(songs.getValue("bare.mp3").hasCover)
            assertEquals(songs.getValue("second.mp3").contentUri, songs.getValue("bare.mp3").borrowedCoverUri)
            assertNull(songs.getValue("third.mp3").borrowedCoverUri)
            assertFalse(songs.getValue("alone.mp3").hasCover)
            assertFalse(songs.getValue("single.mp3").hasCover)
        }
}
