package dev.tomasflopes.musicplayer.core.taste

import dev.tomasflopes.musicplayer.core.model.sound.SoundSpace
import kotlin.math.abs

/**
 * The songs about as loud as what a radio or mix was made from (ADR 0139). A row is inside when its level is within
 * [tolerance] (inclusive) of any of the [targets]. With no levels in the [space], no targets or a null tolerance,
 * every row is inside.
 */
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
        /** Levels are floats: 0.6f - 0.5 must still count as 0.1. */
        const val FLOAT_SLACK = 1e-6
    }
}

/** The mean level of [rows], for example of an artist's songs; null when the space has no levels. */
internal fun SoundSpace.meanLevel(rows: List<Int>): Double? =
    levels?.let { all -> rows.map { all[it].toDouble() }.average() }
