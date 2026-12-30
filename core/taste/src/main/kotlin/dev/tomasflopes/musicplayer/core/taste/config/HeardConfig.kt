package dev.tomasflopes.musicplayer.core.taste.config

/**
 * When a song counts as heard, so Discover and Rewind treat it as known (ADR 0143), in one place like
 * [RewindConfig]. Defaults are starting values the owner can retune.
 */
data class HeardConfig(
    /** One play with at least this much listening is enough. A completed play of a shorter song is enough too. */
    val minListenedMs: Long = 30_000,
    /** This many separate skips count as well: once can be an accident while browsing. */
    val minSkips: Int = 2,
) {
    init {
        require(minListenedMs >= 1) { "minListenedMs must be at least 1: $minListenedMs" }
        require(minSkips >= 1) { "minSkips must be at least 1: $minSkips" }
    }
}
