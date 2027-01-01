package dev.tomasflopes.musicplayer.ui.stats

import org.junit.Assert.assertEquals
import org.junit.Test

class NewSongsDescriptionTest {
    @Test
    fun `the tile is read as the count and the artists`() {
        assertEquals("1,719 new songs. Most by Ana, Rui and Zé.", newSongsDescription(1719, listOf("Ana", "Rui", "Zé")))
        assertEquals("1 new song. Most by Ana.", newSongsDescription(1, listOf("Ana")))
        assertEquals("2 new songs.", newSongsDescription(2, emptyList()))
    }
}
