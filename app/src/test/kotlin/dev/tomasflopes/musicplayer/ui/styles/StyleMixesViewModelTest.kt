package dev.tomasflopes.musicplayer.ui.styles

import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.queue.LaneDay
import dev.tomasflopes.musicplayer.core.model.queue.RefillSeed
import dev.tomasflopes.musicplayer.core.model.sound.SoundSpace
import dev.tomasflopes.musicplayer.core.model.styles.SongStyle
import dev.tomasflopes.musicplayer.core.model.styles.Style
import dev.tomasflopes.musicplayer.core.model.styles.Styles
import dev.tomasflopes.musicplayer.core.taste.config.MixConfig
import dev.tomasflopes.musicplayer.core.taste.config.TasteConfig
import dev.tomasflopes.musicplayer.core.taste.lanes.LaneScoreBoard
import dev.tomasflopes.musicplayer.core.taste.lanes.stylesOfDay
import dev.tomasflopes.musicplayer.core.taste.mix.MixEngine
import dev.tomasflopes.musicplayer.fakes.FakePlayEventSource
import dev.tomasflopes.musicplayer.fakes.FakePlaybackController
import dev.tomasflopes.musicplayer.fakes.FakeShortMessages
import dev.tomasflopes.musicplayer.fakes.FakeSongReader
import dev.tomasflopes.musicplayer.fakes.FakeStyleSource
import dev.tomasflopes.musicplayer.fakes.MainDispatcherExtension
import dev.tomasflopes.musicplayer.fakes.testSong
import dev.tomasflopes.musicplayer.lanes.StartLane
import dev.tomasflopes.musicplayer.lanes.testLanes
import dev.tomasflopes.musicplayer.refill.refillLibrary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

@ExtendWith(MainDispatcherExtension::class)
class StyleMixesViewModelTest {
    private val songs: List<Song> =
        (1L..80L).map { testSong(it, artistId = it, artistName = "Artist $it", hasCover = true) }

    private val space = SoundSpace(LongArray(80) { it + 1L }, 7, FloatArray(80 * 7), FloatArray(80))

    private val styled =
        Styles(
            (11..18).map { Style(it, "Style $it") },
            songs.mapIndexed { index, song -> SongStyle(song.id, 11 + index / 10, 1.0) },
        )

    private val clock = Clock.fixed(Instant.parse("2026-11-20T12:00:00Z"), ZoneOffset.UTC)
    private val today =
        clock
            .instant()
            .atZone(ZoneId.systemDefault())
            .toLocalDate()
            .toEpochDay()
    private val playback = FakePlaybackController()
    private val source = FakeStyleSource()

    private fun viewModel(): StyleMixesViewModel {
        val lanes = testLanes(songs = songs, space = space, styles = source)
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
        return StyleMixesViewModel(lanes, start, FakeSongReader(songs = songs), source, clock)
    }

    @Test
    fun `empty until styles are imported, then the day's styles with name, two artists and a tap plays one`() =
        runTest {
            val viewModel = viewModel()
            assertEquals(0, viewModel.items.value.size)

            source.state.value = styled
            val cards = viewModel.items.first { it.isNotEmpty() }

            val shown = stylesOfDay((11..18).toList(), today)
            assertEquals(shown.map { LaneDay(it, today) }, cards.map { it.day })
            assertEquals(shown.map { "Style $it" }, cards.map { it.name })
            val seeds = testLanes(songs = songs, space = space, styles = source).seeds(cards.first().day)
            assertEquals("${seeds[0].tagArtistName}, ${seeds[1].tagArtistName}", cards.first().artists)

            viewModel.start(cards.first().day)
            withContext(Dispatchers.Default) { withTimeout(5_000) { while (playback.requests.isEmpty()) delay(10) } }
            assertEquals(RefillSeed.Lane(cards.first().day), playback.requests.single().seed)
        }
}
