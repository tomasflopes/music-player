package dev.tomasflopes.musicplayer.ui.lanes

import dev.tomasflopes.musicplayer.core.analysis.ActiveProfilerVersion
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.queue.LaneDay
import dev.tomasflopes.musicplayer.core.model.queue.RefillSeed
import dev.tomasflopes.musicplayer.core.model.sound.SoundSpace
import dev.tomasflopes.musicplayer.core.taste.config.MixConfig
import dev.tomasflopes.musicplayer.core.taste.config.TasteConfig
import dev.tomasflopes.musicplayer.core.taste.lanes.LaneScoreBoard
import dev.tomasflopes.musicplayer.core.taste.lists.listDay
import dev.tomasflopes.musicplayer.core.taste.mix.MixEngine
import dev.tomasflopes.musicplayer.fakes.FakePlayEventSource
import dev.tomasflopes.musicplayer.fakes.FakePlaybackController
import dev.tomasflopes.musicplayer.fakes.FakeShortMessages
import dev.tomasflopes.musicplayer.fakes.FakeSongReader
import dev.tomasflopes.musicplayer.fakes.MainDispatcherExtension
import dev.tomasflopes.musicplayer.fakes.testSong
import dev.tomasflopes.musicplayer.lanes.StartLane
import dev.tomasflopes.musicplayer.lanes.laneConfig
import dev.tomasflopes.musicplayer.lanes.testLanes
import dev.tomasflopes.musicplayer.refill.refillLibrary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.random.Random

@ExtendWith(MainDispatcherExtension::class)
class LanesViewModelTest {
    private val songs: List<Song> =
        (1L..60L).map { testSong(it, artistId = it, artistName = "Artist $it", hasCover = true) }

    private val space =
        SoundSpace(
            LongArray(60) { it + 1L },
            7,
            FloatArray(60 * 7) { if (it % 7 == 0) laneConfig.lanes[it / 70].centre[0].toFloat() else 0f },
            FloatArray(60) {
                laneConfig.lanes[it / 10]
                    .centre
                    .last()
                    .toFloat()
            },
        )

    private class MovableClock(
        var now: Instant,
    ) : Clock() {
        override fun instant() = now

        override fun getZone(): ZoneId = ZoneOffset.UTC

        override fun withZone(zone: ZoneId) = this
    }

    private val clock = MovableClock(Instant.parse("2026-11-20T12:00:00Z"))
    private val today =
        clock.now
            .atZone(ZoneId.systemDefault())
            .toLocalDate()
            .toEpochDay()
    private val playback = FakePlaybackController()

    private fun viewModel(active: Int = 1): LanesViewModel {
        val lanes = testLanes(version = active, songs = songs, space = space)
        val version =
            object : ActiveProfilerVersion {
                override suspend fun current() = active

                override fun observe() = flowOf(active)
            }
        val start =
            StartLane(
                lanes,
                refillLibrary(songs),
                LaneScoreBoard(FakePlayEventSource(), TasteConfig(), MixConfig()),
                MixEngine(),
                MixConfig(),
                playback,
                FakeShortMessages(),
            )
        return LanesViewModel(lanes, start, FakeSongReader(songs = songs), version, laneConfig, clock)
    }

    @Test
    fun `all six cards in the day's order with name, two artists and a cover`() =
        runTest {
            val cards = viewModel().items.first { it.isNotEmpty() }

            val shown = order(today)
            assertEquals(6, cards.size)
            assertEquals(shown.map { it.name }, cards.map { it.name })
            assertEquals(shown.map { LaneDay(it.id, today) }, cards.map { it.day })
            val lanes = testLanes(songs = songs, space = space)
            for (card in cards) {
                val seeds = lanes.seeds(card.day)
                assertEquals("${seeds[0].tagArtistName}, ${seeds[1].tagArtistName}", card.artists)
                assertEquals(seeds[0], card.cover)
            }
        }

    @Test
    fun `the first card differs from day to day`() {
        val firsts = (today until today + 30).map { order(it).first() }

        assertTrue(firsts.toSet().size > 3)
    }

    private fun order(epochDay: Long) =
        laneConfig.lanes.shuffled(
            Random(listDay("lanes", LocalDate.ofEpochDay(epochDay), ZoneId.systemDefault()).seed),
        )

    @Test
    fun `another profiler version shows nothing`() =
        runTest {
            assertEquals(emptyList<LaneItem>(), viewModel(active = 2).items.value)
        }

    @Test
    fun `the day is held past midnight and a tap plays the card's day`() =
        runTest {
            val viewModel = viewModel()
            val card = viewModel.items.first { it.isNotEmpty() }.first()

            clock.now = clock.now.plusSeconds(86_400)
            viewModel.start(card.day)
            withContext(Dispatchers.Default) { withTimeout(5_000) { while (playback.requests.isEmpty()) delay(10) } }

            assertEquals(
                today,
                viewModel.items.value
                    .first()
                    .day.epochDay,
            )
            assertEquals(
                RefillSeed.Lane(card.day),
                playback.requests.single().seed,
            )
        }
}
