package dev.tomasflopes.musicplayer.ui.home

import dev.tomasflopes.musicplayer.core.model.log.PlaySource
import dev.tomasflopes.musicplayer.core.model.ref
import dev.tomasflopes.musicplayer.core.taste.lists.RecentlyAddedProvider
import dev.tomasflopes.musicplayer.fakes.FakeDynamicListProvider
import dev.tomasflopes.musicplayer.fakes.FakePlaybackController
import dev.tomasflopes.musicplayer.fakes.FakeSettingsRepository
import dev.tomasflopes.musicplayer.fakes.MainDispatcherExtension
import dev.tomasflopes.musicplayer.fakes.testSong
import dev.tomasflopes.musicplayer.playback.PlayRequest
import dev.tomasflopes.musicplayer.ui.home.dynamiclist.DynamicListViewModel
import dev.tomasflopes.musicplayer.ui.home.sections.JustAddedViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit

@OptIn(ExperimentalCoroutinesApi::class)
@ExtendWith(MainDispatcherExtension::class)
class JustAddedViewModelTest {
    private val songs = (1L..25L).map { testSong(it) }
    private val provider =
        FakeDynamicListProvider(id = RecentlyAddedProvider.ID, playSource = PlaySource.RECENTLY_ADDED, songs = songs)
    private val playback = FakePlaybackController()
    private val clock = Clock.fixed(Instant.parse("2027-01-10T12:00:00Z"), ZoneOffset.UTC)

    @Test
    fun `shows three and starts the whole list at the tapped song`() =
        runTest {
            val viewModel = JustAddedViewModel(setOf(provider), FakeSettingsRepository(), playback, clock)
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.state.collect {} }

            viewModel.playFrom(3)

            assertEquals(
                3,
                viewModel.state.value
                    ?.shown
                    ?.size,
            )
            assertEquals(20, viewModel.state.value?.days)
            assertEquals(
                PlayRequest(songs.map { it.ref }, 3, shuffle = false, PlaySource.RECENTLY_ADDED, picked = true),
                playback.requests.single(),
            )
        }

    @Test
    fun `the button asks what Shuffle on the list's own screen asks`() =
        runTest {
            val settings = FakeSettingsRepository()
            val home = JustAddedViewModel(setOf(provider), settings, playback, clock)
            val screen = DynamicListViewModel(playback, setOf(provider))
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { home.state.collect {} }
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { screen.state.collect {} }
            screen.open(RecentlyAddedProvider.ID)

            home.shuffleAll()
            screen.onShuffle()

            assertEquals(playback.requests[1], playback.requests[0])
        }

    @Test
    fun `a song's age is today, yesterday or a number of days`() {
        val viewModel = JustAddedViewModel(setOf(provider), FakeSettingsRepository(), playback, clock)
        val aged = { days: Long ->
            testSong(1).copy(dateAddedEpochSec = clock.instant().minus(days, ChronoUnit.DAYS).epochSecond)
        }

        assertEquals(listOf("Today", "Yesterday", "5 days"), listOf(0L, 1L, 5L).map { viewModel.ageOf(aged(it)) })
    }
}
