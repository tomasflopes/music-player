package dev.tomasflopes.musicplayer.ui.nowplaying

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class ArtistWidthTest {
    @Test
    fun `the album is cut first and the artist keeps half when it needs it`() {
        assertEquals(40, artistWidth(artist = 40, album = 200, room = 100))
        assertEquals(70, artistWidth(artist = 90, album = 30, room = 100))
        assertEquals(50, artistWidth(artist = 90, album = 90, room = 100))
        assertEquals(30, artistWidth(artist = 30, album = 40, room = 100))
    }
}
