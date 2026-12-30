package dev.tomasflopes.musicplayer.core.analysis

import dev.tomasflopes.musicplayer.core.model.sound.SoundSpace
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class SoundRankingTest {
    /** Song n has centroid [centroids], bass the reverse of it and the given level. */
    private fun space(
        centroids: List<Float>,
        levels: List<Float>? = centroids,
    ): SoundSpace {
        val dim = SoundVectorizer.DIM
        val values = FloatArray(centroids.size * dim)
        centroids.forEachIndexed { row, centroid ->
            values[row * dim + SoundVectorizer.CENTROID_DIM] = centroid
            values[row * dim + SoundVectorizer.BASS_DIM] = 1f - centroid
        }
        return SoundSpace(LongArray(centroids.size) { it + 1L }, dim, values, levels?.toFloatArray())
    }

    @Test
    fun `the lowest is 0 and the highest is 1 in each of the three`() {
        val ranking = SoundRanking(space(listOf(0.9f, 0.1f, 0.5f), levels = listOf(0.2f, 0.8f, 0.4f)))

        assertEquals(SoundStanding(loudness = 0f, brightness = 1f, bass = 0f), ranking.standing(1))
        assertEquals(SoundStanding(loudness = 1f, brightness = 0f, bass = 1f), ranking.standing(2))
        assertEquals(SoundStanding(loudness = 0.5f, brightness = 0.5f, bass = 0.5f), ranking.standing(3))
    }

    @Test
    fun `equal values share the middle of their places`() {
        val ranking = SoundRanking(space(listOf(0.1f, 0.4f, 0.4f, 0.4f, 0.9f)))

        assertEquals(0.5f, ranking.standing(2)?.loudness)
        assertEquals(0.5f, ranking.standing(4)?.loudness)
    }

    @Test
    fun `all equal, or a single song, is halfway`() {
        val halfway = SoundStanding(0.5f, 0.5f, 0.5f)

        assertEquals(halfway, SoundRanking(space(listOf(0.3f, 0.3f))).standing(1))
        assertEquals(halfway, SoundRanking(space(listOf(0.3f))).standing(1))
    }

    @Test
    fun `a song without a point, or a space without levels, has no standing`() {
        assertNull(SoundRanking(space(listOf(0.3f))).standing(9))
        assertNull(SoundRanking(space(emptyList())).standing(1))
        assertNull(SoundRanking(space(listOf(0.3f), levels = null)).standing(1))
    }
}
