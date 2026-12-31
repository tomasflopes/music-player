package dev.tomasflopes.musicplayer.core.taste.score

import dev.tomasflopes.musicplayer.core.taste.config.DecayRule
import kotlin.math.pow

class Decay(
    private val rule: DecayRule = DecayRule(),
) {
    fun factor(ageMs: Long): Double = HALF.pow(ageMs.coerceAtLeast(0) / rule.halfLifeMs)

    private companion object {
        const val HALF = 0.5
    }
}
