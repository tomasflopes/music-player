package dev.tomasflopes.musicplayer.core.taste.steer

import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.queue.Steering
import dev.tomasflopes.musicplayer.core.taste.config.SteerConfig
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

class SteerPolicyTest {
    private val policy = SteerPolicy()
    private val song = SongId(7)

    private fun next(
        action: SteerAction,
        level: Double,
        now: Steering? = null,
    ) = policy.next(action, now, song, level)

    @Test
    fun `the first tap starts from the current song's level`() {
        assertEquals(0.3, next(SteerAction.CALMER, 0.5)!!.level, 1e-9)
        assertEquals(0.7, next(SteerAction.HARDER, 0.5)!!.level, 1e-9)
        assertNull(next(SteerAction.HARDER, 0.5)!!.anchor)
    }

    @Test
    fun `later taps start from the stored level and keep the anchor`() {
        val steered = Steering(0.6, SongId(1))

        val calmer = next(SteerAction.CALMER, 0.9, steered)!!

        assertEquals(0.4, calmer.level, 1e-9)
        assertEquals(SongId(1), calmer.anchor)
        assertEquals(0.2, next(SteerAction.CALMER, 0.9, calmer)!!.level, 1e-9)
    }

    @Test
    fun `the level is clamped to the limits`() {
        assertEquals(0.1, next(SteerAction.CALMER, 0.25)!!.level, 1e-9)
        assertEquals(0.9, next(SteerAction.HARDER, 0.75)!!.level, 1e-9)
    }

    @Test
    fun `a tap that cannot move the level its way gives nothing`() {
        assertNull(next(SteerAction.CALMER, 0.1))
        assertNull(next(SteerAction.CALMER, 0.05))
        assertNull(next(SteerAction.HARDER, 0.9))
        assertNull(next(SteerAction.HARDER, 0.95))
        assertNull(next(SteerAction.HARDER, 0.9f.toDouble()))
        assertNull(next(SteerAction.CALMER, 0.5, Steering(0.1)))
    }

    @Test
    fun `more like this takes the current song's exact level and anchors on it`() {
        assertEquals(Steering(0.05, song), next(SteerAction.MORE_LIKE_THIS, 0.05, Steering(0.7, SongId(1))))
    }

    @Test
    fun `the config rejects numbers that make no sense`() {
        listOf<() -> SteerConfig>(
            { SteerConfig(step = 0.0) },
            { SteerConfig(minLevel = 0.9, maxLevel = 0.1) },
            { SteerConfig(minSongs = 0) },
            { SteerConfig(applyTimeoutMs = 0) },
        ).forEach { bad -> assertThrows(IllegalArgumentException::class.java) { bad() } }
    }
}
