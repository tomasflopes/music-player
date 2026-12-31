package dev.tomasflopes.musicplayer.core.taste.config

data class SteerConfig(
    val step: Double = 0.2,
    val minLevel: Double = 0.1,
    val maxLevel: Double = 0.9,
    val minSongs: Int = 5,
    val applyTimeoutMs: Long = 2_000,
) {
    init {
        require(step > 0.0 && step <= 1.0) { "step must be in 0..1 and not 0: $step" }
        require(minLevel in 0.0..1.0 && maxLevel in 0.0..1.0 && minLevel < maxLevel) {
            "levels must be in 0..1 and in order: $minLevel, $maxLevel"
        }
        require(minSongs >= 1) { "minSongs must be at least 1: $minSongs" }
        require(applyTimeoutMs > 0) { "applyTimeoutMs must be positive: $applyTimeoutMs" }
    }
}
