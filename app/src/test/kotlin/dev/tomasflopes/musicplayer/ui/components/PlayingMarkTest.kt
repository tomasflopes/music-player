package dev.tomasflopes.musicplayer.ui.components

import dev.tomasflopes.musicplayer.core.model.SongId
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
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

    @Test
    fun `the bars stay between 30 and 100 percent and settle to the still shape`() {
        val heights = (0..2).flatMap { bar -> (0L..3000L step 10).map { barShare(bar, it, 1f) } }
        assertTrue(heights.all { it in 0.29f..1.01f })
        assertEquals(listOf(0.6f, 1f, 0.45f), (0..2).map { barShare(it, 1234, 0f) })
    }
}
