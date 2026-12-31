package dev.tomasflopes.musicplayer.core.taste.mix

import dev.tomasflopes.musicplayer.core.model.sound.SoundSpace
import dev.tomasflopes.musicplayer.core.taste.config.MixConfig

private const val MIN_REACH = 1e-9

internal fun reachOf(
    space: SoundSpace,
    point: DoubleArray,
    rank: Int,
): Double = maxOf(space.nearestTo(point, rank).lastOrNull()?.distance ?: 0.0, MIN_REACH)

class AnchorQuery(
    private val config: MixConfig = MixConfig(),
) : MixQuery {
    override fun ranking(
        space: SoundSpace,
        anchors: List<DoubleArray>,
    ): MixRanking? {
        if (anchors.isEmpty()) return null
        val reaches = anchors.map { reachOf(space, it, config.densityRank) }
        return MixRanking { row ->
            anchors.indices.minOf { space.distanceTo(row, anchors[it]) / reaches[it] }
        }
    }
}
