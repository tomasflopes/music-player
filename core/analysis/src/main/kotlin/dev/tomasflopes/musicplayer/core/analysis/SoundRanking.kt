package dev.tomasflopes.musicplayer.core.analysis

import dev.tomasflopes.musicplayer.core.model.sound.SoundSpace

data class SoundStanding(
    val loudness: Float,
    val brightness: Float,
    val bass: Float,
)

class SoundRanking(
    private val space: SoundSpace,
) {
    private val loudness = space.levels?.sortedArray()
    private val brightness = column(SoundVectorizer.CENTROID_DIM)
    private val bass = column(SoundVectorizer.BASS_DIM)

    fun standing(songId: Long): SoundStanding? {
        val row = space.indexOf(songId)
        val levels = space.levels
        if (row < 0 || levels == null || loudness == null) return null
        return SoundStanding(
            loudness = place(loudness, levels[row]),
            brightness = place(brightness, value(row, SoundVectorizer.CENTROID_DIM)),
            bass = place(bass, value(row, SoundVectorizer.BASS_DIM)),
        )
    }

    private fun value(
        row: Int,
        dim: Int,
    ): Float = space.values[row * space.dim + dim]

    private fun column(dim: Int): FloatArray = FloatArray(space.size) { value(it, dim) }.apply { sort() }

    private fun place(
        sorted: FloatArray,
        value: Float,
    ): Float {
        if (sorted.size < 2) return HALFWAY
        val below = firstIndex(sorted) { it >= value }
        val upTo = firstIndex(sorted) { it > value }
        return (below + upTo - 1) / 2f / (sorted.size - 1)
    }

    private fun firstIndex(
        sorted: FloatArray,
        matches: (Float) -> Boolean,
    ): Int {
        var low = 0
        var high = sorted.size
        while (low < high) {
            val middle = (low + high) / 2
            if (matches(sorted[middle])) high = middle else low = middle + 1
        }
        return low
    }

    private companion object {
        const val HALFWAY = 0.5f
    }
}
