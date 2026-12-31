package dev.tomasflopes.musicplayer.core.taste.config

data class DiscoverConfig(
    val size: Int = 50,
    val maxPerArtist: Int = 3,
    val artistGap: Int = SmartShuffleConfig().artistGap,
    val tasteScale: Double = 6.0,
    val randomWeight: Double = 0.5,
    val artistWeight: Double = 1.0,
    val soundWeight: Double = 1.0,
    val soundRandomWeight: Double = 0.4,
    val anchorCount: Int = 25,
    val anchorPool: Int = 100,
    val densityRank: Int = 50,
    val neutralKey: Double = 1.0,
    val explorationShare: Double = 0.10,
    val explorationBand: Int = 150,
    val refillBatchSize: Int = 25,
    val refillLowWater: Int = 5,
) {
    init {
        require(size >= 1) { "size must be at least 1: $size" }
        require(maxPerArtist >= 1) { "maxPerArtist must be at least 1: $maxPerArtist" }
        require(artistGap in 0..SmartShuffleConfig.MAX_ARTIST_GAP) {
            "artistGap must be in 0..${SmartShuffleConfig.MAX_ARTIST_GAP}: $artistGap"
        }
        require(tasteScale.isFinite() && tasteScale > 0.0) { "tasteScale must be positive: $tasteScale" }
        require(randomWeight.isFinite() && randomWeight >= 0.0) { "randomWeight must not be negative: $randomWeight" }
        require(artistWeight.isFinite() && artistWeight >= 0.0) { "artistWeight must not be negative: $artistWeight" }
        require(soundWeight.isFinite() && soundWeight >= 0.0) { "soundWeight must not be negative: $soundWeight" }
        require(soundRandomWeight.isFinite() && soundRandomWeight >= 0.0) {
            "soundRandomWeight must not be negative: $soundRandomWeight"
        }
        require(anchorCount >= 1) { "anchorCount must be at least 1: $anchorCount" }
        require(anchorPool >= anchorCount) { "anchorPool must hold the anchors: $anchorPool < $anchorCount" }
        require(densityRank >= 1) { "densityRank must be at least 1: $densityRank" }
        require(neutralKey.isFinite() && neutralKey >= 0.0) { "neutralKey must not be negative: $neutralKey" }
        require(explorationShare.isFinite() && explorationShare in 0.0..1.0) {
            "explorationShare must be in 0..1: $explorationShare"
        }
        require(explorationBand >= size) { "explorationBand must hold a list: $explorationBand < $size" }
        require(refillBatchSize >= 1) { "refillBatchSize must be at least 1: $refillBatchSize" }
        require(refillLowWater in 0 until refillBatchSize) {
            "refillLowWater must be in 0 until $refillBatchSize: $refillLowWater"
        }
    }
}
