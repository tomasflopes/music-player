package dev.tomasflopes.musicplayer.core.search

@Suppress("MagicNumber") // the ranks only order the tiers
enum class MatchTier(
    val rank: Int,
) {
    EXACT(3),
    STARTS_WITH(2),
    CONTAINS(1),
}
