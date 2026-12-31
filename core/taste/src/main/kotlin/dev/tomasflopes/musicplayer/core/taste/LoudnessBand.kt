package dev.tomasflopes.musicplayer.core.taste

import dev.tomasflopes.musicplayer.core.model.sound.SoundSpace
import kotlin.math.abs

class LoudnessBand(
    private val space: SoundSpace,
    private val targets: List<Double>,
    private val tolerance: Double?,
) {
    fun contains(row: Int): Boolean {
        val levels = space.levels
        if (levels == null || tolerance == null || targets.isEmpty()) return true
        return targets.any { abs(levels[row] - it) <= tolerance + FLOAT_SLACK }
    }

    private companion object {
        const val FLOAT_SLACK = 1e-6
    }
}

internal fun SoundSpace.meanLevel(rows: List<Int>): Double? =
    levels?.let { all -> rows.map { all[it].toDouble() }.average() }
