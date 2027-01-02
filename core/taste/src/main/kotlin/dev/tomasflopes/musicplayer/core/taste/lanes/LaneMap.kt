package dev.tomasflopes.musicplayer.core.taste.lanes

import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.sound.SoundSpace
import dev.tomasflopes.musicplayer.core.model.styles.SongStyle
import dev.tomasflopes.musicplayer.core.taste.config.Lane
import dev.tomasflopes.musicplayer.core.taste.config.LaneConfig
import kotlin.math.sqrt

class LaneMap private constructor(
    private val songsByLane: Map<Int, List<Song>>,
    private val laneOfSong: Map<SongId, Int>,
) {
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
                    if (row < 0 || !config.fits(song)) {
                        null
                    } else {
                        place(song, space, row, levels[row], config.lanes)
                    }
                }
            return sorted(placed)
        }

        fun given(
            space: SoundSpace,
            library: List<Song>,
            placements: List<SongStyle>,
            config: LaneConfig = LaneConfig(),
        ): LaneMap {
            val songs = library.associateBy { it.id }
            return sorted(
                placements.mapNotNull { placement ->
                    songs[placement.songId]
                        ?.takeIf { space.indexOf(it.id.value) >= 0 && config.fits(it) }
                        ?.let { Placed(it, placement.styleId, placement.margin) }
                },
            )
        }

        private fun LaneConfig.fits(song: Song) = song.durationMs in minDurationMs..maxDurationMs

        private fun sorted(placed: List<Placed>): LaneMap {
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
