package dev.tomasflopes.musicplayer.steer

import dev.tomasflopes.musicplayer.core.taste.steer.SteerAction
import dev.tomasflopes.musicplayer.fakes.MainDispatcherExtension
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith

@ExtendWith(MainDispatcherExtension::class)
class SteerViewModelTest {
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
