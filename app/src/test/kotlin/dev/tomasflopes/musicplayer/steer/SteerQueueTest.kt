package dev.tomasflopes.musicplayer.steer

import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.queue.LaneDay
import dev.tomasflopes.musicplayer.core.model.queue.RefillSeed
import dev.tomasflopes.musicplayer.core.model.queue.Steering
import dev.tomasflopes.musicplayer.core.taste.steer.SteerAction
import dev.tomasflopes.musicplayer.fakes.MainDispatcherExtension
import dev.tomasflopes.musicplayer.fakes.testSong
import dev.tomasflopes.musicplayer.playback.PlaybackState
import dev.tomasflopes.musicplayer.radio.StartRadio
import dev.tomasflopes.musicplayer.ui.components.UndoViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith

@OptIn(ExperimentalCoroutinesApi::class)
@ExtendWith(MainDispatcherExtension::class)
class SteerQueueTest {
    private fun SteerFixture.assertNothingChanged(message: String) {
        assertEquals(listOf(message), shown)
        assertTrue(playback.steered.isEmpty())
        assertNull(undo.pending.value)
    }

    @Test
    fun `calmer sends the songs inside the band with the queue's seed and epoch`() =
        runTest {
            val f = SteerFixture()
            f.batch = f.songs(2L..21L)

            launch { f.steerQueue(SteerAction.CALMER) }
            runCurrent()

            val sent = f.playback.steered.single()
            assertEquals((2L..11L).toList(), sent.songs.map { it.songId.value })
            assertEquals(RefillSeed.Song(9), sent.seed)
            assertEquals(4, sent.epoch)
            assertEquals(0.3, sent.steering.level, 1e-6)
            assertEquals(sent.steering, f.asked.single().steering)
            f.applySteer()
        }

    @Test
    fun `undo is offered only once the player shows the swap`() =
        runTest {
            val f = SteerFixture()
            launch { f.steerQueue(SteerAction.CALMER) }
            runCurrent()
            assertNull(f.undo.pending.value)

            f.applySteer()
            runCurrent()

            val offer = f.undo.pending.value
            assertNotNull(offer)
            assertEquals("Calmer songs next", offer!!.message)
            f.undo.undo(offer.id)
            assertEquals(1, f.playback.undoneSteers)
        }

    @Test
    fun `no undo when the player never shows the swap`() =
        runTest {
            val f = SteerFixture()

            launch { f.steerQueue(SteerAction.HARDER) }
            advanceUntilIdle()

            assertNull(f.undo.pending.value)
        }

    @Test
    fun `more like this seeds from the current song outside a mix and anchors on it in one`() =
        runTest {
            val solo = SteerFixture(level = 0.3f)
            val mix = SteerFixture(level = 0.3f)
            mix.playback.steerable = mix.signal.copy(seed = RefillSeed.Mix(2))

            solo.steerQueue(SteerAction.MORE_LIKE_THIS)
            mix.steerQueue(SteerAction.MORE_LIKE_THIS)

            assertEquals(
                RefillSeed.Song(1),
                solo.playback.steered
                    .single()
                    .seed,
            )
            val sent = mix.playback.steered.single()
            assertEquals(RefillSeed.Mix(2), sent.seed)
            assertEquals(SongId(1), sent.steering.anchor)
        }

    @Test
    fun `a song without a profile or levels changes nothing`() =
        runTest {
            val noLevels = SteerFixture(level = null)
            val noProfile = SteerFixture()
            noProfile.playback.steerable = noProfile.signal.copy(current = SongId(99))

            noLevels.steerQueue(SteerAction.CALMER)
            noProfile.steerQueue(SteerAction.MORE_LIKE_THIS)

            noLevels.assertNothingChanged(StartRadio.NO_PROFILE)
            noProfile.assertNothingChanged(StartRadio.NO_PROFILE)
        }

    @Test
    fun `a tap past the limit changes nothing and says so`() =
        runTest {
            val calm = SteerFixture()
            calm.playback.steerable = calm.signal.copy(steering = Steering(0.1))
            val hard = SteerFixture(level = 0.95f)

            calm.steerQueue(SteerAction.CALMER)
            hard.steerQueue(SteerAction.HARDER)

            calm.assertNothingChanged(SteerQueue.AT_CALMEST)
            hard.assertNothingChanged(SteerQueue.AT_HARDEST)
        }

    @Test
    fun `four songs inside the band change nothing, five are enough`() =
        runTest {
            val four = SteerFixture()
            four.batch = four.songs(2L..5L) + four.songs(12L..21L)
            val five = SteerFixture()
            five.batch = five.songs(2L..6L)

            four.steerQueue(SteerAction.CALMER)
            five.steerQueue(SteerAction.CALMER)

            four.assertNothingChanged("Not enough calmer songs left")
            assertEquals(
                5,
                five.playback.steered
                    .single()
                    .songs.size,
            )
        }

