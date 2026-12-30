package dev.tomasflopes.musicplayer.ui.playlists

import org.junit.Assert.assertEquals
import org.junit.Test

class PlaylistActionTest {
    private fun usable(hasSongs: Boolean) = PlaylistAction.entries.filter { it.enabled(hasSongs) }

    @Test
    fun `an empty playlist cannot be played in order`() {
        assertEquals(PlaylistAction.entries - PlaylistAction.PLAY_IN_ORDER, usable(hasSongs = false))
    }

    @Test
    fun `a filled playlist offers everything`() {
        assertEquals(PlaylistAction.entries, usable(hasSongs = true))
    }
}
