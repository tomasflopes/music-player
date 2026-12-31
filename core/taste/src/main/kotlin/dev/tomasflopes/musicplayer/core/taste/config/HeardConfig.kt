package dev.tomasflopes.musicplayer.core.taste.config

data class HeardConfig(
    val minListenedMs: Long = 30_000,
    val minSkips: Int = 2,
) {
    init {
        require(minListenedMs >= 1) { "minListenedMs must be at least 1: $minListenedMs" }
        require(minSkips >= 1) { "minSkips must be at least 1: $minSkips" }
    }
}
