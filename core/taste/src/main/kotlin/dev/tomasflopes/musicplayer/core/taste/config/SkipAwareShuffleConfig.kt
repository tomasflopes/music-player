package dev.tomasflopes.musicplayer.core.taste.config

data class SkipAwareShuffleConfig(
    val penaltyPerPoint: Double = 0.5,
    val minWeight: Double = 0.05,
) {
    init {
        require(penaltyPerPoint.isFinite() && penaltyPerPoint >= 0) { "penaltyPerPoint must not be negative" }
        require(minWeight > 0.0 && minWeight <= 1.0) { "minWeight must be in (0, 1]: $minWeight" }
    }

    fun weightOf(score: Double): Double =
        if (score >= 0.0) 1.0 else maxOf(minWeight, 1.0 / (1.0 + penaltyPerPoint * -score))
}
