package dev.tomasflopes.musicplayer.ui.library.album

import dev.tomasflopes.musicplayer.fakes.testAlbum
import dev.tomasflopes.musicplayer.fakes.testSong
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AlbumTextsTest {
    private fun lasting(vararg minutes: Long) =
        minutes.mapIndexed { index, length -> testSong(index + 1L).copy(durationMs = length * 60_000) }

    @Test
    fun `minutes below an hour, hours from there`() {
        assertEquals("0 min", albumDurationText(emptyList()))
        assertEquals("59 min", albumDurationText(lasting(30, 29)))
        assertEquals("1 h 0 min", albumDurationText(lasting(60)))
        assertEquals("1 h 12 min", albumDurationText(lasting(40, 32)))
    }

    @Test
    fun `a song without a duration counts as nothing`() {
        assertEquals("3 min", albumDurationText(lasting(3, 0)))
    }

    @Test
    fun `a track names its artist only when it differs from the album artist`() {
        val album = testAlbum(1, "Album", "Ada Lark")
        assertNull(trackArtist(testSong(1, artistName = "Ada Lark"), album))
        assertEquals("Bo Fennel", trackArtist(testSong(2, artistName = "Bo Fennel"), album))
    }
}
