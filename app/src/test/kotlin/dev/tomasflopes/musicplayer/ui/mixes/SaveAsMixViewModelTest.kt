package dev.tomasflopes.musicplayer.ui.mixes

import dev.tomasflopes.musicplayer.core.model.ArtistId
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.log.PlaySource
import dev.tomasflopes.musicplayer.core.model.mixes.MixSeed
import dev.tomasflopes.musicplayer.core.model.mixes.MixSeedKind
import dev.tomasflopes.musicplayer.core.model.queue.LaneDay
import dev.tomasflopes.musicplayer.core.model.queue.RefillSeed
import dev.tomasflopes.musicplayer.core.taste.mix.QueueMixSeeds
import dev.tomasflopes.musicplayer.fakes.FakePlayEventSource
import dev.tomasflopes.musicplayer.fakes.FakePlaybackController
import dev.tomasflopes.musicplayer.fakes.FakeSongReader
import dev.tomasflopes.musicplayer.fakes.MainDispatcherExtension
import dev.tomasflopes.musicplayer.fakes.testSong
import dev.tomasflopes.musicplayer.lanes.testLanes
import dev.tomasflopes.musicplayer.playback.PlaybackState
import dev.tomasflopes.musicplayer.playback.QueueContent
import dev.tomasflopes.musicplayer.playback.RefillSignal
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

@ExtendWith(MainDispatcherExtension::class)
class SaveAsMixViewModelTest {
    private val library = (1L..4L).map { testSong(it) }
    private val playback = FakePlaybackController()

    private val emptyLog = FakePlayEventSource()

    private fun viewModel() =
        SaveAsMixViewModel(
            playback,
            FakeSongReader(songs = library),
            QueueMixSeeds(emptyLog, Clock.fixed(Instant.EPOCH, ZoneOffset.UTC)),
            testLanes(),
        )

    private fun playing(
        current: Song,
        source: PlaySource,
        played: List<Song> = emptyList(),
        seed: RefillSeed? = null,
    ) {
        playback.playbackState.value = PlaybackState(current = current, played = played)
        playback.queue = QueueContent(listOf(current.id), setOf(source))
        playback.steerable = seed?.let { RefillSignal(it, 0, emptyList(), emptyList<ArtistId>(), 0) }
    }

    private suspend fun seeds() = viewModel().seeds().map { it.refId }

    @Test
    fun `a radio gives the song it started from, then the current one`() =
        runTest {
            playing(library[2], PlaySource.RADIO, played = library.take(2), seed = RefillSeed.Song(3))

            assertEquals(listOf(1L, 3L), seeds())
        }

    @Test
    fun `a song chosen from Search names its own seed`() =
        runTest {
            playing(library[2], PlaySource.SEARCH, seed = RefillSeed.Song(2))

            assertEquals(listOf(2L, 3L), seeds())
        }

    @Test
    fun `an artist mix gives its artist as the only seed`() =
        runTest {
            playing(library[2], PlaySource.ARTIST_MIX, seed = RefillSeed.ArtistMix(9))

            assertEquals(listOf(MixSeed(MixSeedKind.ARTIST, 9)), viewModel().seeds())
        }

    @Test
    fun `a seed that left the library is left out`() =
        runTest {
            playing(library[2], PlaySource.SEARCH, seed = RefillSeed.Song(99))

            assertEquals(listOf(3L), seeds())
        }

    @Test
    fun `an album or a shuffle all queue has no seed of its own`() =
        runTest {
            listOf(PlaySource.ALBUM, PlaySource.SHUFFLE_ALL).forEach { source ->
                playing(library[1], source, played = library.take(1), seed = RefillSeed.Song(2))

                assertEquals(listOf(2L), seeds())
            }
        }

    @Test
    fun `nothing playing gives nothing and is not offered`() =
        runTest {
            val viewModel = viewModel()

            assertEquals(emptyList<SongId>(), viewModel.seeds())
            assertEquals(false, viewModel.offered.first())
        }

    @Test
    fun `it is offered for a queue`() =
        runTest {
            playing(library[0], PlaySource.ALBUM)

            assertEquals(true, viewModel().offered.first { it })
        }

    @Test
    fun `it is hidden while a mix plays, also on a song queued into it`() =
        runTest {
            playing(library[0], PlaySource.MIX, seed = RefillSeed.Mix(1))
            assertEquals(false, viewModel().offered.first())

            playing(library[0], PlaySource.QUEUE, seed = RefillSeed.Mix(1))
            assertEquals(false, viewModel().offered.first())
        }

    @Test
    fun `a lane gives the four seeds of its queue's day, and is offered`() =
        runTest {
            val day = LaneDay(1, 20_000)
            val lanes = testLanes()
            playing(library[0], PlaySource.LANE, seed = RefillSeed.Lane(day))

            assertEquals(lanes.seeds(day).map { it.id.value }, seeds())
            assertEquals(4, seeds().size)
            assertEquals(true, viewModel().offered.first { it })
        }
}
