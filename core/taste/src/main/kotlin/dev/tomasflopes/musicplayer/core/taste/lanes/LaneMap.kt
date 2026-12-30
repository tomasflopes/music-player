package dev.tomasflopes.musicplayer.core.taste.lanes

import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.sound.SoundSpace
import dev.tomasflopes.musicplayer.core.taste.config.Lane
import dev.tomasflopes.musicplayer.core.taste.config.LaneConfig
import kotlin.math.sqrt

/**
 * Which song is in which lane (ADR 0155): the nearest centre over the values and the loudness level, a tie to the
 * lower id. Songs without a point, too short or too long have no lane; a space without levels or of another size
 * gives an empty map.
 */
class LaneMap private constructor(
    private val songsByLane: Map<Int, List<Song>>,
    private val laneOfSong: Map<SongId, Int>,
) {
    /** The lane's songs, the one furthest from the other lanes (the largest margin) first. */
    fun songs(laneId: Int): List<Song> = songsByLane[laneId].orEmpty()

    fun laneOf(songId: SongId): Int? = laneOfSong[songId]

    companion object {
        val EMPTY = LaneMap(emptyMap(), emptyMap())

        fun of(
            space: SoundSpace,
            library: List<Song>,
            config: LaneConfig = LaneConfig(),
        ): LaneMap {
            val levels = space.levels
            if (levels == null || space.dim != LaneConfig.CENTRE_SIZE - 1) return EMPTY
            val placed =
                library.mapNotNull { song ->
                    val row = space.indexOf(song.id.value)
                    if (row < 0 || song.durationMs !in config.minDurationMs..config.maxDurationMs) {
                        null
                    } else {
                        place(song, space, row, levels[row], config.lanes)
                    }
                }
            val byLane =
                placed
                    .sortedWith(compareByDescending<Placed> { it.margin }.thenBy { it.song.id.value })
                    .groupBy({ it.laneId }, { it.song })
            return LaneMap(byLane, placed.associate { it.song.id to it.laneId })
        }

        private class Placed(
            val song: Song,
            val laneId: Int,
            val margin: Double,
        )

        private fun place(
            song: Song,
            space: SoundSpace,
            row: Int,
            level: Float,
            lanes: List<Lane>,
        ): Placed {
            var laneId = 0
            var nearest = Double.POSITIVE_INFINITY
            var second = Double.POSITIVE_INFINITY
            // Lanes come in id order, so only a strictly nearer one replaces: a tie stays with the lower id.
            for (lane in lanes) {
                var sum = 0.0
                for (d in 0 until space.dim) {
                    val diff = space.values[row * space.dim + d] - lane.centre[d]
                    sum += diff * diff
                }
                val levelDiff = level - lane.centre[space.dim]
                val distance = sqrt(sum + levelDiff * levelDiff)
                if (distance < nearest) {
                    second = nearest
                    nearest = distance
                    laneId = lane.id
                } else if (distance < second) {
                    second = distance
                }
            }
            return Placed(song, laneId, second - nearest)
        }
    }
}
