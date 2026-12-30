package dev.tomasflopes.musicplayer.ui.stats

import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.log.EndedBy
import dev.tomasflopes.musicplayer.core.model.log.PlayEvent
import dev.tomasflopes.musicplayer.core.model.log.PlaySource
import dev.tomasflopes.musicplayer.core.model.log.StartedBy
import dev.tomasflopes.musicplayer.core.model.ports.PlayHistoryReader
import dev.tomasflopes.musicplayer.core.model.stats.ContractSong
import dev.tomasflopes.musicplayer.core.model.stats.InMemoryListeningAggregates
import dev.tomasflopes.musicplayer.core.model.stats.ListeningAggregatesContract.countedPlay
import dev.tomasflopes.musicplayer.core.taste.config.StatsConfig
import dev.tomasflopes.musicplayer.core.taste.config.TasteConfig
import dev.tomasflopes.musicplayer.core.taste.stats.ComebackArtist
import dev.tomasflopes.musicplayer.core.taste.stats.MostSkipped
import dev.tomasflopes.musicplayer.core.taste.stats.PeriodCalendar
import dev.tomasflopes.musicplayer.core.taste.stats.PeriodStatsSource
import dev.tomasflopes.musicplayer.core.taste.stats.StatsComputer
import dev.tomasflopes.musicplayer.core.taste.stats.StatsPeriod
import dev.tomasflopes.musicplayer.fakes.FakeAlbumReader
import dev.tomasflopes.musicplayer.fakes.FakeArtistReader
import dev.tomasflopes.musicplayer.fakes.FakePlaybackController
import dev.tomasflopes.musicplayer.fakes.FakeSongReader
import dev.tomasflopes.musicplayer.fakes.testSong
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.Clock
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId

/** "Play your top songs" (ADR 0169). */
class PlayTopSongsTest {
    private val utc = ZoneId.of("UTC")
    private val november = StatsPeriod.Month(YearMonth.of(2026, 11))
    private val playback = FakePlaybackController()

    private object NoHistory : PlayHistoryReader {
        override fun observeRecent(limit: Int) = flowOf(emptyList<PlayEvent>())

        override fun observeCount() = flowOf(0)
    }

    /** Song n is played 61 - n times, so song 1 is the best; [library] are the ids still there. */
    private suspend fun play(
        library: List<Long>,
        from: Long? = null,
    ) {
        val songs = (1L..60L).map { ContractSong(it, 10, 100) }
        val at = Instant.parse("2026-11-05T10:00:00Z").toEpochMilli()
        val rows =
            (1L..60L).flatMap { id ->
                List((61 - id).toInt()) { n ->
                    PlayEvent(
                        SongId(id),
                        at + n,
                        200_000,
                        200_000,
                        EndedBy.COMPLETED,
                        PlaySource.SHUFFLE_ALL,
                        StartedBy.AUTO,
                        true,
                    )
                }
            }
        val aggregates = InMemoryListeningAggregates(songs, rows, countedPlay)
        val config = StatsConfig()
        val source =
            PeriodStatsSource(
                StatsComputer(aggregates, utc, config, MostSkipped(TasteConfig(), config), ComebackArtist(config)),
                NoHistory,
                aggregates,
                PeriodCalendar(utc),
                Clock.fixed(Instant.parse("2026-12-30T10:00:00Z"), utc),
                config,
                UnconfinedTestDispatcher(),
            )
        val resolver =
            WrappedDataResolver(
                FakeSongReader(songs = library.map { testSong(it) }),
                FakeArtistReader(emptyList()),
                FakeAlbumReader(emptyList()),
            )
        playback.playTopSongs(november, source, resolver, from?.let(::SongId))
    }

    private fun queued() =
        playback.requests
            .single()
            .songs
            .map { it.songId.value }

    @Test
    fun `the fifty best, in order, under the stats source`() =
        runTest {
            play((1L..60L).toList())

            val request = playback.requests.single()
            assertEquals((1L..50L).toList(), queued())
            assertEquals(0, request.startIndex)
            assertEquals(false, request.shuffle)
            assertEquals(false, request.picked)
            assertEquals(PlaySource.STATS, request.source)
            assertEquals("stats", request.source.wire)
        }

    @Test
    fun `a song no longer in the library is left out`() =
        runTest {
            play((1L..60L).filter { it != 2L })

            assertEquals(listOf(1L, 3L, 4L), queued().take(3))
            assertEquals(49, queued().size)
        }

    @Test
    fun `a tapped row starts there`() =
        runTest {
            play((1L..60L).toList(), from = 3)

            assertEquals(2, playback.requests.single().startIndex)
            assertEquals(true, playback.requests.single().picked)
        }

    @Test
    fun `nothing in the library plays nothing`() =
        runTest {
            play(emptyList())

            assertEquals(0, playback.requests.size)
        }
}