    @Test
    fun `each action names what ran out`() =
        runTest {
            val harder = SteerFixture().apply { batch = emptyList() }
            val alike = SteerFixture().apply { batch = emptyList() }

            harder.steerQueue(SteerAction.HARDER)
            alike.steerQueue(SteerAction.MORE_LIKE_THIS)

            harder.assertNothingChanged("Not enough harder songs left")
            alike.assertNothingChanged("Not enough songs like this left")
        }

    @Test
    fun `a seed song or mix that is gone or has no profile gives way to the current song`() =
        runTest {
            val song = SteerFixture()
            song.playback.steerable = song.signal.copy(seed = RefillSeed.Song(99))
            val mix = SteerFixture()
            mix.playback.steerable = mix.signal.copy(seed = RefillSeed.Mix(7))

            song.steerQueue(SteerAction.CALMER)
            mix.steerQueue(SteerAction.CALMER)

            assertEquals(
                RefillSeed.Song(1),
                song.playback.steered
                    .single()
                    .seed,
            )
            assertEquals(
                RefillSeed.Song(1),
                mix.playback.steered
                    .single()
                    .seed,
            )
        }

    @Test
    fun `the current song is the one the signal was read with`() =
        runTest {
            val f = SteerFixture(level = 0.3f)
            f.playback.playbackState.value =
                f.playback.playbackState.value
                    .copy(current = f.songs(12L..12L).single())

            f.steerQueue(SteerAction.MORE_LIKE_THIS)

            assertEquals(
                RefillSeed.Song(1),
                f.playback.steered
                    .single()
                    .seed,
            )
        }

    @Test
    fun `a batch that fails changes nothing and says so`() =
        runTest {
            val f = SteerFixture()
            f.failure = IllegalStateException("disk")

            f.steerQueue(SteerAction.CALMER)

            f.assertNothingChanged(SteerQueue.FAILED)
            assertEquals(listOf(f.failure), f.failures)
        }

    @Test
    fun `a cancelled tap stays cancelled and shows nothing`() =
        runTest {
            val f = SteerFixture()
            f.failure = CancellationException()

            assertThrows(CancellationException::class.java) { runBlocking { f.steerQueue(SteerAction.CALMER) } }

            assertTrue(f.shown.isEmpty())
            assertTrue(f.failures.isEmpty())
        }

    @Test
    fun `an empty queue does nothing`() =
        runTest {
            val f = SteerFixture()
            f.playback.steerable = null

            f.steerQueue(SteerAction.CALMER)

            assertTrue(f.shown.isEmpty())
            assertTrue(f.playback.steered.isEmpty())
        }

    private suspend fun TestScope.steered(): SteerFixture {
        val f = SteerFixture()
        UndoViewModel(f.undo)
        launch { f.steerQueue(SteerAction.CALMER) }
        runCurrent()
        f.applySteer()
        runCurrent()
        assertNotNull(f.undo.pending.value)
        return f
    }

    @Test
    fun `a new queue withdraws the undo of the steering`() =
        runTest {
            val f = steered()
            val state = f.playback.playbackState.value

            f.playback.playbackState.value = PlaybackState(current = testSong(5), epoch = state.epoch + 1)
            runCurrent()

            assertNull(f.undo.pending.value)
        }

    @Test
    fun `the undo of the steering stays after next and previous`() =
        runTest {
            val f = steered()
            val state = f.playback.playbackState.value

            f.playback.playbackState.value = state.copy(current = testSong(2))
            f.playback.playbackState.value = state.copy(current = testSong(1))
            runCurrent()

            assertNotNull(f.undo.pending.value)
        }

    @Test
    fun `a lane with a mix stays the seed, one without gives way to the song`() =
        runTest {
            val lane = RefillSeed.Lane(LaneDay(1, 20_000))
            val without = RefillSeed.Lane(LaneDay(3, 20_000))
            listOf(lane to lane, without to RefillSeed.Song(1)).forEach { (seed, expected) ->
                val fixture = SteerFixture()
                fixture.playback.steerable = fixture.signal.copy(seed = seed)

                fixture.steerQueue(SteerAction.CALMER)

                assertEquals(expected, fixture.asked.single().seed)
            }
        }

    @Test
    fun `an artist mix stays the seed while its artist is in the library`() =
        runTest {
            val here = RefillSeed.ArtistMix(testSong(1).artistId.value)
            listOf(here to here, RefillSeed.ArtistMix(999) to RefillSeed.Song(1)).forEach { (seed, expected) ->
                val fixture = SteerFixture()
                fixture.playback.steerable = fixture.signal.copy(seed = seed)

                fixture.steerQueue(SteerAction.CALMER)

                assertEquals(expected, fixture.asked.single().seed)
            }
        }
}
