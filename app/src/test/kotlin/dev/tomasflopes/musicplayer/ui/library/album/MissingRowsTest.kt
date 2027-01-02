package dev.tomasflopes.musicplayer.ui.library.album

import dev.tomasflopes.musicplayer.core.artistimage.albumtrack.MissingTrack
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class MissingRowsTest {
    private fun tracks(
        count: Int,
        hidden: Int = 0,
    ) = (1..count + hidden).map { MissingTrack(it.toLong(), "T$it", "A", it, 1, 100, hidden = it > count) }

    private fun kinds(
        missing: List<MissingTrack>,
        showAll: Boolean = false,
        showHidden: Boolean = false,
    ) = missingRows(missing, showAll, showHidden).map { it::class.simpleName }

    @Test
    fun `nothing missing shows nothing`() {
        assertEquals(emptyList<String>(), kinds(emptyList()))
    }

    @Test
    fun `more than eight are cut to five`() {
        assertEquals(9, kinds(tracks(8)).size)
        assertEquals(listOf("Title") + List(5) { "Song" } + "ShowAll", kinds(tracks(9)))
        assertEquals(10, kinds(tracks(9), showAll = true).size)
    }

    @Test
    fun `hidden ones wait behind the last row`() {
        assertEquals(listOf("Title", "Song", "ShowHidden"), kinds(tracks(1, hidden = 2)))
        assertEquals(listOf("ShowHidden"), kinds(tracks(0, hidden = 2)))
        assertEquals(listOf("Title", "Song", "Song", "Song"), kinds(tracks(1, hidden = 2), showHidden = true))
    }
}
