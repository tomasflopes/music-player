package dev.tomasflopes.musicplayer.refill

import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.log.PlaySource
import dev.tomasflopes.musicplayer.core.model.ports.PlayedSongSource
import dev.tomasflopes.musicplayer.core.model.queue.RefillSeed
import dev.tomasflopes.musicplayer.core.taste.config.DiscoverConfig
import dev.tomasflopes.musicplayer.core.taste.config.ShuffleRefillConfig
import dev.tomasflopes.musicplayer.core.taste.lists.DiscoverPolicy
import dev.tomasflopes.musicplayer.core.taste.lists.DiscoverRefill
import dev.tomasflopes.musicplayer.core.taste.lists.TasteShufflePolicy
import dev.tomasflopes.musicplayer.core.taste.score.ArtistScore
import dev.tomasflopes.musicplayer.core.taste.score.ScoreBoard
import dev.tomasflopes.musicplayer.core.taste.score.SongScore
import dev.tomasflopes.musicplayer.fakes.FakeSettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ShuffleAndDiscoverRefillSourceTest {
    private val settings = FakeSettingsRepository()

    private object NoScores : ScoreBoard {
        override fun observeRanked(): Flow<List<SongScore>> = flowOf(emptyList())

        override fun observeArtistRanked(): Flow<List<ArtistScore>> = flowOf(emptyList())
    }

    private val shuffleConfig = ShuffleRefillConfig()
    private val shuffle =
        ShuffleRefillSource(settings, refillLibrary(), NoScores, TasteShufflePolicy(shuffleConfig), shuffleConfig)

    private fun discover(heard: Set<Long> = emptySet()): DiscoverRefillSource {
        val config = DiscoverConfig()
        return DiscoverRefillSource(
            settings,
            refillLibrary(),
            PlayedSongSource { flowOf(heard.mapTo(HashSet(), ::SongId)) },
            NoScores,
            FixedVectors(spaceOf()),
            DiscoverRefill(DiscoverPolicy(config), config),
            config,
        )
    }

    @Test
    fun `each handles its own seed and refills at 5 or fewer left`() {
        assertTrue(shuffle.handles(RefillSeed.Shuffle))
        assertFalse(shuffle.handles(RefillSeed.Discover))
        assertTrue(discover().handles(RefillSeed.Discover))
        assertFalse(discover().handles(RefillSeed.Song(1)))
        assertEquals(5, shuffle.lowWater)
        assertEquals(5, discover().lowWater)
    }

    @Test
    fun `both follow the shared setting`() =
        runTest {
            settings.setExtendSingleSongs(false)

            assertFalse(shuffle.enabled())
            assertFalse(discover().enabled())
        }

    @Test
    fun `a shuffle batch has 25 songs that are not queued, logged as shuffle all`() =
        runTest {
            val batch = shuffle.batch(signal(RefillSeed.Shuffle, refs(1, 2, 3)))

            assertEquals(25, batch.songs.size)
            assertTrue(batch.songs.none { it.id.value in 1L..3L })
            assertEquals(PlaySource.SHUFFLE_ALL, batch.source)
        }

    @Test
    fun `a Discover batch has unheard songs that are not queued, logged as discover`() =
        runTest {
            val batch = discover(heard = (1L..10L).toSet()).batch(signal(RefillSeed.Discover, refs(11, 12)))

            assertEquals(25, batch.songs.size)
            assertTrue(batch.songs.all { it.id.value > 12 })
            assertEquals(PlaySource.DISCOVER, batch.source)
        }

    @Test
    fun `Discover gives nothing once every song is heard or queued`() =
        runTest {
            val queued = refs(*(51L..60L).toList().toLongArray())

            val batch = discover(heard = (1L..50L).toSet()).batch(signal(RefillSeed.Discover, queued))

            assertTrue(batch.songs.isEmpty())
        }
}
