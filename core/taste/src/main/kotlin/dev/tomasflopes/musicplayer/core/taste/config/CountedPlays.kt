package dev.tomasflopes.musicplayer.core.taste.config

import dev.tomasflopes.musicplayer.core.model.stats.CountedPlay

fun countedPlay(
    heard: HeardConfig,
    weights: SignalWeights,
) = CountedPlay(heard.minListenedMs, weights.completedFraction)
