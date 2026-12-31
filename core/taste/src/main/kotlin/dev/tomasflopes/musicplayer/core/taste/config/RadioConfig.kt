package dev.tomasflopes.musicplayer.core.taste.config

import kotlin.math.abs

data class RadioConfig(
    val batchSize: Int = 25,
    val nearestShare: Double = 0.88,
    val explorationShare: Double = 0.12,
    val explorationBand: Int = 150,
    val recentDays: Int = 2,
    val recentPenalty: Double = 0.1,
    val maxPerArtist: Int = 3,
    val artistGap: Int = SmartShuffleConfig().artistGap,
    val shuffleBatch: Boolean = true,
    val loudnessTolerance: Double? = 0.1,
    val seed: Long? = null,
) {
    init {
        require(batchSize >= 1) { "batchSize must be at least 1: $batchSize" }
        require(nearestShare.isFinite() && nearestShare >= 0.0) { "nearestShare must not be negative: $nearestShare" }
        require(explorationShare.isFinite() && explorationShare >= 0.0) {
            "explorationShare must not be negative: $explorationShare"
        }
        require(abs(nearestShare + explorationShare - 1.0) < SHARE_EPSILON) {
            "nearestShare and explorationShare must add up to 1: $nearestShare + $explorationShare"
        }
        require(explorationBand >= batchSize) {
            "explorationBand must hold a whole batch ($batchSize): $explorationBand"
        }
        require(loudnessTolerance == null || loudnessTolerance in 0.0..1.0) {
            "loudnessTolerance must be null or in 0..1: $loudnessTolerance"
        }
        require(recentDays >= 0) { "recentDays must not be negative: $recentDays" }
        require(recentPenalty.isFinite() && recentPenalty >= 0.0) {
            "recentPenalty must not be negative: $recentPenalty"
        }
        require(maxPerArtist >= 1) { "maxPerArtist must be at least 1: $maxPerArtist" }
        require(artistGap in 0..SmartShuffleConfig.MAX_ARTIST_GAP) {
            "artistGap must be in 0..${SmartShuffleConfig.MAX_ARTIST_GAP}: $artistGap"
        }
    }

    private companion object {
        const val SHARE_EPSILON = 1e-9
    }
}
