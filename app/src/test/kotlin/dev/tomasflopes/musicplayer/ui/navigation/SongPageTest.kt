package dev.tomasflopes.musicplayer.ui.navigation

import dev.tomasflopes.musicplayer.core.model.AlbumId
import dev.tomasflopes.musicplayer.core.model.ArtistId
import dev.tomasflopes.musicplayer.fakes.testSong
import dev.tomasflopes.musicplayer.ui.library.album.AlbumRoute
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SongPageTest {
    @Test
    fun `the title leads to the album, and to the artist without one`() {
        assertEquals(SongPage.Album(AlbumId(7)), testSong(1, albumId = 7).titlePage())
        assertEquals(SongPage.Artist(ArtistId(3)), testSong(1, albumId = null, artistId = 3).titlePage())
    }

    @Test
    fun `only the very page that is showing counts as showing`() {
        val page = SongPage.Album(AlbumId(7))

        assertTrue(page.isShowing(AlbumRoute.PATTERN, 7))
        assertFalse(page.isShowing(AlbumRoute.PATTERN, 8))
        assertFalse(SongPage.Artist(ArtistId(7)).isShowing(AlbumRoute.PATTERN, 7))
    }
}
