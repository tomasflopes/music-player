package dev.tomasflopes.musicplayer.core.taste.config

data class MixSeedConfig(
    val listenWindowMs: Long = 24 * 60 * 60 * 1000L,
) {
    init {
        require(listenWindowMs > 0) { "listenWindowMs must be above 0: $listenWindowMs" }
    }
}
