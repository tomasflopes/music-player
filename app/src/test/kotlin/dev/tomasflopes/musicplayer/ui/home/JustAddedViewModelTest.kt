package dev.tomasflopes.musicplayer.ui.home

import dev.tomasflopes.musicplayer.core.model.log.PlaySource
import dev.tomasflopes.musicplayer.core.model.ref
import dev.tomasflopes.musicplayer.core.taste.lists.RecentlyAddedProvider
import dev.tomasflopes.musicplayer.fakes.FakeDynamicListProvider
import dev.tomasflopes.musicplayer.fakes.FakePlaybackController
import dev.tomasflopes.musicplayer.fakes.FakeSettingsRepository
import dev.tomasflopes.musicplayer.fakes.testSong
import dev.tomasflopes.musicplayer.playback.PlayRequest
import dev.tomasflopes.musicplayer.ui.home.dynamiclist.DynamicListViewModel
import dev.tomasflopes.musicplayer.ui.home.sections.JustAddedViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class JustAddedViewModelTest {
    private val songs = (1L..25L).map { testSong(it) }
    private val provider =
        FakeDynamicListProvider(id = RecentlyAddedProvider.ID, playSource = PlaySource.RECENTLY_ADDED, songs = songs)
    private val playback = FakePlaybackController()

    @BeforeEach
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterEach
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `shows twenty and starts the whole list at the tapped song`() =
        runTest {
            val viewModel = JustAddedViewModel(setOf(provider), FakeSettingsRepository(), playback)
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.state.collect {} }

            viewModel.playFrom(3)

            assertEquals(
                20,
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
            val home = JustAddedViewModel(setOf(provider), settings, playback)
            val screen = DynamicListViewModel(playback, setOf(provider), settings)
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { home.state.collect {} }
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { screen.state.collect {} }
            screen.open(RecentlyAddedProvider.ID)

            home.shuffleAll()
            screen.onShuffle()

            assertEquals(playback.requests[1], playback.requests[0])
        }
}
