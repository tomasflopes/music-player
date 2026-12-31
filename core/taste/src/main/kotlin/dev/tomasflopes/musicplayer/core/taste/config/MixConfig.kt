package dev.tomasflopes.musicplayer.core.taste.config

data class MixConfig(
    val batchSize: Int = 25,
    val explorationShare: Double = 0.30,
    val explorationBand: Int = 600,
    val densityRank: Int = 50,
    val recentDays: Int = 2,
    val recentPenalty: Double = 0.1,
    val maxPerArtist: Int = 3,
    val artistGap: Int = SmartShuffleConfig().artistGap,
    val openingPerArtist: Int = 2,
    val refillLowWater: Int = 5,
    val likedMinScore: Double = 0.5,
    val likedMax: Int = 15,
    val likedGate: Double = 1.5,
    val bannedScore: Double = -3.0,
    val mixRepeatDays: Int = 14,
    val mixRepeatPenalty: Double = 1.0,
    val explorationFloor: Double = 0.10,
    val explorationRows: Int = 200,
    val shuffleBatch: Boolean = true,
    val loudnessTolerance: Double? = 0.1,
    val seed: Long? = null,
) {
    init {
        require(batchSize >= 1) { "batchSize must be at least 1: $batchSize" }
        require(explorationBand >= batchSize) { "explorationBand must hold a batch: $explorationBand < $batchSize" }
        require(openingPerArtist in 0..maxPerArtist) {
            "openingPerArtist must be in 0..$maxPerArtist: $openingPerArtist"
        }
        require(refillLowWater in 0 until batchSize) {
            "refillLowWater must be in 0 until $batchSize: $refillLowWater"
        }
        require(loudnessTolerance == null || loudnessTolerance in 0.0..1.0) {
            "loudnessTolerance must be null or in 0..1: $loudnessTolerance"
        }
        require(densityRank >= 1) { "densityRank must be at least 1: $densityRank" }
        require(explorationShare.isFinite() && explorationShare in 0.0..1.0) {
            "explorationShare must be in 0..1: $explorationShare"
        }
        require(likedMinScore.isFinite() && likedMinScore > 0.0) { "likedMinScore must be above 0: $likedMinScore" }
        require(likedMax >= 0) { "likedMax must not be negative: $likedMax" }
        require(likedGate.isFinite() && likedGate > 0.0) { "likedGate must be above 0: $likedGate" }
        require(bannedScore.isFinite() && bannedScore < 0.0) { "bannedScore must be below 0: $bannedScore" }
        require(mixRepeatDays >= 0) { "mixRepeatDays must not be negative: $mixRepeatDays" }
        require(mixRepeatPenalty.isFinite() && mixRepeatPenalty >= 0.0) {
            "mixRepeatPenalty must not be negative: $mixRepeatPenalty"
        }
        require(explorationFloor.isFinite() && explorationFloor in 0.0..1.0) {
            "explorationFloor must be in 0..1: $explorationFloor"
        }
        require(explorationRows >= 1) { "explorationRows must be at least 1: $explorationRows" }
    }

    fun explorationShareFor(informativeRows: Int): Double {
        val low = minOf(explorationFloor, explorationShare)
        val done = informativeRows.coerceIn(0, explorationRows)
        return explorationShare - (explorationShare - low) * done / explorationRows
    }

    fun builderConfig(explorationShare: Double = this.explorationShare): RadioConfig =
        RadioConfig(
            batchSize = batchSize,
            nearestShare = 1.0 - explorationShare,
            explorationShare = explorationShare,
            explorationBand = explorationBand,
            recentDays = recentDays,
            recentPenalty = recentPenalty,
            maxPerArtist = maxPerArtist,
            artistGap = artistGap,
            seed = seed,
        )
}
