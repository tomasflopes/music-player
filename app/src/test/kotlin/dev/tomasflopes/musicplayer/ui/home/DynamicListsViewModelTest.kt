package dev.tomasflopes.musicplayer.ui.home

import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.lists.DynamicListProvider
import dev.tomasflopes.musicplayer.core.model.log.EndedBy
import dev.tomasflopes.musicplayer.core.model.log.PlayEvent
import dev.tomasflopes.musicplayer.core.model.log.PlaySource
import dev.tomasflopes.musicplayer.core.model.log.StartedBy
import dev.tomasflopes.musicplayer.core.model.ports.HeardSongSource
import dev.tomasflopes.musicplayer.core.model.ports.PlayEventSource
import dev.tomasflopes.musicplayer.core.model.ports.PlaylistAddSource
import dev.tomasflopes.musicplayer.core.model.ports.SearchEventSource
import dev.tomasflopes.musicplayer.core.taste.lists.DailySeed
import dev.tomasflopes.musicplayer.core.taste.lists.DiscoverPolicy
import dev.tomasflopes.musicplayer.core.taste.lists.DiscoverProvider
import dev.tomasflopes.musicplayer.core.taste.lists.RewindLogs
import dev.tomasflopes.musicplayer.core.taste.lists.RewindPolicy
import dev.tomasflopes.musicplayer.core.taste.lists.RewindProvider
import dev.tomasflopes.musicplayer.core.taste.lists.TopHundredProvider
import dev.tomasflopes.musicplayer.core.taste.score.ArtistScore
import dev.tomasflopes.musicplayer.core.taste.score.ScoreBoard
import dev.tomasflopes.musicplayer.core.taste.score.SongScore
import dev.tomasflopes.musicplayer.fakes.FakeDynamicListProvider
import dev.tomasflopes.musicplayer.fakes.FakeSongReader
import dev.tomasflopes.musicplayer.fakes.testSong
import dev.tomasflopes.musicplayer.ui.home.sections.DynamicListCard
import dev.tomasflopes.musicplayer.ui.home.sections.DynamicListsViewModel
import dev.tomasflopes.musicplayer.ui.home.sections.ListTileLook
import dev.tomasflopes.musicplayer.ui.home.sections.PlainTileLook
import dev.tomasflopes.musicplayer.ui.home.sections.TopHundredTileLook
import dev.tomasflopes.musicplayer.ui.home.sections.lookFor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlin.coroutines.EmptyCoroutineContext

/** No artist has a score, so Discover is ordered by its random part only. */
private object NoScores : ScoreBoard {
    override fun observeRanked(): Flow<List<SongScore>> = flowOf(emptyList())

    override fun observeArtistRanked(): Flow<List<ArtistScore>> = flowOf(emptyList())
}

@OptIn(ExperimentalCoroutinesApi::class)
class DynamicListsViewModelTest {
    private val recentlyAdded =
        FakeDynamicListProvider(
            id = "recently_added",
            order = 0,
            title = "Recently added",
            playSource = PlaySource.RECENTLY_ADDED,
            songs = listOf(testSong(1), testSong(2)),
        )

    @BeforeEach
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterEach
    fun tearDown() = Dispatchers.resetMain()

    /** Keeps the screen's flow subscribed, as the screen does, so `value` follows the providers. */
    private fun TestScope.subscribed(cards: StateFlow<List<DynamicListCard>>): StateFlow<List<DynamicListCard>> {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { cards.collect {} }
        return cards
    }

    @Test
    fun `one card per provider with its title and song count`() =
        runTest {
            val cards = subscribed(DynamicListsViewModel(setOf(recentlyAdded)).cards)

            val expected = DynamicListCard("recently_added", "Recently added", 2, listOf(testSong(1), testSong(2)))
            assertEquals(listOf(expected), cards.value)
        }

