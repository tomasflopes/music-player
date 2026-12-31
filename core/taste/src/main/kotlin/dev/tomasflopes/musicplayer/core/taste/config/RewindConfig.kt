package dev.tomasflopes.musicplayer.core.taste.config

data class RewindConfig(
    val quietDays: Int = 60,
    val minScoreThen: Double = 2.0,
    val size: Int = 50,
    val maxPerArtist: Int = 3,
    val artistGap: Int = SmartShuffleConfig().artistGap,
    val tasteScale: Double = 6.0,
    val randomWeight: Double = 0.3,
) {
    init {
        require(quietDays >= 1) { "quietDays must be at least 1: $quietDays" }
        require(minScoreThen.isFinite()) { "minScoreThen must be finite: $minScoreThen" }
        require(size >= 1) { "size must be at least 1: $size" }
        require(maxPerArtist >= 1) { "maxPerArtist must be at least 1: $maxPerArtist" }
        require(artistGap in 0..SmartShuffleConfig.MAX_ARTIST_GAP) {
            "artistGap must be in 0..${SmartShuffleConfig.MAX_ARTIST_GAP}: $artistGap"
        }
        require(tasteScale.isFinite() && tasteScale > 0.0) { "tasteScale must be positive: $tasteScale" }
        require(randomWeight.isFinite() && randomWeight >= 0.0) { "randomWeight must not be negative: $randomWeight" }
    }

    val quietMs: Long get() = quietDays * MS_PER_DAY

    private companion object {
        const val MS_PER_DAY = 86_400_000L
    }
}
