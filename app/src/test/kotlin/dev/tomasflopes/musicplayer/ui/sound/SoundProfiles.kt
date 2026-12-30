package dev.tomasflopes.musicplayer.ui.sound

import dev.tomasflopes.musicplayer.core.model.transition.TransitionProfile

/** A usable profile of which only the tempo and its confidence matter here. */
internal fun profile(
    bpm: Double = 92.0,
    confidence: Float = 0.3f,
) = TransitionProfile(
    tempoBpm = bpm,
    firstBeatMs = 0.0,
    tempoConfidence = confidence,
    musicStartMs = 0,
    introEndMs = 1_000,
    outroStartMs = 100_000,
    musicEndMs = 120_000,
)
