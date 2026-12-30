package dev.tomasflopes.musicplayer.playback

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class PlaybackPositionTest {
    private val shown = PlaybackPosition(positionMs = 1_000L, durationMs = 9_000L)

    private fun after(
        positionMs: Long,
        durationMs: Long = 9_000L,
    ) = PlaybackPosition(positionMs, durationMs).notBehind(shown, jitterMs = 100L)

    @Test
    fun `a small step back is not shown`() {
        assertEquals(shown, after(993L))
        assertEquals(shown, after(900L))
    }

    @Test
    fun `a seek back and a step forward are shown`() {
        assertEquals(899L, after(899L).positionMs)
        assertEquals(0L, after(0L).positionMs)
        assertEquals(1_001L, after(1_001L).positionMs)
    }

    @Test
    fun `another song is shown as it is`() {
        assertEquals(950L, after(950L, durationMs = 8_000L).positionMs)
    }
}
