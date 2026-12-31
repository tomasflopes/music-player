package dev.tomasflopes.musicplayer.playback.lab

import dev.tomasflopes.musicplayer.playback.crossfade.VirtualPlayer
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class LabPositionTest {
    private var time = 0L
    private val player =
        VirtualPlayer({ time }, stepMs = STEP_MS).apply {
            load()
            play()
        }
    private val position = LabPosition(player.player) { time }

    private fun looks(untilMs: Long) {
        while (time < untilMs) {
            time += LOOK_MS
            position.look()
        }
    }

    @Test
    fun `the estimate is right although the raw position stands still`() {
        looks(5_000)

        assertEquals(player.position.toDouble(), position.estimateMs.toDouble(), LOOK_MS.toDouble())
    }

    @Test
    fun `the largest step of the raw position is kept`() {
        looks(5_000)

        assertEquals(STEP_MS, position.largestStepMs)
    }

    @Test
    fun `what happens while the player is paused is no step`() {
        looks(1_000)
        player.player.pause()
        looks(1_100)
        player.load(30_000)
        looks(1_200)
        player.player.play()

        looks(3_000)

        assertEquals(STEP_MS, position.largestStepMs)
    }

    private companion object {
        const val LOOK_MS = 10L
        const val STEP_MS = 256L
    }
}
