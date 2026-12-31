package dev.tomasflopes.musicplayer.ui.player

import app.cash.turbine.test
import dev.tomasflopes.musicplayer.fakes.FakePlaybackController
import dev.tomasflopes.musicplayer.fakes.MainDispatcherExtension
import dev.tomasflopes.musicplayer.fakes.testSong
import dev.tomasflopes.musicplayer.playback.PlaybackPosition
import dev.tomasflopes.musicplayer.playback.PlaybackState
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith

@ExtendWith(MainDispatcherExtension::class)
class MiniPlayerViewModelTest {
    private val playback = FakePlaybackController()

    @Test
    fun `the mini-player is hidden while nothing is loaded`() =
        runTest {
            MiniPlayerViewModel(playback).visible.test {
                assertEquals(false, awaitItem())
            }
        }

    @Test
    fun `the mini-player shows once a song is loaded and hides when it is cleared`() =
        runTest {
            MiniPlayerViewModel(playback).visible.test {
                assertEquals(false, awaitItem())

                playback.playbackState.value = PlaybackState(current = testSong(1))
                assertEquals(true, awaitItem())

                playback.playbackState.value = PlaybackState()
                assertEquals(false, awaitItem())
            }
        }

    @Test
    fun `the mini-player does not re-emit while the same song plays on`() =
        runTest {
            playback.playbackState.value = PlaybackState(current = testSong(1))

            MiniPlayerViewModel(playback).visible.test {
                assertEquals(true, awaitItem())

                playback.playbackPosition.value = PlaybackPosition(positionMs = 1_000, durationMs = 1_000)
                expectNoEvents()
            }
        }

    @Test
    fun `the transport buttons reach the player`() {
        val viewModel = MiniPlayerViewModel(playback)

        viewModel.togglePlayPause()
        viewModel.next()
        viewModel.previous()

        assertEquals(1, playback.togglePlayPauseCalls)
        assertEquals(1, playback.nextCalls)
        assertEquals(1, playback.previousCalls)
    }
}