    @Test
    fun `a second provider gets its own card, in order, with no change to Home`() =
        runTest {
            val discover = FakeDynamicListProvider(id = "discover", order = 5, title = "Discover")
            val rewind =
                FakeDynamicListProvider(id = "rewind", order = 1, title = "Rewind", songs = listOf(testSong(9)))

            val cards = subscribed(DynamicListsViewModel(setOf(discover, rewind, recentlyAdded)).cards)

            assertEquals(listOf("recently_added", "rewind", "discover"), cards.value.map { it.id })
        }

    @Test
    fun `Discover gets its card after Top 100, built from the real provider`() =
        runTest {
            val top100 = FakeDynamicListProvider(id = "top_100", order = 10, title = "Top 100")
            val library = FakeSongReader(songs = listOf(testSong(1, artistId = 1), testSong(2, artistId = 2)))
            val discover =
                DiscoverProvider(
                    library,
                    HeardSongSource {
                        flowOf(setOf(SongId(1)))
                    },
                    NoScores,
                    DiscoverPolicy(),
                    DailySeed(DiscoverProvider.ID, Clock.fixed(Instant.EPOCH, ZoneOffset.UTC)),
                    computeOn = EmptyCoroutineContext,
                )

            val cards = subscribed(DynamicListsViewModel(setOf(discover, top100, recentlyAdded)).cards)

            assertEquals(listOf("recently_added", "top_100", "discover"), cards.value.map { it.id })
            val expected = DynamicListCard("discover", "Discover", 1, listOf(testSong(2, artistId = 2)))
            assertEquals(expected, cards.value.last())
            assertEquals(PlaySource.DISCOVER, discover.playSource)
        }

    @Test
    fun `Rewind gets its card after Discover, built from the real provider`() =
        runTest {
            val day = 86_400_000L
            val now = 1_000 * day
            val lovedThen =
                PlayEvent(
                    SongId(1),
                    now - 61 * day,
                    200_000,
                    200_000,
                    EndedBy.COMPLETED,
                    PlaySource.ALBUM,
                    StartedBy.PICKED,
                    false,
                )
            val log =
                object : PlayEventSource {
                    override fun observeSince(sinceEpochMs: Long): Flow<List<PlayEvent>> = flowOf(listOf(lovedThen))
                }
            val library = FakeSongReader(songs = listOf(testSong(1, artistId = 1), testSong(2, artistId = 2)))
            val rewind =
                RewindProvider(
                    library,
                    RewindLogs(
                        log,
                        PlaylistAddSource { flowOf(emptyList()) },
                        SearchEventSource { flowOf(emptyList()) },
                    ),
                    RewindPolicy(),
                    Clock.fixed(Instant.ofEpochMilli(now), ZoneOffset.UTC).let { clock ->
                        DailySeed(RewindProvider.ID, clock) { ZoneOffset.UTC }
                    },
                    EmptyCoroutineContext,
                )
            val discover = FakeDynamicListProvider(id = "discover", order = 20, title = "Discover")
            val top100 = FakeDynamicListProvider(id = "top_100", order = 10, title = "Top 100")

            val cards = subscribed(DynamicListsViewModel(setOf(rewind, discover, top100, recentlyAdded)).cards)

            assertEquals(listOf("recently_added", "top_100", "discover", "rewind"), cards.value.map { it.id })
            assertEquals(DynamicListCard("rewind", "Rewind", 1, listOf(testSong(1, artistId = 1))), cards.value.last())
            assertEquals(PlaySource.REWIND, rewind.playSource)
        }

    @Test
    fun `an empty list still has a card, without a cover`() =
        runTest {
            val cards = subscribed(DynamicListsViewModel(setOf(FakeDynamicListProvider(id = "empty"))).cards)

            assertEquals(0, cards.value.single().songCount)
            assertEquals(emptyList<Song>(), cards.value.single().covers)
        }

