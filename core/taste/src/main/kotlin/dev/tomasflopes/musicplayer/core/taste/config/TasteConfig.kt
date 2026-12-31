package dev.tomasflopes.musicplayer.core.taste.config

data class TasteConfig(
    val weights: SignalWeights = SignalWeights(),
    val burst: BurstRule = BurstRule(),
    val decay: DecayRule = DecayRule(),
    val top: TopListRule = TopListRule(),
    val artist: ArtistRule = ArtistRule(),
    val search: SearchRule = SearchRule(),
    val skipShare: Double = 0.3,
) {
    init {
        require(skipShare.isFinite() && skipShare in 0.0..1.0) { "skipShare must be in 0..1: $skipShare" }
    }
}

data class SignalWeights(
    val picked: Double = 3.0,
    val completed: Double = 1.0,
    val skipEarly: Double = -2.0,
    val skipMid: Double = -1.0,
    val skipLate: Double = 0.0,
    val earlySkipMs: Long = 15_000,
    val midSkipFraction: Double = 0.5,
    val completedFraction: Double = 0.8,
    val addedToPlaylist: Double = 3.0,
) {
    init {
        require(listOf(picked, completed, skipEarly, skipMid, skipLate, addedToPlaylist).all { it.isFinite() }) {
            "signal weights must be finite"
        }
        require(earlySkipMs >= 0) { "earlySkipMs must not be negative: $earlySkipMs" }
        require(midSkipFraction in 0.0..1.0) { "midSkipFraction must be in 0..1: $midSkipFraction" }
        require(completedFraction in 0.0..1.0) { "completedFraction must be in 0..1: $completedFraction" }
        require(midSkipFraction <= completedFraction) { "midSkipFraction must not exceed completedFraction" }
    }
}

data class BurstRule(
    val minSkips: Int = 3,
    val softening: Double = 0.1,
    val maxGapMs: Long = 60_000,
) {
    init {
        require(minSkips >= 1) { "minSkips must be at least 1: $minSkips" }
        require(softening in 0.0..1.0) { "softening must be in 0..1: $softening" }
        require(maxGapMs >= 0) { "maxGapMs must not be negative: $maxGapMs" }
    }
}

data class DecayRule(
    val halfLifeDays: Double = 30.0,
    val horizonDays: Int = 240,
) {
    init {
        require(halfLifeDays.isFinite() && halfLifeDays > 0) { "halfLifeDays must be positive: $halfLifeDays" }
        require(horizonDays > 0) { "horizonDays must be positive: $horizonDays" }
    }

    val halfLifeMs: Double get() = halfLifeDays * MS_PER_DAY
    val horizonMs: Long get() = horizonDays * MS_PER_DAY.toLong()

    private companion object {
        const val MS_PER_DAY = 86_400_000.0
    }
}

data class TopListRule(
    val size: Int = 100,
    val minScore: Double = 1e-9,
) {
    init {
        require(size >= 1) { "size must be at least 1: $size" }
        require(minScore.isFinite()) { "minScore must be finite: $minScore" }
    }
}

data class ArtistRule(
    val featuredShare: Double = 0.3,
    val shuffleStarted: Double = 2.0,
    val shuffleGapMs: Long = 30 * 60_000,
) {
    init {
        require(featuredShare in 0.0..1.0) { "featuredShare must be in 0..1: $featuredShare" }
        require(shuffleStarted.isFinite()) { "shuffleStarted must be finite: $shuffleStarted" }
        require(shuffleGapMs >= 0) { "shuffleGapMs must not be negative: $shuffleGapMs" }
    }
}

data class SearchRule(
    val song: Double = 0.0,
    val artist: Double = 1.0,
) {
    init {
        require(song.isFinite() && artist.isFinite()) { "search weights must be finite" }
    }
}
