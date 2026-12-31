package dev.tomasflopes.musicplayer.core.taste.config

data class StatsConfig(
    val topSize: Int = 5,
    val minSkips: Int = 2,
    val comebackMinRise: Int = 2,
    val closedAfterMs: Long = 60 * 60 * 1000,
) {
    init {
        require(topSize >= 1) { "topSize must be at least 1: $topSize" }
        require(minSkips >= 1) { "minSkips must be at least 1: $minSkips" }
        require(comebackMinRise >= 1) { "comebackMinRise must be at least 1: $comebackMinRise" }
        require(closedAfterMs >= 0) { "closedAfterMs must not be negative: $closedAfterMs" }
    }
}
