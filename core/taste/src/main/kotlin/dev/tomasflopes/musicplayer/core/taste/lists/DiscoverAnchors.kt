package dev.tomasflopes.musicplayer.core.taste.lists

import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.sound.SoundSpace
import dev.tomasflopes.musicplayer.core.taste.config.DiscoverConfig
import dev.tomasflopes.musicplayer.core.taste.score.SongScore

internal class Anchor(
    val copyKey: String,
    val point: DoubleArray,
)

internal object DiscoverAnchors {
    fun choose(
        songScores: List<SongScore>,
        library: List<Song>,
        space: SoundSpace,
        config: DiscoverConfig,
    ): List<Anchor> {
        val byId = library.associateBy { it.id }
        val rows =
            songScores
                .filter { it.score > 0.0 && it.songId in byId }
                .sortedWith(compareByDescending<SongScore> { it.score }.thenBy { it.songId.value })
                .map { space.indexOf(it.songId.value) }
                .filter { it >= 0 }
                .take(config.anchorPool)
        if (rows.isEmpty()) return emptyList()
        return farthestFirst(rows, space, config.anchorCount).map { row ->
            val song = byId.getValue(SongId(space.songIds[row]))
            Anchor(song.duplicateKey(), DoubleArray(space.dim) { d -> space.values[row * space.dim + d].toDouble() })
        }
    }

    private fun farthestFirst(
        rows: List<Int>,
        space: SoundSpace,
        count: Int,
    ): List<Int> {
        val chosen = mutableListOf(rows.first())
        val nearestChosen = DoubleArray(rows.size) { space.distance(rows.first(), rows[it]) }
        while (chosen.size < minOf(count, rows.size)) {
            var best = -1
            for (index in rows.indices) {
                if (nearestChosen[index] > (if (best < 0) 0.0 else nearestChosen[best])) best = index
            }
            if (best < 0) break
            chosen += rows[best]
            for (index in rows.indices) {
                nearestChosen[index] = minOf(nearestChosen[index], space.distance(rows[best], rows[index]))
            }
        }
        return chosen
    }
}
