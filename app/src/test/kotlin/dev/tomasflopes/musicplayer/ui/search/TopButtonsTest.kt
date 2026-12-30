package dev.tomasflopes.musicplayer.ui.search

import androidx.compose.ui.unit.dp
import dev.tomasflopes.musicplayer.core.model.Artist
import dev.tomasflopes.musicplayer.core.model.ArtistId
import dev.tomasflopes.musicplayer.fakes.testAlbum
import dev.tomasflopes.musicplayer.fakes.testSong
import dev.tomasflopes.musicplayer.ui.components.TopButton
import dev.tomasflopes.musicplayer.ui.components.stacksButtons
import org.junit.Assert.assertEquals
import org.junit.Test

class TopButtonsTest {
    private val artist = ArtistItem(Artist(ArtistId(1), "Ada Lark", songCount = 2, albumCount = 1))
    private val album = AlbumItem(testAlbum(1, "Paper Lanterns", "Ada Lark"), cover = null)
    private val song = SongItem(testSong(1))

    @Test
    fun `each kind has its own buttons, the main one first`() {
        assertEquals(listOf(TopButton.SHUFFLE, TopButton.PLAY_IN_ORDER), topButtons(artist))
        assertEquals(listOf(TopButton.PLAY_IN_ORDER, TopButton.SHUFFLE), topButtons(album))
        assertEquals(listOf(TopButton.PLAY), topButtons(song))
    }

    @Test
    fun `shuffle shuffles and both plays play, as before`() {
        val started = mutableListOf<String>()
        TopButton.entries.forEach { button ->
            button.press(album, play = { started += "play" }, shuffle = { started += "shuffle" })
        }
        assertEquals(listOf("shuffle", "play", "play"), started)
    }

    @Test
    fun `buttons stack when the name would get less than 120 dp`() {
        assertEquals(true, stacksButtons(296.dp, count = 2))
        assertEquals(false, stacksButtons(326.dp, count = 2))
    }
}
