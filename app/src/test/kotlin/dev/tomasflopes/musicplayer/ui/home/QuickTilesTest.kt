package dev.tomasflopes.musicplayer.ui.home

import dev.tomasflopes.musicplayer.core.model.mixes.Mix
import dev.tomasflopes.musicplayer.core.model.mixes.MixId
import dev.tomasflopes.musicplayer.ui.home.sections.DynamicListCard
import dev.tomasflopes.musicplayer.ui.home.sections.QuickTile
import dev.tomasflopes.musicplayer.ui.home.sections.quickTiles
import dev.tomasflopes.musicplayer.ui.home.sections.shown
import dev.tomasflopes.musicplayer.ui.mixes.MixItem
import dev.tomasflopes.musicplayer.ui.mixes.byLastPlayed
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class QuickTilesTest {
    private fun mix(id: Long) = Mix(MixId(id), "Mix $id", emptyList(), 0, 0)

    private val rewind = DynamicListCard("rewind", "Rewind", 3, emptyList())

    @Test
    fun `mixes are in last played order, never played ones after them as they were`() {
        val ordered = byLastPlayed((1L..4L).map(::mix), playedIds = listOf(3, 9, 2))

        assertEquals(listOf(3L, 2L, 1L, 4L), ordered.map { it.id.value })
    }

    @Test
    fun `Rewind is first when there is one and absent otherwise`() {
        val mixes = listOf(MixItem(mix(1), null))

        assertEquals(QuickTile.Rewind(rewind), quickTiles(rewind, mixes).first())
        assertEquals(listOf(QuickTile.OfMix(mixes.single())), quickTiles(null, mixes))
    }

    @Test
    fun `six tiles show until all are asked for`() {
        val tiles = quickTiles(rewind, (1L..8L).map { MixItem(mix(it), null) })

        assertEquals(tiles.take(6), tiles.shown(expanded = false))
        assertEquals(9, tiles.shown(expanded = true).size)
    }
}
