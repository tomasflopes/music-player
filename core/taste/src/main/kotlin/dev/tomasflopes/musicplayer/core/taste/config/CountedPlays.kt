package dev.tomasflopes.musicplayer.core.taste.config

import dev.tomasflopes.musicplayer.core.model.stats.CountedPlay

/**
 * The one definition of a play with enough listening, shared by Discover, Rewind and Wrapped (ADR 0143, 0150):
 * the minimum of [HeardConfig] and the scorer's completed fraction.
 */
fun countedPlay(
    heard: HeardConfig,
    weights: SignalWeights,
) = CountedPlay(heard.minListenedMs, weights.completedFraction)
