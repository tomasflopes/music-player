package dev.tomasflopes.musicplayer.core.model.transition

import kotlin.math.abs

data class TempoMatch(
    val multiplier: Double,
    val ratio: Double,
) {
    val stretch: Double get() = abs(ratio - 1.0)
}

object TempoMatcher {
    private val MULTIPLIERS = doubleArrayOf(1.0, 0.5, 2.0)

    private const val LIMIT_EPSILON = 1e-9

    fun best(
        outgoingBpm: Double,
        incomingBpm: Double,
        maxStretch: Double,
    ): TempoMatch? {
        if (!(outgoingBpm > 0.0) || !(incomingBpm > 0.0)) return null
        var best: TempoMatch? = null
        for (multiplier in MULTIPLIERS) {
            val candidate = TempoMatch(multiplier, outgoingBpm / (incomingBpm * multiplier))
            if (best == null || candidate.stretch < best.stretch) best = candidate
        }
        return best?.takeIf { it.stretch <= maxStretch + LIMIT_EPSILON }
    }
}
