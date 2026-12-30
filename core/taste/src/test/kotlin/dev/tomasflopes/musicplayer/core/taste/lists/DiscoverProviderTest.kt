package dev.tomasflopes.musicplayer.core.taste.lists

import dev.tomasflopes.musicplayer.core.model.ArtistId
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.lists.DynamicListProvider
import dev.tomasflopes.musicplayer.core.model.log.EndedBy
import dev.tomasflopes.musicplayer.core.model.log.PlayEvent
import dev.tomasflopes.musicplayer.core.model.log.PlaySource
import dev.tomasflopes.musicplayer.core.model.ports.HeardSongSource
import dev.tomasflopes.musicplayer.core.model.ports.SoundVectorSource
import dev.tomasflopes.musicplayer.core.model.sound.SoundSpace
import dev.tomasflopes.musicplayer.core.taste.config.DiscoverConfig
import dev.tomasflopes.musicplayer.core.taste.score.ArtistScore
import dev.tomasflopes.musicplayer.core.taste.score.FakePlayEventSource
import dev.tomasflopes.musicplayer.core.taste.score.SongScore
import dev.tomasflopes.musicplayer.core.taste.score.completedPlay
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit
import kotlin.coroutines.EmptyCoroutineContext

@OptIn(ExperimentalCoroutinesApi::class)
class DiscoverProviderTest : DynamicListProviderContract() {
    private class FakeHeard(
        initial: Set<Long> = emptySet(),
    ) : HeardSongSource {
        val ids = MutableStateFlow(initial.mapTo(HashSet()) { SongId(it) }.toSet())

        override fun observeHeardIds(): Flow<Set<SongId>> = ids
    }

    private fun soloists(count: Int): List<Song> =
        (1..count).map { song(it.toLong(), 0).copy(artistId = ArtistId(it.toLong())) }

    private fun providerOf(
        library: List<Song> = soloists(5),
        heard: FakeHeard = FakeHeard(),
        artists: List<ArtistScore> = emptyList(),
        clock: MutableClock = MutableClock(),
    ) = DiscoverProvider(
        FakeSongReader(library),
        heard,
        FakeScoreBoard(emptyList(), artists),
        DiscoverPolicy(DiscoverConfig()),
        daily(clock),
        computeOn = EmptyCoroutineContext,
    )

    private fun daily(clock: MutableClock = MutableClock()) = DailySeed(DiscoverProvider.ID, clock, { ZoneOffset.UTC })

    private suspend fun DynamicListProvider.ids() = songs().first().map { it.id.value }

    override fun provider(): DynamicListProvider = providerOf()

    @Test
    fun `identity on Home, next to Top 100`() {
        val provider = providerOf()

        assertEquals("discover", provider.id)
        assertEquals("Discover", provider.title)
        assertEquals(20, provider.order)
        assertEquals(PlaySource.DISCOVER, provider.playSource)
        assertTrue(provider.showWhenEmpty)
    }

    @Test
    fun `only songs not heard yet are listed`() =
        runTest {
            val provider = providerOf(heard = FakeHeard(setOf(1, 2)))

            assertEquals(listOf(3L, 4L, 5L), provider.ids().sorted())
        }

    @Test
    fun `a song leaves the list as soon as it is heard`() =
        runTest {
            val heard = FakeHeard()
            val provider = providerOf(heard = heard)
            val first = provider.ids()

            heard.ids.value = setOf(SongId(first.first()))

            assertEquals(first.drop(1), provider.ids())
        }

    private fun skip(
        song: Long,
        at: Long,
    ) = completedPlay(song, at).copy(listenedMs = 2_000, endedBy = EndedBy.SKIPPED)

    private fun providerOverLog(vararg rows: PlayEvent) =
        DiscoverProvider(
            FakeSongReader(soloists(3)),
            HeardSongs(FakePlayEventSource(rows.toList()), HeardRule(), EmptyCoroutineContext),
            FakeScoreBoard(emptyList()),
            DiscoverPolicy(DiscoverConfig()),
            daily(),
        )

