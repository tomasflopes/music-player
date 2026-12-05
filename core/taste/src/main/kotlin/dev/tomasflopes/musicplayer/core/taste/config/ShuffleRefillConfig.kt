package dev.tomasflopes.musicplayer.core.taste.config

/**
 * The numbers behind the shuffle refill (ADR 0116): a shuffled queue that runs low gets songs from the whole library,
 * drawn at random with liked songs and artists more likely.
 */
data class ShuffleRefillConfig(
    /** Songs appended in each refill. */
    val batchSize: Int = 25,
    /** A refill starts when this many non-manual songs or fewer are left; it must be below [batchSize]. */
    val lowWater: Int = 5,
    /** No more than this many songs by one main artist in a batch. */
    val maxPerArtist: Int = 3,
    /** No song by the same main artist among the next [artistGap] songs, across the seam too. */
    val artistGap: Int = SmartShuffleConfig().artistGap,
    /** A score is squashed with `tanh(score / tasteScale)` into -1..1, as Discover does. */
    val tasteScale: Double = 6.0,
    /** How much the main artist's squashed score moves a song's weight (as a power of e). */
    val artistWeight: Double = 1.0,
    /** How much the song's own squashed score moves its weight (as a power of e). */
    val songWeight: Double = 1.0,
    /** Songs played in the last [recentDays] days are left out while enough others are left. */
    val recentDays: Int = RadioConfig().recentDays,
    /**
     * Once every song has been queued, songs may come back, but not the last [repeatWindow] queued ones, so a small
     * library keeps playing without a song coming round again soon.
     */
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
