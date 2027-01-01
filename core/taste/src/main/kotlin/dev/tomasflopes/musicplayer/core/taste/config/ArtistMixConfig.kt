package dev.tomasflopes.musicplayer.core.taste.config

data class ArtistMixConfig(
    val minEnjoyed: Int = 5,
    val minSongs: Int = 8,
    val enjoyedListenedShare: Double = LaneConfig().enjoyedListenedShare,
    val perDay: Int = 4,
    val cycleDays: Int = 7,
    val ownSongs: Int = 8,
) {
    init {
        require(minEnjoyed >= 1 && minSongs >= 1) { "an artist needs songs to qualify" }
        require(enjoyedListenedShare in 0.0..1.0) { "enjoyedListenedShare must be in 0..1" }
        require(perDay >= 1 && cycleDays >= 1) { "perDay and cycleDays must be at least 1" }
        require(ownSongs >= 0) { "ownSongs must not be negative: $ownSongs" }
    }
}
