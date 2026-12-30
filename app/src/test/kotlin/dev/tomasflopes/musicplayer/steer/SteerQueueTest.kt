package dev.tomasflopes.musicplayer.steer

import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.queue.RefillSeed
import dev.tomasflopes.musicplayer.core.model.queue.Steering
import dev.tomasflopes.musicplayer.core.taste.steer.SteerAction
import dev.tomasflopes.musicplayer.radio.StartRadio
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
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
            noProfile.playback.playbackState.value =
                noProfile.playback.playbackState.value
                    .copy(current = noProfile.songs(99L..99L).single())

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
    fun `an empty queue does nothing`() =
        runTest {
            val f = SteerFixture()
            f.playback.steerable = null

            f.steerQueue(SteerAction.CALMER)

            assertTrue(f.shown.isEmpty())
            assertTrue(f.playback.steered.isEmpty())
        }
}
