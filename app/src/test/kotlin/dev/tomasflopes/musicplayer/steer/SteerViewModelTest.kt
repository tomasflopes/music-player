package dev.tomasflopes.musicplayer.steer

import dev.tomasflopes.musicplayer.core.taste.steer.SteerAction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SteerViewModelTest {
    @BeforeEach
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterEach
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `a second tap is ignored while the first is being applied`() {
        val f = SteerFixture()
        f.batch = f.songs(2L..21L)
        val viewModel = SteerViewModel(f.steerQueue)

        viewModel.steer(SteerAction.CALMER)
        viewModel.steer(SteerAction.HARDER)

        assertEquals(1, f.playback.steered.size)
        f.applySteer()

        viewModel.steer(SteerAction.HARDER)

        assertEquals(2, f.playback.steered.size)
        f.applySteer()
    }
}
