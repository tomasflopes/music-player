package dev.tomasflopes.musicplayer.core.model.sound

import java.util.PriorityQueue
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.sqrt

data class Neighbour(
    val row: Int,
    val songId: Long,
    val distance: Double,
)

class SoundSpace(
    val songIds: LongArray,
    val dim: Int,
    val values: FloatArray,
    val levels: FloatArray? = null,
) {
    init {
        require(dim >= 1) { "dim must be at least 1: $dim" }
        require(values.size == songIds.size * dim) {
            "Expected ${songIds.size} songs x $dim values, got ${values.size}"
        }
        require(levels == null || levels.size == songIds.size) {
            "Expected ${songIds.size} levels, got ${levels?.size}"
        }
    }

    val size: Int get() = songIds.size

    private val rowOfSong: Map<Long, Int> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        HashMap<Long, Int>(size * 2).also { map -> songIds.forEachIndexed { row, id -> map[id] = row } }
    }

    private val memos = ConcurrentHashMap<Any, Any>()

    @Suppress("UNCHECKED_CAST") // a key is only ever stored with one type
    internal fun <T : Any> memo(
        key: Any,
        compute: () -> T,
    ): T = memos.computeIfAbsent(key) { compute() } as T

    fun indexOf(songId: Long): Int = rowOfSong[songId] ?: -1

    fun vector(row: Int): FloatArray = values.copyOfRange(row * dim, row * dim + dim)

    fun distance(
        a: Int,
        b: Int,
    ): Double {
        var sum = 0.0
        for (d in 0 until dim) {
            val diff = (values[a * dim + d] - values[b * dim + d]).toDouble()
            sum += diff * diff
        }
        return sqrt(sum)
    }

    fun centroid(rows: List<Int>): DoubleArray {
        require(rows.isNotEmpty()) { "A centroid needs at least one row" }
        val sum = DoubleArray(dim)
        for (row in rows) {
            for (d in 0 until dim) sum[d] += values[row * dim + d].toDouble()
        }
        for (d in 0 until dim) sum[d] /= rows.size
        return sum
    }

    fun distanceTo(
        row: Int,
        point: DoubleArray,
    ): Double {
        require(point.size == dim) { "Point has ${point.size} values, the space has $dim" }
        var sum = 0.0
        for (d in 0 until dim) {
            val diff = values[row * dim + d] - point[d]
            sum += diff * diff
        }
        return sqrt(sum)
    }

    fun nearest(
        row: Int,
        k: Int,
        accept: (Int) -> Boolean = { true },
    ): List<Neighbour> = nearestBy(k, { it != row && accept(it) }) { distance(row, it) }

    fun nearestTo(
        point: DoubleArray,
        k: Int,
        accept: (Int) -> Boolean = { true },
    ): List<Neighbour> = nearestBy(k, accept) { distanceTo(it, point) }

    private fun nearestBy(
        k: Int,
        accept: (Int) -> Boolean,
        distance: (Int) -> Double,
    ): List<Neighbour> {
        if (k <= 0) return emptyList()
        val worstFirst = compareByDescending<Neighbour> { it.distance }.thenByDescending { it.songId }
        val heap = PriorityQueue(k, worstFirst)
        for (row in 0 until size) {
            if (!accept(row)) continue
            val candidate = Neighbour(row, songIds[row], distance(row))
            if (heap.size < k) {
                heap.add(candidate)
            } else if (worstFirst.compare(candidate, heap.peek()) > 0) {
                heap.poll()
                heap.add(candidate)
            }
        }
        return heap.sortedWith(compareBy<Neighbour> { it.distance }.thenBy { it.songId })
    }
}
