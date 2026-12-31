package dev.tomasflopes.musicplayer.core.taste.config

data class ShuffleRefillConfig(
    val batchSize: Int = 25,
    val lowWater: Int = 5,
    val maxPerArtist: Int = 3,
    val artistGap: Int = SmartShuffleConfig().artistGap,
    val tasteScale: Double = 6.0,
    val artistWeight: Double = 1.0,
    val songWeight: Double = 1.0,
    val recentDays: Int = RadioConfig().recentDays,
    val repeatWindow: Int = 100,
) {
    init {
        require(batchSize >= 1) { "batchSize must be at least 1: $batchSize" }
        require(lowWater in 0 until batchSize) { "lowWater must be in 0 until $batchSize: $lowWater" }
        require(maxPerArtist >= 1) { "maxPerArtist must be at least 1: $maxPerArtist" }
        require(artistGap in 0..SmartShuffleConfig.MAX_ARTIST_GAP) {
            "artistGap must be in 0..${SmartShuffleConfig.MAX_ARTIST_GAP}: $artistGap"
        }
        require(tasteScale.isFinite() && tasteScale > 0.0) { "tasteScale must be positive: $tasteScale" }
        require(artistWeight.isFinite() && artistWeight >= 0.0) { "artistWeight must not be negative: $artistWeight" }
        require(songWeight.isFinite() && songWeight >= 0.0) { "songWeight must not be negative: $songWeight" }
        require(recentDays >= 0) { "recentDays must not be negative: $recentDays" }
        require(repeatWindow >= 0) { "repeatWindow must not be negative: $repeatWindow" }
    }
}
