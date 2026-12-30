package dev.tomasflopes.musicplayer.ui.nowplaying

import app.cash.turbine.test
import dev.tomasflopes.musicplayer.core.model.undo.SingleUndoSlot
import dev.tomasflopes.musicplayer.fakes.FakePlaybackController
import dev.tomasflopes.musicplayer.fakes.testSong
import dev.tomasflopes.musicplayer.playback.PlaybackPosition
import dev.tomasflopes.musicplayer.playback.PlaybackState
import dev.tomasflopes.musicplayer.playback.queue.RepeatMode
import dev.tomasflopes.musicplayer.ui.components.UndoViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class NowPlayingViewModelTest {
    @BeforeEach
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterEach
    fun tearDown() = Dispatchers.resetMain()

    private val playback = FakePlaybackController()
    private val undo = SingleUndoSlot()
    private val viewModel = NowPlayingViewModel(playback, undo)

    @Test
    fun `the state is what the player reports`() {
        val reported =
            PlaybackState(
                current = testSong(1),
                isPlaying = true,
                shuffle = true,
                repeatMode = RepeatMode.ALL,
            )

        playback.playbackState.value = reported

        assertEquals(reported, viewModel.state.value)
    }

    @Test
    fun `the position is the player's own flow and moving it leaves the state alone`() =
        runTest {
            val before = viewModel.state.value

            viewModel.position.test {
                assertEquals(PlaybackPosition(), awaitItem())

                playback.playbackPosition.value = PlaybackPosition(positionMs = 40_000, durationMs = 180_000)

                assertEquals(PlaybackPosition(40_000, 180_000), awaitItem())
            }
            assertSame(before, viewModel.state.value)
        }

    @Test
    fun `seeking asks the player for that position`() {
        viewModel.seekTo(90_000)

        assertEquals(listOf(90_000L), playback.seeks)
    }

    @Test
    fun `the shuffle button turns shuffle on when it is off`() {
        playback.playbackState.value = PlaybackState(current = testSong(1), shuffle = false)

        viewModel.toggleShuffle()

        assertEquals(listOf(true), playback.shuffleCalls)
    }

    @Test
    fun `the shuffle button turns shuffle off when it is on`() {
        playback.playbackState.value = PlaybackState(current = testSong(1), shuffle = true)

        viewModel.toggleShuffle()

        assertEquals(listOf(false), playback.shuffleCalls)
    }

    @Test
    fun `the repeat button asks the player to cycle once per tap`() {
        viewModel.cycleRepeatMode()
        viewModel.cycleRepeatMode()

        assertEquals(2, playback.repeatCycles)
    }

    @Test
    fun `tapping the third upcoming song jumps to index 2`() {
        playback.playbackState.value = PlaybackState(current = testSong(1), upcoming = (2L..5L).map(::testSong))

        viewModel.jumpToUpcoming(2)

        assertEquals(listOf(2), playback.jumps)
    }

    @Test
    fun `the transport buttons reach the player`() {
        viewModel.togglePlayPause()
        viewModel.next()
        viewModel.previous()

        assertEquals(1, playback.togglePlayPauseCalls)
        assertEquals(1, playback.nextCalls)
        assertEquals(1, playback.previousCalls)
    }

    @Test
    fun `the queued songs are marked and the rest of the list is not`() {
        playback.playbackState.value =
            PlaybackState(current = testSong(1), upcoming = (2L..4L).map(::testSong), manualUpcoming = 1)

        val state = viewModel.state.value

        assertTrue(state.isManualUpcoming(0))
        assertFalse(state.isManualUpcoming(1))
    }

    @Test
    fun `the up next list follows the player when shuffle is toggled`() {
        val inOrder = (2L..4L).map(::testSong)
        playback.playbackState.value = PlaybackState(current = testSong(1), upcoming = inOrder, shuffle = false)

        playback.playbackState.value =
            PlaybackState(current = testSong(1), upcoming = inOrder.reversed(), shuffle = true)

        assertEquals(inOrder.reversed(), viewModel.state.value.upcoming)
        assertTrue(viewModel.state.value.shuffle)
    }

    @Test
    fun `jumping sends the place and the song, and does not change the queue`() {
        viewModel.jumpTo(4, testSong(7))

        assertEquals(listOf(4 to testSong(7).id), playback.queueJumps)
        assertTrue(playback.removals.isEmpty())
    }

    @Test
    fun `removing a song asks for that place and offers an undo`() {
        viewModel.remove(3, testSong(7))

        assertEquals(listOf(3 to testSong(7).id), playback.removals)
        assertEquals("Removed \"${testSong(7).title}\" from the queue", undo.pending.value?.message)
    }

    @Test
    fun `undo puts the removed entry back where it was`() =
        kotlinx.coroutines.runBlocking {
            viewModel.remove(3, testSong(7))

            undo.undo(undo.pending.value!!.id)

            assertEquals(listOf(3), playback.restored.map { it.index })
            assertEquals(
                testSong(7).id,
                playback.restored
                    .single()
                    .ref
                    .songId,
            )
        }

    @Test
    fun `a new removal replaces the pending undo, so only the last one comes back`() =
        kotlinx.coroutines.runBlocking {
            viewModel.remove(3, testSong(7))
            val first = undo.pending.value!!
            viewModel.remove(5, testSong(8))

            assertEquals(false, undo.undo(first.id))
            undo.undo(undo.pending.value!!.id)

            assertEquals(listOf(5), playback.restored.map { it.index })
        }

    /** Current song 1 at place 0, then songs 2..6 at places 1..5; the first [manual] of them were queued by hand. */
    private fun queued(manual: Int = 0) {
        playback.playbackState.value =
            PlaybackState(
                current = testSong(1),
                currentIndex = 0,
                upcoming = (2L..6L).map { testSong(it) },
                upcomingIndices = (1..5).toList(),
                manualUpcoming = manual,
            )
    }

    @Test
    fun `dragging an up next row asks the player to move that place`() {
        queued()

        viewModel.move(fromRow = 3, toRow = 1)

        assertEquals(listOf(FakePlaybackController.Move(4, 2, testSong(5).id)), playback.moves)
    }

    @Test
    fun `a move offers an undo that moves the song back`() =
        kotlinx.coroutines.runBlocking {
            queued()
            viewModel.move(fromRow = 3, toRow = 1)
            assertEquals("Moved \"${testSong(5).title}\" in the queue", undo.pending.value?.message)

            undo.undo(undo.pending.value!!.id)

            assertEquals(
                listOf(
                    FakePlaybackController.Move(4, 2, testSong(5).id),
                    FakePlaybackController.Move(2, 4, testSong(5).id),
                ),
                playback.moves,
            )
        }

    @Test
    fun `a manual row stops at the last manual row, an auto row at the first auto row`() {
        queued(manual = 2)

        viewModel.move(fromRow = 0, toRow = 4)
        viewModel.move(fromRow = 3, toRow = 0)

        assertEquals(
            listOf(
                FakePlaybackController.Move(1, 2, testSong(2).id),
                FakePlaybackController.Move(4, 3, testSong(5).id),
            ),
            playback.moves,
        )
    }

    @Test
    fun `dropping a row where it was asks for nothing and offers no undo`() {
        queued()

        viewModel.move(fromRow = 2, toRow = 2)

        assertEquals(emptyList<FakePlaybackController.Move>(), playback.moves)
        assertEquals(null, undo.pending.value)
    }

    @Test
    fun `a row that repeat ALL wrapped round has no place and cannot move`() {
        playback.playbackState.value =
            PlaybackState(
                current = testSong(1),
                currentIndex = 0,
                upcoming = (2L..3L).map { testSong(it) },
                upcomingIndices = listOf(1, -1),
            )

        viewModel.move(fromRow = 1, toRow = 0)
        viewModel.move(fromRow = 0, toRow = 1)

        assertEquals(emptyList<FakePlaybackController.Move>(), playback.moves)
    }

    @Test
    fun `a row that is not in the list moves nothing`() {
        queued()

        viewModel.move(fromRow = 9, toRow = 0)

        assertEquals(emptyList<FakePlaybackController.Move>(), playback.moves)
    }

    /** Song 1 playing and songs 2..6 after it, in the queue of [epoch]. */
    private fun playing(
        epoch: Int = 1,
        current: Long = 1,
        upcoming: List<Long> = listOf(2, 3, 4, 5, 6),
        manual: Int = 0,
    ) = PlaybackState(
        current = testSong(current),
        upcoming = upcoming.map(::testSong),
        manualUpcoming = manual,
        currentIndex = 6 - 1 - upcoming.size,
        upcomingIndices = List(upcoming.size) { 6 - upcoming.size + it },
        epoch = epoch,
    )

    /** The snackbar's side of the shared undo, over a queue that is playing. */
    private fun watched() {
        playback.playbackState.value = playing()
        UndoViewModel(undo)
    }

    @Test
    fun `a new queue withdraws the undo of a removal`() {
        watched()
        viewModel.remove(3, testSong(4))

        playback.playbackState.value = playing(epoch = 2)

        assertNull(undo.pending.value)
    }

    @Test
    fun `the undo of a removal stays after next, previous and an emptied queue`() {
        watched()
        viewModel.remove(3, testSong(4))

        playback.playbackState.value = playing(current = 2, upcoming = listOf(3, 5, 6))
        playback.playbackState.value = playing(upcoming = listOf(2, 3, 5, 6))
        playback.playbackState.value = PlaybackState(epoch = 1)

        assertNotNull(undo.pending.value)
    }

    @Test
    fun `an undo offered after a withdrawn one is judged on its own`() {
        watched()
        viewModel.remove(3, testSong(4))
        playback.playbackState.value = playing(epoch = 2)

        viewModel.remove(2, testSong(3))

        assertNotNull(undo.pending.value)
        playback.playbackState.value = playing(epoch = 3)
        assertNull(undo.pending.value)
    }

    @Test
    fun `the undo of a move goes once the moved song starts playing`() {
        watched()
        viewModel.move(3, 1)
        playback.playbackState.value = playing(upcoming = listOf(2, 5, 3, 4, 6))

        playback.playbackState.value = playing(current = 2, upcoming = listOf(5, 3, 4, 6))
        assertNotNull(undo.pending.value)
        playback.playbackState.value = playing(current = 5, upcoming = listOf(3, 4, 6))

        assertNull(undo.pending.value)
    }

    @Test
    fun `the undo of a move goes when other songs push the moved one from its place`() {
        watched()
        viewModel.move(3, 1)
        playback.playbackState.value = playing(upcoming = listOf(2, 5, 3, 4, 6))

        playback.playbackState.value = playing(upcoming = listOf(9, 2, 5, 3, 4), manual = 1)

        assertNull(undo.pending.value)
    }

    @Test
    fun `the undo of a move down goes once the song is next and cannot go back`() {
        watched()
        viewModel.move(0, 2)
        playback.playbackState.value = playing(upcoming = listOf(3, 4, 2, 5, 6))

        playback.playbackState.value = playing(current = 3, upcoming = listOf(4, 2, 5, 6))
        assertNotNull(undo.pending.value)
        playback.playbackState.value = playing(current = 4, upcoming = listOf(2, 5, 6))

        assertNull(undo.pending.value)
    }

    @Test
    fun `the undo of a move waits for the player to show the move`() {
        watched()
        viewModel.move(3, 1)

        playback.playbackState.value = playing().copy(isPlaying = true)

        assertNotNull(undo.pending.value)
    }
}
