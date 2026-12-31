package dev.tomasflopes.musicplayer.playback.crossfade

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class PositionClockTest {
    private var time = 0L
    private val clock = PositionClock { time }

    private fun look(
        position: Long,
        speed: Float = 1f,
        playing: Boolean = true,
    ): Long = clock.look(position, speed, playing)

    private fun looks(
        untilMs: Long,
        position: (Long) -> Long = { it },
    ) {
        while (time < untilMs) {
            time += LOOK_MS
            look(position(time))
        }
    }

    private fun lookLater(position: Long): Long {
        time += LOOK_MS
        return look(position)
    }

    @Test
    fun `a smooth position is returned as it is`() {
        repeat(100) {
            time += LOOK_MS
            assertEquals(time, look(time))
        }
    }

    @Test
    fun `a position in 256 ms steps is estimated to within one look`() {
        while (time < 10_000) {
            time += LOOK_MS
            val estimate = look(time / STEP_MS * STEP_MS)
            if (time > 1_000) assertTrue(time - estimate in 0..LOOK_MS, "at $time estimated $estimate")
        }
    }

    @Test
    fun `positions that run ahead in the first second are forgotten two seconds later`() {
        looks(1_000) { it + AHEAD_MS }
        looks(2_000)
        time += LOOK_MS
        assertEquals(time + AHEAD_MS, look(time), "still remembered")

        looks(3_100)

        time += LOOK_MS
        assertEquals(time, look(time))
    }

    @Test
    fun `a pause returns the raw position and the looks before it are forgotten`() {
        looks(2_000)
        time += 5_000
        assertEquals(2_000, look(2_000, playing = false))

        assertEquals(2_000, lookLater(2_000))
    }

    @Test
    fun `a speed change starts again`() {
        looks(2_000)
        time += LOOK_MS

        assertEquals(2_050, look(2_050, speed = 1.04f))
        time += 1_000
        assertEquals(3_090, look(3_090, speed = 1.04f))
    }

    @Test
    fun `a seek back starts again`() {
        looks(20_000)

        assertEquals(1_000, lookLater(1_000))
    }

    @Test
    fun `a seek ahead is followed at once`() {
        looks(2_000)

        assertEquals(30_000, lookLater(30_000))
    }

    private companion object {
        const val LOOK_MS = 50L
        const val STEP_MS = 256L
        const val AHEAD_MS = 60L
    }
}
