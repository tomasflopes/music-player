package dev.tomasflopes.musicplayer.core.taste.helper

data class HelperConfig(
    val lookBackMs: Long = 300_000,
    val settledAfterMs: Long = 30_000,
    val closesUntilQuiet: Int = 2,
    val maxChoices: Int = 3,
) {
    init {
        require(lookBackMs > 0) { "lookBackMs must be positive: $lookBackMs" }
        require(settledAfterMs > 0) { "settledAfterMs must be positive: $settledAfterMs" }
        require(closesUntilQuiet >= 1) { "closesUntilQuiet must be at least 1: $closesUntilQuiet" }
        require(maxChoices >= 1) { "maxChoices must be at least 1: $maxChoices" }
    }
}
