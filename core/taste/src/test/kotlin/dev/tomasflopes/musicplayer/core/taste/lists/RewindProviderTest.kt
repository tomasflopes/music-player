package dev.tomasflopes.musicplayer.core.taste.lists

import dev.tomasflopes.musicplayer.core.model.ArtistId
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.lists.DynamicListProvider
import dev.tomasflopes.musicplayer.core.model.log.EndedBy
import dev.tomasflopes.musicplayer.core.model.log.PlayEvent
import dev.tomasflopes.musicplayer.core.model.log.PlaySource
import dev.tomasflopes.musicplayer.core.model.log.StartedBy
import dev.tomasflopes.musicplayer.core.model.ports.PlaylistAddSource
import dev.tomasflopes.musicplayer.core.model.ports.SearchEventSource
import dev.tomasflopes.musicplayer.core.taste.score.FakePlayEventSource
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.ZoneOffset
import kotlin.coroutines.EmptyCoroutineContext

class RewindProviderTest : DynamicListProviderContract() {
    private val day = 86_400_000L
    private val now = 1_000 * day
    private val cutoff = now - 60 * day

    private fun soloists(count: Int): List<Song> =
        (1..count).map { song(it.toLong(), 0).copy(artistId = ArtistId(it.toLong())) }

    private fun lovedThen(
        song: Long,
        days: Long = 1,
    ) = PlayEvent(
        SongId(song),
        cutoff - days * day,
        200_000,
        200_000,
        EndedBy.COMPLETED,
        PlaySource.ALBUM,
        StartedBy.PICKED,
        false,
    )

    private fun providerOf(
        library: List<Song> = soloists(5),
        plays: List<PlayEvent> = listOf(lovedThen(1)),
        events: FakePlayEventSource = FakePlayEventSource(plays),
        clock: MutableClock = MutableClock(Instant.ofEpochMilli(now)),
    ) = RewindProvider(
        FakeSongReader(library),
        RewindLogs(
            events,
            PlaylistAddSource { flowOf(emptyList()) },
            SearchEventSource { flowOf(emptyList()) },
        ),
        RewindPolicy(),
        DailySeed(RewindProvider.ID, clock, { ZoneOffset.UTC }),
        EmptyCoroutineContext,
    )

    private suspend fun DynamicListProvider.ids() = songs().first().map { it.id.value }

    override fun provider(): DynamicListProvider = providerOf()

    @Test
    fun `identity on Home, after Discover`() {
        val provider = providerOf()

        assertEquals("rewind", provider.id)
        assertEquals("Rewind", provider.title)
        assertEquals(30, provider.order)
        assertEquals(PlaySource.REWIND, provider.playSource)
        assertFalse(provider.showWhenEmpty)
    }

    @Test
    fun `only songs loved before the quiet window are listed`() =
        runTest {
            val plays = listOf(lovedThen(1), lovedThen(2, days = 45))

            assertEquals(listOf(1L), providerOf(plays = plays).ids())
        }

    private fun skip(
        song: Long,
        at: Long,
    ) = lovedThen(song).copy(
        startedAtEpochMs = at,
        listenedMs = 2_000,
        endedBy = EndedBy.SKIPPED,
        startedBy = StartedBy.NAV,
    )

    @Test
    fun `a song heard in the quiet window is not listed`() =
        runTest {
            val heard = lovedThen(2).copy(startedAtEpochMs = cutoff + day)

            assertEquals(listOf(1L), providerOf(plays = listOf(lovedThen(1), lovedThen(2), heard)).ids())
        }

    @Test
    fun `a song leaves the list as soon as it is heard`() =
        runTest {
            val events = FakePlayEventSource((1L..5L).map { lovedThen(it) })
            val provider = providerOf(events = events)
            val first = provider.ids()

            events.append(lovedThen(first.first()).copy(startedAtEpochMs = cutoff + day))

            assertEquals(first.drop(1), provider.ids())
        }

    @Test
    fun `one accidental skip in the quiet window keeps the song in`() =
        runTest {
            val plays = listOf(lovedThen(1), skip(1, cutoff + day))

            assertEquals(listOf(1L), providerOf(plays = plays).ids())
        }

    @Test
    fun `two separate skips in the quiet window take the song out`() =
        runTest {
            val plays = listOf(lovedThen(1), skip(1, cutoff + day), skip(1, cutoff + 2 * day))

            assertEquals(emptyList<Long>(), providerOf(plays = plays).ids())
        }

    @Test
    fun `a burst that straddles the cutoff does not count`() =
        runTest {
            // Four quick skips, two on each side of the cutoff. Seen from the cutoff on alone, they would be no burst.
            val before = listOf(skip(3, cutoff - 4_000), skip(4, cutoff - 2_000))
            val burst = before + skip(1, cutoff) + skip(2, cutoff + 2_000)
            val later = skip(2, cutoff + day)
            val loved = listOf(lovedThen(1), lovedThen(2))
            val plays = loved + burst + later

            assertEquals(listOf(1L, 2L), providerOf(plays = plays).ids().sorted())
        }

    @Test
    fun `a heard play before the cutoff does not take the song out`() =
        runTest {
            val plays = listOf(lovedThen(1, days = 30), lovedThen(1), skip(1, cutoff + day))

            assertEquals(listOf(1L), providerOf(plays = plays).ids())
        }

    @Test
    fun `the log horizon comes from the start of the day`() =
        runTest {
            val events = FakePlayEventSource()

            providerOf(events = events, clock = MutableClock(Instant.ofEpochMilli(now + day - 1))).ids()

            assertEquals(listOf(cutoff - 240 * day), events.requestedSince)
        }

    @Test
    fun `the same day gives the same list after a restart and the next day another one`() =
        runTest {
            val library = soloists(100)
            val plays = (1L..100L).map { lovedThen(it) }
            val later = MutableClock(Instant.ofEpochMilli(now + day / 2))
            val nextDay = MutableClock(Instant.ofEpochMilli(now + day))

            val first = providerOf(library, plays).ids()

            assertEquals(first, providerOf(library, plays, clock = later).ids())
            assertNotEquals(first, providerOf(library, plays, clock = nextDay).ids())
        }

    @Test
    fun `the cutoff moves with the day, not while the list is held`() =
        runTest {
            val clock = MutableClock(Instant.ofEpochMilli(now))
            // Played just after today's cutoff: old enough only from tomorrow on.
            val justInside = lovedThen(1).copy(startedAtEpochMs = cutoff + 1)
            val provider = providerOf(plays = listOf(justInside), clock = clock)
            val hold = provider.hold()
            assertEquals(emptyList<Long>(), provider.ids())

            clock.now = Instant.ofEpochMilli(now + day)
            assertEquals(emptyList<Long>(), provider.ids())

            hold.close()
            assertEquals(listOf(1L), provider.ids())
        }

    @Test
    fun `an empty log gives an empty list`() =
        runTest {
            assertEquals(emptyList<Long>(), providerOf(plays = emptyList()).ids())
        }
}