    @Test
    fun `one accidental skip keeps the song in`() =
        runTest {
            assertEquals(listOf(1L, 2L, 3L), providerOverLog(skip(1, 1_000)).ids().sorted())
        }

    @Test
    fun `two separate skips take the song out`() =
        runTest {
            assertEquals(listOf(2L, 3L), providerOverLog(skip(1, 1_000), skip(1, 500_000)).ids().sorted())
        }

    @Test
    fun `a liked artist leads the list`() =
        runTest {
            val artists = listOf(ArtistScore(ArtistId(4), score = 20.0, lastSignalAtEpochMs = 1))

            assertEquals(4L, providerOf(artists = artists).ids().first())
        }

    private fun at(time: String) = MutableClock(Instant.parse(time))

    @Test
    fun `a restart on the same day gives the same list`() =
        runTest {
            val library = soloists(100)

            val morning = providerOf(library, clock = at("2026-12-30T07:00:00Z")).ids()
            val evening = providerOf(library, clock = at("2026-12-30T22:00:00Z")).ids()

            assertEquals(morning, evening)
        }

    @Test
    fun `neighbouring days give clearly different lists`() =
        runTest {
            val library = soloists(100)
            val clock = MutableClock()
            val provider = providerOf(library, clock = clock)
            val lists =
                (0..6).map { day ->
                    clock.now = Instant.parse("2026-12-20T12:00:00Z").plus(day.toLong(), ChronoUnit.DAYS)
                    provider.ids()
                }

            lists.zipWithNext { today, tomorrow ->
                // 50 of 100 equal candidates: chance alone shares about 25, and about 5 of the first 10.
                assertTrue(today.toSet().intersect(tomorrow.toSet()).size < 35)
                assertTrue(
                    today
                        .take(10)
                        .toSet()
                        .intersect(tomorrow.take(10).toSet())
                        .size < 5,
                )
            }
        }

    @Test
    fun `midnight does not reshuffle a list that is being collected`() =
        runTest {
            val heard = FakeHeard()
            val clock = at("2026-12-30T23:59:00Z")
            val provider = providerOf(soloists(100), heard, clock = clock)
            val seen = mutableListOf<List<Long>>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                provider.songs().collect { songs -> seen += songs.map { it.id.value } }
            }
            val before = seen.single()

            clock.now = Instant.parse("2026-12-31T00:01:00Z")
            assertEquals(1, seen.size)
            assertEquals(before, provider.ids())

            heard.ids.value = setOf(SongId(before.first()))
            assertEquals(before.drop(1), seen.last().dropLast(1))
        }

    @Test
    fun `the sound-aware rule lifts an unscored song that sounds like a liked one`() =
        runTest {
            val liked = song(900, 0).copy(artistId = ArtistId(900))
            val library = soloists(3) + liked
            val space = SoundSpace(longArrayOf(1, 2, 3, 900), 1, floatArrayOf(90f, 0.5f, 60f, 0f))
            val vectors =
                object : SoundVectorSource {
                    override suspend fun space(): SoundSpace = space
                }
            val provider =
                DiscoverProvider(
                    FakeSongReader(library),
                    FakeHeard(setOf(900)),
                    FakeScoreBoard(listOf(SongScore(SongId(900), 5.0, 1L))),
                    SoundAwareDiscoverPolicy(DiscoverConfig(explorationShare = 0.0)),
                    daily(),
                    vectors = vectors,
                )

            assertEquals(2L, provider.ids().first())
        }

    @Test
    fun `without a sound space the sound-aware rule gives the artist-only list`() =
        runTest {
            val config = DiscoverConfig()
            val sound = providerWith(SoundAwareDiscoverPolicy(config))
            val old = providerWith(DiscoverPolicy(config))

            assertEquals(old.ids(), sound.ids())
        }

    private fun providerWith(rule: DiscoverRule) =
        DiscoverProvider(FakeSongReader(soloists(60)), FakeHeard(), FakeScoreBoard(emptyList()), rule, daily())

    @Test
    fun `an empty library gives an empty list`() =
        runTest {
            assertEquals(emptyList<Long>(), providerOf(library = emptyList()).ids())
        }
}
