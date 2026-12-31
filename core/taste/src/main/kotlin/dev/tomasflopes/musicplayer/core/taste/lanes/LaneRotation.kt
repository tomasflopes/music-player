package dev.tomasflopes.musicplayer.core.taste.lanes

import dev.tomasflopes.musicplayer.core.taste.config.Lane
import dev.tomasflopes.musicplayer.core.taste.config.LaneConfig
import dev.tomasflopes.musicplayer.core.taste.lists.mix64
import kotlin.random.Random

class LaneRotation(
    private val config: LaneConfig = LaneConfig(),
) {
    fun lanes(epochDay: Long): List<Lane> {
        val cycle = Math.floorDiv(epochDay, config.cycleDays.toLong())
        val place = Math.floorMod(epochDay, config.cycleDays.toLong()).toInt()
        val resting =
            config.lanes
                .shuffled(Random(mix64(cycle)))
                .chunked(config.lanes.size / config.cycleDays)[place]
        return config.lanes - resting.toSet()
    }
}
