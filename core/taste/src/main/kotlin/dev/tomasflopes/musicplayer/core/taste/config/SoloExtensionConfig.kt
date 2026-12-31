package dev.tomasflopes.musicplayer.core.taste.config

data class SoloExtensionConfig(
    val batchSize: Int = 5,
    val lowWater: Int = 2,
    val explorationShare: Double = RadioConfig().explorationShare,
) {
    init {
        require(batchSize >= 1) { "batchSize must be at least 1: $batchSize" }
        require(lowWater in 0 until batchSize) { "lowWater must be in 0 until $batchSize: $lowWater" }
        require(explorationShare.isFinite() && explorationShare in 0.0..1.0) {
            "explorationShare must be in 0..1: $explorationShare"
        }
    }

    fun radioConfig(base: RadioConfig = RadioConfig()): RadioConfig =
        base.copy(
            batchSize = batchSize,
            nearestShare = 1.0 - explorationShare,
            explorationShare = explorationShare,
        )
}
