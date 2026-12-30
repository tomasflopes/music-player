package dev.tomasflopes.musicplayer.debug.labels

import dev.tomasflopes.musicplayer.core.model.transition.TransitionProfile
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class ClipStartTest {
    private fun profile(
        introEndMs: Long,
        outroStartMs: Long,
    ) = TransitionProfile(120.0, 0.0, 1f, 0, introEndMs, outroStartMs, outroStartMs)

    @Test
    fun `starts 10 s before the middle of the body`() {
        assertEquals(90_000, ClipStart.of(240_000, profile(20_000, 180_000)))
    }

    @Test
    fun `without profile times it starts at 40 percent`() {
        assertEquals(80_000, ClipStart.of(200_000, null))
        assertEquals(80_000, ClipStart.of(200_000, profile(0, 0)))
    }

    @Test
    fun `stays inside the song`() {
        assertEquals(0, ClipStart.of(15_000, null))
        assertEquals(0, ClipStart.of(100_000, profile(0, 4_000)))
        assertEquals(10_000, ClipStart.of(30_000, null))
        assertEquals(80_000, ClipStart.of(100_000, profile(90_000, 100_000)))
    }
}
