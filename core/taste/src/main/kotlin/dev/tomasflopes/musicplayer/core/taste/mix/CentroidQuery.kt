package dev.tomasflopes.musicplayer.core.taste.mix

import dev.tomasflopes.musicplayer.core.model.sound.SoundSpace
import dev.tomasflopes.musicplayer.core.taste.config.MixConfig

class CentroidQuery(
    private val config: MixConfig = MixConfig(),
) : MixQuery {
    override fun ranking(
        space: SoundSpace,
        anchors: List<DoubleArray>,
    ): MixRanking? {
        if (anchors.isEmpty()) return null
        val centre = DoubleArray(space.dim) { d -> anchors.sumOf { it[d] } / anchors.size }
        val reach = reachOf(space, centre, config.densityRank)
        return MixRanking { row -> space.distanceTo(row, centre) / reach }
    }
}
