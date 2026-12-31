package dev.tomasflopes.musicplayer.core.model.sound

import dev.tomasflopes.musicplayer.core.model.config.IsolationGuardConfig
import kotlin.math.floor
import kotlin.math.roundToInt

class IsolationGuard(
    private val config: IsolationGuardConfig = IsolationGuardConfig(),
) {
    fun threshold(space: SoundSpace): Double = space.memo(config) { computeThreshold(space) }

    fun isIsolated(
        space: SoundSpace,
        row: Int,
    ): Boolean {
        val distance = rankDistance(space, row) ?: return false
        return distance > threshold(space)
    }

    fun artistSlots(k: Int): Int = (k * config.artistShare).roundToInt().coerceIn(0, maxOf(k, 0))

    fun blend(
        space: SoundSpace,
        row: Int,
        k: Int,
        accept: (Int) -> Boolean,
        artistsOfSong: (Long) -> SongArtistKeys?,
    ): List<Neighbour> {
        val seedArtist = artistsOfSong(space.songIds[row])?.main
        val slots = artistSlots(k)
        val own =
            if (seedArtist == null || slots == 0 || !isIsolated(space, row)) {
                emptyList()
            } else {
                space.nearest(row, slots) {
                    accept(it) && artistsOfSong(space.songIds[it])?.includes(seedArtist) == true
                }
            }
        if (own.isEmpty()) return space.nearest(row, k, accept)
        val taken = own.mapTo(HashSet()) { it.row }
        val rest = space.nearest(row, k - own.size) { accept(it) && it !in taken }
        return (own + rest).sortedWith(compareBy<Neighbour> { it.distance }.thenBy { it.songId })
    }

    internal fun sampleRows(
        size: Int,
        sampleSize: Int = config.sampleSize,
    ): IntArray =
        if (size <= sampleSize) {
            IntArray(size) { it }
        } else {
            IntArray(sampleSize) { (it.toLong() * size / sampleSize).toInt() }
        }

    private fun computeThreshold(space: SoundSpace): Double {
        val distances = sampleRows(space.size).asList().mapNotNull { rankDistance(space, it) }.toDoubleArray()
        if (distances.isEmpty()) return Double.POSITIVE_INFINITY
        distances.sort()
        val position = config.thresholdPercentile / PERCENT * (distances.size - 1)
        val lower = floor(position).toInt()
        val upper = minOf(lower + 1, distances.size - 1)
        return distances[lower] + (distances[upper] - distances[lower]) * (position - lower)
    }

    private fun rankDistance(
        space: SoundSpace,
        row: Int,
    ): Double? {
        val rank = config.rank
        val best = DoubleArray(rank) { Double.POSITIVE_INFINITY }
        for (other in 0 until space.size) {
            val distance = if (other == row) Double.POSITIVE_INFINITY else space.distance(row, other)
            if (distance < best[rank - 1]) insert(best, distance)
        }
        return best[rank - 1].takeIf { it.isFinite() }
    }

    private fun insert(
        best: DoubleArray,
        distance: Double,
    ) {
        var i = best.size - 1
        while (i > 0 && best[i - 1] > distance) {
            best[i] = best[i - 1]
            i--
        }
        best[i] = distance
    }

    private companion object {
        const val PERCENT = 100.0
    }
}
