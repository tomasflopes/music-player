package dev.tomasflopes.musicplayer.helper

import dev.tomasflopes.musicplayer.core.model.ArtistId
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.SongRef
import dev.tomasflopes.musicplayer.core.model.log.EndedBy
import dev.tomasflopes.musicplayer.core.model.log.PlayEvent
import dev.tomasflopes.musicplayer.core.model.log.PlaySource
import dev.tomasflopes.musicplayer.core.model.log.StartedBy
import dev.tomasflopes.musicplayer.core.model.mixes.Mix
import dev.tomasflopes.musicplayer.core.model.mixes.MixId
import dev.tomasflopes.musicplayer.core.model.mixes.MixReader
import dev.tomasflopes.musicplayer.core.model.ports.PlayEventSource
import dev.tomasflopes.musicplayer.core.taste.helper.HelperChoice
import dev.tomasflopes.musicplayer.core.taste.helper.HelperChoices
import dev.tomasflopes.musicplayer.core.taste.helper.HelperConfig
import dev.tomasflopes.musicplayer.core.taste.helper.HelperDecision
import dev.tomasflopes.musicplayer.core.taste.helper.InMemoryHelperCloses
import dev.tomasflopes.musicplayer.core.taste.helper.LocalDay
import dev.tomasflopes.musicplayer.fakes.FakeDynamicListProvider
import dev.tomasflopes.musicplayer.fakes.FakePlaybackController
import dev.tomasflopes.musicplayer.fakes.FakeSongReader
import dev.tomasflopes.musicplayer.fakes.testSong
import dev.tomasflopes.musicplayer.playback.PlaybackState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

private const val NOW = 1_800_000_000_000L

@OptIn(ExperimentalCoroutinesApi::class)
class LookingForViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val playback = FakePlaybackController()
    private val log = MutableStateFlow(emptyList<PlayEvent>())
    private val askedSince = mutableListOf<Long>()
    private val closes = InMemoryHelperCloses()
    private val clock = Clock.fixed(Instant.ofEpochMilli(NOW), ZoneOffset.UTC)
    private val today = LocalDay(clock) { ZoneOffset.UTC }
    private val started = mutableListOf<MixId>()
    private val songs = FakeSongReader(refs = listOf(SongRef(SongId(1), ArtistId(1))), songs = listOf(testSong(1)))
    private val discover =
        FakeDynamicListProvider(
            "discover",
            title = "Discover",
            playSource = PlaySource.DISCOVER,
            songs = listOf(testSong(1)),
        )
    private val mixes =
        object : MixReader {
            val all = listOf(Mix(MixId(7), "Night drive", emptyList(), 0, 0))

            override fun observeMixes() = flowOf(all)

            override suspend fun mix(id: MixId) = all.firstOrNull { it.id == id }

            override fun observeMix(id: MixId) = flowOf(all.firstOrNull { it.id == id })
        }
    private val events =
        object : PlayEventSource {
            override fun observeSince(sinceEpochMs: Long) =
                log.map { rows -> rows.filter { it.startedAtEpochMs >= sinceEpochMs } }.also {
                    askedSince +=
                        sinceEpochMs
                }
        }

    @BeforeEach
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterEach
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(): LookingForViewModel {
        playback.playbackState.value = playing(1)
        val providers = setOf(discover)
        return LookingForViewModel(
            playback,
            events,
            closes,
            FindHelperChoices(mixes, { emptyList() }, providers, songs, HelperChoices()),
            StartHelperChoice({ started += it }, providers, songs, playback),
            HelperDecision(),
            HelperConfig(),
            today,
            clock,
            dispatcher,
        )
    }

    private fun playing(
        song: Long,
        epoch: Int = 1,
        isPlaying: Boolean = true,
    ) = PlaybackState(current = testSong(song), isPlaying = isPlaying, epoch = epoch, source = PlaySource.SONGS)

    private fun skip(at: Long) =
        PlayEvent(
            SongId(at),
            NOW - 20_000 + at,
            2_000,
            200_000,
            EndedBy.SKIPPED,
            PlaySource.SONGS,
            StartedBy.NAV,
            false,
        )

    private fun TestScope.skipThrice(from: Long = 0) {
        repeat(3) { log.value += skip(from + it * 3_000) }
        runCurrent()
    }

    private val all =
        listOf(
            HelperChoice.OfMix(MixId(7), "Night drive"),
            HelperChoice.OfList("discover", "Discover"),
            HelperChoice.ShuffleAll,
        )

    @Test
    fun `three quick skips show the choices, reading only the last minutes`() =
        runTest(dispatcher) {
            val viewModel = viewModel()

            skipThrice()

            assertEquals(all, viewModel.choices.value)
            assertEquals(listOf(NOW - HelperConfig().lookBackMs), askedSince)
        }

    @Test
    fun `a choice starts it and takes the card away`() =
        runTest(dispatcher) {
            val viewModel = viewModel()
            skipThrice()

            viewModel.choose(all.first())
            runCurrent()

            assertEquals(listOf(MixId(7)), started)
            assertEquals(emptyList<HelperChoice>(), viewModel.choices.value)
        }

    @Test
    fun `a list starts as from Home`() =
        runTest(dispatcher) {
            val viewModel = viewModel()
            skipThrice()

            viewModel.choose(all[1])
            runCurrent()

            val request = playback.requests.single()
            assertEquals(PlaySource.DISCOVER, request.source)
            assertEquals(false, request.picked)
        }

    @Test
    fun `closing hides it for this burst and is counted`() =
        runTest(dispatcher) {
            val viewModel = viewModel()
            skipThrice()

            viewModel.close()
            log.value += skip(9_000)
            runCurrent()

            assertEquals(emptyList<HelperChoice>(), viewModel.choices.value)
            assertEquals(1, closes.closesOn(today.epochDay()))
        }

    @Test
    fun `after two closes today it stays away`() =
        runTest(dispatcher) {
            repeat(2) { closes.addClose(today.epochDay()) }
            val viewModel = viewModel()

            skipThrice()

            assertEquals(emptyList<HelperChoice>(), viewModel.choices.value)
        }

    @Test
    fun `it goes after one song has played 30 seconds, pauses not counted`() =
        runTest(dispatcher) {
            val viewModel = viewModel()
            skipThrice()

            advanceTimeBy(20_000)
            runCurrent()
            playback.playbackState.value = playing(1, isPlaying = false)
            advanceTimeBy(60_000)
            playback.playbackState.value = playing(1)
            advanceTimeBy(9_000)
            assertEquals(all, viewModel.choices.value)
            advanceTimeBy(1_001)

            assertEquals(emptyList<HelperChoice>(), viewModel.choices.value)
        }

    @Test
    fun `another song starts the 30 seconds again`() =
        runTest(dispatcher) {
            val viewModel = viewModel()
            skipThrice()

            advanceTimeBy(20_000)
            playback.playbackState.value = playing(2)
            advanceTimeBy(20_000)

            assertEquals(all, viewModel.choices.value)
        }

    @Test
    fun `a new queue takes it away`() =
        runTest(dispatcher) {
            val viewModel = viewModel()
            skipThrice()

            playback.playbackState.value = playing(5, epoch = 2)
            runCurrent()

            assertEquals(emptyList<HelperChoice>(), viewModel.choices.value)
        }
}
