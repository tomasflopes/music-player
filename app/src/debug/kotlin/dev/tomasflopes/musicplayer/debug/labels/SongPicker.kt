package dev.tomasflopes.musicplayer.debug.labels

import dev.tomasflopes.musicplayer.core.model.sound.SoundSpace
import kotlin.random.Random

/** What the picker needs to know of a song: copies share [duplicateKey], [artist] is the main artist. */
class PickSong(
    val duplicateKey: String,
    val artist: String,
)

/**
 * Songs spread over the sound space: k-means with a fixed number of rounds from seeded starting songs, then the song
 * nearest to each centre. Copies of one song count once; at most [maxPerArtist] songs share a main artist, unless
 * there are too few artists to fill the list.
 */
class SongPicker(
    private val rounds: Int = LabelConfig.KMEANS_ROUNDS,
    private val maxPerArtist: Int = LabelConfig.MAX_PER_ARTIST,
) {
    /** The songs of [space] that may be picked, copies removed. A song [songOf] does not know is left out. */
    fun eligible(
        space: SoundSpace,
        songOf: (Long) -> PickSong?,
    ): List<Int> =
        (0 until space.size)
            .sortedBy { space.songIds[it] }
            .distinctBy { songOf(space.songIds[it])?.duplicateKey }
            .filter { songOf(space.songIds[it]) != null }

    /** Up to [count] song ids, all different. */
    fun pick(
        space: SoundSpace,
        count: Int,
        seed: Long,
        songOf: (Long) -> PickSong?,
    ): List<Long> {
        val rows = eligible(space, songOf)
        if (rows.size <= count) return rows.map { space.songIds[it] }
        val points = subspace(space, rows)
        val centres = centres(points, count, Random(seed))
        val picked = LinkedHashSet<Int>()
        val perArtist = HashMap<String, Int>()
        val artistOf = { row: Int -> songOf(points.songIds[row])!!.artist }
        for (centre in centres) {
            val free = { row: Int -> row !in picked }
            val allowed = { row: Int -> free(row) && (perArtist[artistOf(row)] ?: 0) < maxPerArtist }
            val best = points.nearestTo(centre, 1, allowed).ifEmpty { points.nearestTo(centre, 1, free) }.first()
            picked += best.row
            perArtist.merge(artistOf(best.row), 1, Int::plus)
        }
        return picked.map { points.songIds[it] }
    }

    private fun subspace(
        space: SoundSpace,
        rows: List<Int>,
    ): SoundSpace {
        val values = FloatArray(rows.size * space.dim)
        rows.forEachIndexed { to, from ->
            space.values.copyInto(values, to * space.dim, from * space.dim, (from + 1) * space.dim)
        }
        return SoundSpace(LongArray(rows.size) { space.songIds[rows[it]] }, space.dim, values)
    }

    private fun centres(
        points: SoundSpace,
        count: Int,
        random: Random,
    ): List<DoubleArray> {
        var centres =
            (0 until points.size)
                .shuffled(random)
                .take(count)
                .map { row -> DoubleArray(points.dim) { points.values[row * points.dim + it].toDouble() } }
        repeat(rounds) {
            val members = List(count) { ArrayList<Int>() }
            for (row in 0 until points.size) members[closest(points, row, centres)] += row
            // A centre that lost all its songs stays where it was.
            centres = centres.mapIndexed { i, old -> if (members[i].isEmpty()) old else points.centroid(members[i]) }
        }
        return centres
    }

    private fun closest(
        points: SoundSpace,
        row: Int,
        centres: List<DoubleArray>,
    ): Int {
        var best = 0
        var bestDistance = Double.MAX_VALUE
        for (i in centres.indices) {
            val distance = points.distanceTo(row, centres[i])
            if (distance < bestDistance) {
                best = i
                bestDistance = distance
            }
        }
        return best
    }
}
