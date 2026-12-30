package dev.tomasflopes.musicplayer.ui.stats

import androidx.lifecycle.SavedStateHandle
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
import dev.tomasflopes.musicplayer.core.taste.stats.PeriodKind
import dev.tomasflopes.musicplayer.core.taste.stats.PeriodStatsSource
import dev.tomasflopes.musicplayer.core.taste.stats.StatsComputer
import dev.tomasflopes.musicplayer.core.taste.stats.StatsPeriod
import dev.tomasflopes.musicplayer.fakes.FakeAlbumReader
import dev.tomasflopes.musicplayer.fakes.FakeArtistReader
import dev.tomasflopes.musicplayer.fakes.FakePlaybackController
import dev.tomasflopes.musicplayer.fakes.FakeSongReader
import dev.tomasflopes.musicplayer.fakes.testAlbum
import dev.tomasflopes.musicplayer.fakes.testArtist
import dev.tomasflopes.musicplayer.fakes.testSong
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.Clock
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId

private class LogSize(
    val size: MutableStateFlow<Int> = MutableStateFlow(0),
) : PlayHistoryReader {
    override fun observeRecent(limit: Int): Flow<List<PlayEvent>> = flowOf(emptyList())

    override fun observeCount(): Flow<Int> = size
}

@OptIn(ExperimentalCoroutinesApi::class)
class StatsViewModelTest {
    private val utc = ZoneId.of("UTC")
    private val library = listOf(ContractSong(1, 10, 100))

    @BeforeEach
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterEach
    fun tearDown() = Dispatchers.resetMain()

    private fun play(iso: String) =
        PlayEvent(
            SongId(1),
            Instant.parse(iso).toEpochMilli(),
            200_000,
            200_000,
            EndedBy.COMPLETED,
            PlaySource.SHUFFLE_ALL,
            StartedBy.AUTO,
            true,
        )

    private fun viewModel(
        vararg plays: PlayEvent,
        saved: SavedStateHandle = SavedStateHandle(),
    ): StatsViewModel {
        val aggregates = InMemoryListeningAggregates(library, plays.toList(), countedPlay)
        val config = StatsConfig()
        val source =
            PeriodStatsSource(
                StatsComputer(aggregates, utc, config, MostSkipped(TasteConfig(), config), ComebackArtist(config)),
                LogSize(),
                aggregates,
                PeriodCalendar(utc),
                Clock.fixed(Instant.parse("2026-11-22T10:00:00Z"), utc),
                config,
                UnconfinedTestDispatcher(),
            )
        val resolver =
            WrappedDataResolver(
                FakeSongReader(songs = listOf(testSong(1))),
                FakeArtistReader(listOf(testArtist(10, "Ten"))),
                FakeAlbumReader(listOf(testAlbum(100, "Hundred", "Ten"))),
            )
        return StatsViewModel(saved, source, resolver, FakePlaybackController(), emptySet())
    }

    private fun <T> TestScope.subscribed(flow: StateFlow<T>): StateFlow<T> {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { flow.collect {} }
        return flow
    }

    private fun TestScope.shown(vm: StatsViewModel) = subscribed(vm.state).value as WrappedState.Ready

    @Test
    fun `the screen opens on the current month, still running`() =
        runTest {
            val vm = viewModel(play("2026-11-05T10:00:00Z"), play("2026-10-05T10:00:00Z"))

            assertEquals(StatsPeriod.Month(YearMonth.of(2026, 11)), vm.period.value)
            assertEquals(1, shown(vm).data.stats.totalPlays)
            assertTrue(shown(vm).data.running)
        }

    @Test
    fun `the period shown survives being saved`() =
        runTest {
            val saved = SavedStateHandle()
            viewModel(saved = saved).show(StatsPeriod.Year(2025))

            assertEquals(StatsPeriod.Year(2025), viewModel(saved = saved).period.value)
        }

    @Test
    fun `the periods run from the first play to the current one, newest first`() =
        runTest {
            val vm = viewModel(play("2026-09-15T10:00:00Z"))

            assertEquals(listOf("2026-11", "2026-10", "2026-09"), subscribed(vm.months).value.map { it.key })
            assertEquals(listOf("2026"), subscribed(vm.years).value.map { it.key })
        }

    @Test
    fun `an empty log has only the current period`() =
        runTest {
            val vm = viewModel()

            assertTrue(shown(vm).data.isEmpty)
            assertEquals(listOf("2026-11"), subscribed(vm.months).value.map { it.key })
        }

    @Test
    fun `month to year opens its year, and back the last month with data`() =
        runTest {
            val vm = viewModel(play("2025-03-15T10:00:00Z"))
            vm.show(StatsPeriod.Month(YearMonth.of(2025, 4)))

            vm.switchTo(PeriodKind.YEAR)
            assertEquals(StatsPeriod.Year(2025), vm.period.value)
            assertFalse(shown(vm).data.running)
            vm.switchTo(PeriodKind.MONTH)
            assertEquals(StatsPeriod.Month(YearMonth.of(2025, 3)), vm.period.value)

            vm.show(StatsPeriod.Year(2026))
            vm.switchTo(PeriodKind.MONTH)
            assertEquals(StatsPeriod.Month(YearMonth.of(2026, 11)), vm.period.value)
        }
}
