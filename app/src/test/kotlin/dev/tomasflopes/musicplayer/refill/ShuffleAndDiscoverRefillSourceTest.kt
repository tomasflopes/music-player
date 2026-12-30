package dev.tomasflopes.musicplayer.refill

import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.log.EndedBy
import dev.tomasflopes.musicplayer.core.model.log.PlayEvent
import dev.tomasflopes.musicplayer.core.model.log.PlaySource
import dev.tomasflopes.musicplayer.core.model.log.StartedBy
import dev.tomasflopes.musicplayer.core.model.ports.HeardSongSource
import dev.tomasflopes.musicplayer.core.model.ports.PlayEventSource
import dev.tomasflopes.musicplayer.core.model.queue.RefillSeed
import dev.tomasflopes.musicplayer.core.taste.config.DiscoverConfig
import dev.tomasflopes.musicplayer.core.taste.config.ShuffleRefillConfig
import dev.tomasflopes.musicplayer.core.taste.lists.DiscoverPolicy
import dev.tomasflopes.musicplayer.core.taste.lists.DiscoverRefill
import dev.tomasflopes.musicplayer.core.taste.lists.HeardRule
import dev.tomasflopes.musicplayer.core.taste.lists.HeardSongs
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

    private fun discover(heard: Set<Long> = emptySet()) =
        discover(HeardSongSource { flowOf(heard.mapTo(HashSet(), ::SongId)) })

    private fun discover(heard: HeardSongSource): DiscoverRefillSource {
        val config = DiscoverConfig()
        return DiscoverRefillSource(
            settings,
            refillLibrary(),
            heard,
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

    private fun skip(at: Long) =
        PlayEvent(SongId(60), at, 2_000, 200_000, EndedBy.SKIPPED, PlaySource.ALBUM, StartedBy.NAV, false)

    /** A Discover refill over a real log, with every song but 60 queued, so 60 is the only possible pick. */
    private suspend fun batchAfter(vararg rows: PlayEvent): List<Long> {
        val log =
            object : PlayEventSource {
                override fun observeSince(sinceEpochMs: Long) = flowOf(rows.toList())
            }
        val queued = refs(*(1L..59L).toList().toLongArray())
        val source = discover(HeardSongs(log, HeardRule()))
        return source.batch(signal(RefillSeed.Discover, queued)).songs.map { it.id.value }
    }

    @Test
    fun `one accidental skip keeps the song in a Discover refill`() =
        runTest {
            assertEquals(listOf(60L), batchAfter(skip(1_000)))
        }

    @Test
    fun `two separate skips take the song out of a Discover refill`() =
        runTest {
            assertEquals(emptyList<Long>(), batchAfter(skip(1_000), skip(500_000)))
        }

    @Test
    fun `Discover gives nothing once every song is heard or queued`() =
        runTest {
            val queued = refs(*(51L..60L).toList().toLongArray())

            val batch = discover(heard = (1L..50L).toSet()).batch(signal(RefillSeed.Discover, queued))

            assertTrue(batch.songs.isEmpty())
        }
}
