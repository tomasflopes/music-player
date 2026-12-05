package dev.tomasflopes.musicplayer.core.taste.lists

import dev.tomasflopes.musicplayer.core.model.ArtistId
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.taste.config.ShuffleRefillConfig
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.random.Random

class TasteShufflePolicyTest {
    private fun by(
        id: Long,
        artist: Long,
    ): Song = song(id, 0).copy(artistId = ArtistId(artist))

    private fun soloists(range: LongRange) = range.map { by(it, it) }

    private fun pick(
        library: List<Song>,
        config: ShuffleRefillConfig = ShuffleRefillConfig(),
        queued: List<Song> = emptyList(),
        recentlyPlayed: Set<Long> = emptySet(),
        artistScores: Map<ArtistId, Double> = emptyMap(),
        songScores: Map<SongId, Double> = emptyMap(),
        preceding: List<ArtistId> = emptyList(),
        seed: Int = 1,
    ) = TasteShufflePolicy(config).pick(
        TasteShuffleInput(
            library,
            songScores,
            artistScores,
            recentlyPlayed.mapTo(HashSet()) { SongId(it) },
            queued,
            preceding,
        ),
        Random(seed),
    )

    private fun List<Song>.ids() = map { it.id.value }

    @Test
    fun `a batch has 25 songs, none of them queued`() {
        val library = soloists(1L..100L)

        val batch = pick(library, queued = library.take(10))

        assertEquals(25, batch.size)
        assertEquals(25, batch.ids().toSet().size)
        assertTrue(batch.ids().none { it in 1L..10L })
    }

    @Test
    fun `a copy of a queued song is left out and only one copy of a recording is drawn`() {
        val original = by(1, 1).copy(title = "Same")
        val copy = by(2, 1).copy(title = "Same")
        val twins = listOf(by(3, 3).copy(title = "Twin"), by(4, 3).copy(title = "Twin"))

        val batch = pick(listOf(original, copy) + twins, queued = listOf(original))

        assertEquals(listOf(3L), batch.ids())
    }

    @Test
    fun `no more than three songs per artist`() {
        val library = (1L..30L).map { by(it, it % 2) }

        val batch = pick(library)

        assertEquals(6, batch.size)
    }

    @Test
    fun `recently played songs stay out while a whole batch can be made without them`() {
        val library = soloists(1L..40L)

        val batch = pick(library, recentlyPlayed = (1L..10L).toSet())

        assertTrue(batch.ids().none { it in 1L..10L })
    }

    @Test
    fun `recently played songs come back when too few others are left`() {
        val library = soloists(1L..30L)

        val batch = pick(library, recentlyPlayed = (1L..10L).toSet())

        assertEquals(25, batch.size)
        assertTrue(batch.ids().any { it in 1L..10L })
    }

    @Test
    fun `once everything is queued the songs outside the repeat window come back`() {
        val library = soloists(1L..30L)
        val config = ShuffleRefillConfig(repeatWindow = 20)

        val batch = pick(library, config, queued = library)

        assertEquals(10, batch.size)
        assertEquals((1L..10L).toSet(), batch.ids().toSet())
    }

    @Test
    fun `a liked artist is drawn more often than an unknown one`() {
        val library = (1L..100L).map { by(it, if (it <= 50) 1 else 2) }
        val config = ShuffleRefillConfig(batchSize = 1, lowWater = 0, artistGap = 0)
        val liked = mapOf(ArtistId(1) to 100.0)

        val firstIsLiked =
            (1..500).count { seed -> pick(library, config, artistScores = liked, seed = seed)[0].id.value <= 50 }

        assertTrue(firstIsLiked > 325, "liked artist first in $firstIsLiked of 500")
    }

    @Test
    fun `the artist gap holds across the seam`() {
        val library = (1L..60L).map { by(it, it % 6) }
        val config = ShuffleRefillConfig(batchSize = 6, lowWater = 0, artistGap = 2, maxPerArtist = 1)

        val batch = pick(library, config, preceding = listOf(ArtistId(0), ArtistId(1)))

        assertTrue(batch.take(2).none { it.artistId == ArtistId(0) || it.artistId == ArtistId(1) })
    }
}
