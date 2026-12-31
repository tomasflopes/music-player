package dev.tomasflopes.musicplayer.core.search

@Suppress("MagicNumber")
enum class MatchTier(
    val rank: Int,
) {
    EXACT(3),
    STARTS_WITH(2),
    CONTAINS(1),
}
