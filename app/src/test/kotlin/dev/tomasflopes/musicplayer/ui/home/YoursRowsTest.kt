package dev.tomasflopes.musicplayer.ui.home

import dev.tomasflopes.musicplayer.core.model.mixes.Mix
import dev.tomasflopes.musicplayer.core.model.mixes.MixId
import dev.tomasflopes.musicplayer.core.model.playlists.Playlist
import dev.tomasflopes.musicplayer.core.model.playlists.PlaylistId
import dev.tomasflopes.musicplayer.ui.home.sections.DynamicListCard
import dev.tomasflopes.musicplayer.ui.home.sections.RewindTileLook
import dev.tomasflopes.musicplayer.ui.home.sections.YoursRow
import dev.tomasflopes.musicplayer.ui.home.sections.shown
import dev.tomasflopes.musicplayer.ui.home.sections.yoursRows
import dev.tomasflopes.musicplayer.ui.mixes.MixItem
import dev.tomasflopes.musicplayer.ui.mixes.byLastPlayed
import dev.tomasflopes.musicplayer.ui.playlists.PlaylistItem
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class YoursRowsTest {
    private fun mix(id: Long) = Mix(MixId(id), "Mix $id", emptyList(), 0, 0)

    private val rewind =
        YoursRow.OfList(DynamicListCard("rewind", "Rewind", 3, emptyList()), RewindTileLook())

    private val playlist = PlaylistItem(Playlist(PlaylistId(1), "Sunday", 24, null, 0), null)

    @Test
    fun `mixes are in last played order, never played ones after them as they were`() {
        val ordered = byLastPlayed((1L..4L).map(::mix), playedIds = listOf(3, 9, 2))

        assertEquals(listOf(3L, 2L, 1L, 4L), ordered.map { it.id.value })
    }

    @Test
    fun `Rewind comes first, then mixes, then playlists`() {
        val mixes = listOf(MixItem(mix(1)))

        assertEquals(
            listOf(rewind, YoursRow.OfMix(mixes.single()), YoursRow.OfPlaylist(playlist)),
            yoursRows(listOf(rewind), mixes, listOf(playlist)),
        )
    }

    @Test
    fun `six rows show until all are asked for`() {
        val rows = yoursRows(listOf(rewind), (1L..8L).map { MixItem(mix(it)) }, emptyList())

        assertEquals(rows.take(6), rows.shown(expanded = false))
        assertEquals(9, rows.shown(expanded = true).size)
    }
}
