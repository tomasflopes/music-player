package dev.tomasflopes.musicplayer.ui.components

import dev.tomasflopes.musicplayer.core.model.SongId
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class PlayingMarkTest {
    private val playing = PlayingSong(SongId(1), playing = true)

    @Test
    fun `only the loaded song's rows are marked, and none while nothing is loaded`() {
        assertEquals(PlayingMark.PLAYING, playing.markFor(SongId(1)))
        assertNull(playing.markFor(SongId(2)))
        assertNull(null.markFor(SongId(1)))
    }

    @Test
    fun `a marked row is read as playing or paused`() {
        assertEquals("Playing", playing.markFor(SongId(1))?.spoken)
        assertEquals("Paused", playing.copy(playing = false).markFor(SongId(1))?.spoken)
    }
}
