package dev.tomasflopes.musicplayer.core.taste

import dev.tomasflopes.musicplayer.core.model.sound.SoundSpace
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class LoudnessBandTest {
    private fun space(vararg levels: Float) =
        SoundSpace(LongArray(levels.size) { it + 1L }, 1, FloatArray(levels.size), levels)

    @Test
    fun `a row within the tolerance of the target is inside, one beyond it is not`() {
        val band = LoudnessBand(space(0.45f, 0.65f), listOf(0.5), 0.1)

        assertTrue(band.contains(0))
        assertFalse(band.contains(1))
    }

    @Test
    fun `the tolerance is inclusive`() {
        val band = LoudnessBand(space(0.6f, 0.4f), listOf(0.5), 0.1)

        assertTrue(band.contains(0))
        assertTrue(band.contains(1))
    }

    @Test
    fun `any one of several targets is enough`() {
        val band = LoudnessBand(space(0.1f, 0.9f, 0.5f), listOf(0.1, 0.9), 0.1)

        assertTrue(band.contains(0))
        assertTrue(band.contains(1))
        assertFalse(band.contains(2))
    }

    @Test
    fun `with no levels, no targets or no tolerance every row is inside`() {
        val noLevels = SoundSpace(longArrayOf(1), 1, floatArrayOf(0f))

        assertTrue(LoudnessBand(noLevels, listOf(0.9), 0.1).contains(0))
        assertTrue(LoudnessBand(space(0f), emptyList(), 0.1).contains(0))
        assertTrue(LoudnessBand(space(0f), listOf(0.9), null).contains(0))
    }
}