    @Test
    fun `a list that hides when empty has a card only while it has songs, in its place`() =
        runTest {
            val rewind = FakeDynamicListProvider(id = "rewind", order = 30, showWhenEmpty = false)
            val discover = FakeDynamicListProvider(id = "discover", order = 20)
            val last = FakeDynamicListProvider(id = "last", order = 40)
            val cards = subscribed(DynamicListsViewModel(setOf(last, rewind, discover)).cards)

            assertEquals(listOf("discover", "last"), cards.value.map { it.id })

            rewind.list.value = listOf(testSong(1))
            assertEquals(listOf("discover", "rewind", "last"), cards.value.map { it.id })

            rewind.list.value = emptyList()
            assertEquals(listOf("discover", "last"), cards.value.map { it.id })
        }

    @Test
    fun `a card follows its list when the list changes`() =
        runTest {
            val cards = subscribed(DynamicListsViewModel(setOf(recentlyAdded)).cards)

            recentlyAdded.list.value = listOf(testSong(1), testSong(2), testSong(3))

            assertEquals(3, cards.value.single().songCount)
        }

    @Test
    fun `the tiles are there while their lists still load, without a hidden one`() {
        val loading =
            object : DynamicListProvider by FakeDynamicListProvider(id = "slow") {
                override val showWhenEmpty = true

                override fun songs(): Flow<List<Song>> = flow {}
            }
        val rewind = FakeDynamicListProvider(id = "rewind", showWhenEmpty = false)

        val cards = DynamicListsViewModel(setOf(loading, rewind)).cards

        assertEquals(listOf(DynamicListCard("slow", "slow", null, emptyList())), cards.value)
    }

    /** Takes a moment to answer every time it is asked, as a database does. */
    private fun slow(fake: FakeDynamicListProvider): DynamicListProvider =
        object : DynamicListProvider by fake {
            override fun songs(): Flow<List<Song>> = fake.songs().onStart { delay(100) }
        }

    /** The song counts seen by leaving Home for a minute and coming back, per card. */
    private fun TestScope.countsOnReturn(provider: FakeDynamicListProvider): List<List<Int?>> {
        val cards = DynamicListsViewModel(setOf(slow(provider))).cards
        val first = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { cards.collect {} }
        advanceTimeBy(1_000)
        first.cancel()
        advanceTimeBy(60_000)
        val seen = mutableListOf<List<Int?>>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            cards.collect { list -> seen += list.map { it.songCount } }
        }
        advanceTimeBy(1_000)
        return seen
    }

    @Test
    fun `coming back keeps the last cards, with no placeholder in between`() =
        runTest {
            val seen = countsOnReturn(FakeDynamicListProvider(id = "a", songs = listOf(testSong(1))))

            assertEquals(listOf(listOf<Int?>(1)), seen)
        }

    @Test
    fun `coming back never takes away a card that hides when empty`() =
        runTest {
            val rewind =
                FakeDynamicListProvider(id = "rewind", songs = listOf(testSong(1)), showWhenEmpty = false)

            assertEquals(listOf(listOf<Int?>(1)), countsOnReturn(rewind))
        }

    @Test
    fun `a list still loading does not hold back the others`() =
        runTest {
            val loading =
                object : DynamicListProvider by FakeDynamicListProvider(id = "slow", order = 1) {
                    override fun songs(): Flow<List<Song>> = flow {}
                }

            val cards = subscribed(DynamicListsViewModel(setOf(recentlyAdded, loading)).cards)

            assertEquals(listOf(2, null), cards.value.map { it.songCount })
        }

    @Test
    fun `a list with no look of its own gets the plain tile`() {
        val looks = setOf<ListTileLook>(TopHundredTileLook())

        assertTrue(lookFor("something_new", looks) is PlainTileLook)
        assertEquals(looks.single(), lookFor(TopHundredProvider.ID, looks))
    }

    @Test
    fun `no providers means no cards`() =
        runTest {
            val cards = subscribed(DynamicListsViewModel(emptySet()).cards)

            assertEquals(emptyList<DynamicListCard>(), cards.value)
        }
}
