package dev.tomasflopes.musicplayer.core.taste.config

data class SmartShuffleConfig(
    val artistGap: Int = 4,
) {
    init {
        require(artistGap in 0..MAX_ARTIST_GAP) { "artistGap must be in 0..$MAX_ARTIST_GAP: $artistGap" }
    }

    companion object {
        const val MAX_ARTIST_GAP = 100
    }
}
