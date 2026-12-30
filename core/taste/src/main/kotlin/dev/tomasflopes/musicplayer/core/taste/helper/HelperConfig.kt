package dev.tomasflopes.musicplayer.core.taste.helper

/**
 * The numbers of the "Looking for something else?" card (ADR 0153). What makes a burst is not here: that is
 * [dev.tomasflopes.musicplayer.core.taste.config.BurstRule], the same rule the scorer uses.
 */
data class HelperConfig(
    /** Only this much of the log is read to find a burst. */
    val lookBackMs: Long = 300_000,
    /** A song that plays this long means he found something: the card goes. */
    val settledAfterMs: Long = 30_000,
    /** This many closes on one local day keep the card away until the next. */
    val closesUntilQuiet: Int = 2,
    val maxChoices: Int = 3,
) {
    init {
        require(lookBackMs > 0) { "lookBackMs must be positive: $lookBackMs" }
        require(settledAfterMs > 0) { "settledAfterMs must be positive: $settledAfterMs" }
        require(closesUntilQuiet >= 1) { "closesUntilQuiet must be at least 1: $closesUntilQuiet" }
        require(maxChoices >= 1) { "maxChoices must be at least 1: $maxChoices" }
    }
}
