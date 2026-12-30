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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Test
import kotlin.coroutines.EmptyCoroutineContext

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
        seed: Long = 1,
    ) = DiscoverProvider(
        FakeSongReader(library),
        heard,
        FakeScoreBoard(emptyList(), artists),
        DiscoverPolicy(DiscoverConfig()),
        seed,
    )

    private suspend fun DynamicListProvider.ids() = songs().first().map { it.id.value }

    override fun provider(): DynamicListProvider = providerOf()

    @Test
    fun `identity on Home, next to Top 100`() {
        val provider = providerOf()

        assertEquals("discover", provider.id)
        assertEquals("Discover", provider.title)
        assertEquals(20, provider.order)
        assertEquals(PlaySource.DISCOVER, provider.playSource)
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
            seed = 1,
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

    @Test
    fun `the same seed gives the same list and another seed another one`() =
        runTest {
            val library = soloists(100)

            assertEquals(providerOf(library, seed = 3).ids(), providerOf(library, seed = 3).ids())
            assertNotEquals(providerOf(library, seed = 3).ids(), providerOf(library, seed = 4).ids())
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
                    seed = 1,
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
        DiscoverProvider(FakeSongReader(soloists(60)), FakeHeard(), FakeScoreBoard(emptyList()), rule, seed = 9)

    @Test
    fun `an empty library gives an empty list`() =
        runTest {
            assertEquals(emptyList<Long>(), providerOf(library = emptyList()).ids())
        }
}
