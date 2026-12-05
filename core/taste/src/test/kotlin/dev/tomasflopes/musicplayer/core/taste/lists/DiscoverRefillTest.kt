package dev.tomasflopes.musicplayer.core.taste.lists

import dev.tomasflopes.musicplayer.core.model.ArtistId
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.taste.config.DiscoverConfig
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.random.Random

class DiscoverRefillTest {
    private fun by(
        id: Long,
        artist: Long,
    ): Song = song(id, 0).copy(artistId = ArtistId(artist))

    private val library = (1L..200L).map { by(it, it) }

    @Test
    fun `queued songs count as heard, so the batch is the next unheard ones`() {
        var seen: DiscoverInput? = null
        val rule = DiscoverRule { input, _ -> input.library.filter { it.id !in input.played }.also { seen = input } }
        val heard = setOf(SongId(1))

        val input = DiscoverInput(library, heard, emptyMap())

        val batch = DiscoverRefill(rule).batch(input, library.subList(1, 5), emptyList(), Random(1))

        assertEquals(heard + (2L..5L).map(::SongId), seen?.played)
        assertEquals(25, batch.size)
        assertTrue(batch.none { it.id.value in 1L..5L })
    }

    @Test
    fun `the real rule gives a batch of unheard songs that are not queued`() {
        val batch =
            DiscoverRefill(DiscoverPolicy(), DiscoverConfig()).batch(
                DiscoverInput(library, setOf(SongId(1)), emptyMap()),
                library.take(50),
                emptyList(),
                Random(3),
            )

        assertEquals(25, batch.size)
        assertTrue(batch.all { it.id.value > 50 })
    }

    @Test
    fun `the artist gap holds across the seam`() {
        val twoArtists = (1L..40L).map { by(it, it % 2) }
        val rule = DiscoverRule { input, _ -> input.library }

        val batch =
            DiscoverRefill(rule, DiscoverConfig(refillBatchSize = 4, refillLowWater = 1, artistGap = 1)).batch(
                DiscoverInput(twoArtists, emptySet(), emptyMap()),
                emptyList(),
                listOf(ArtistId(1)),
                Random(1),
            )

        assertEquals(ArtistId(0), batch.first().artistId)
    }
}
