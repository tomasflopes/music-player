package dev.tomasflopes.musicplayer.core.taste.config

/**
 * The numbers behind Calmer, Harder and More like this (ADR 0147). Levels are those of the sound space, 0..1.
 */
data class SteerConfig(
    /** How far one tap moves the level: twice the loudness tolerance, so the new band only touches the old one. */
    val step: Double = 0.2,
    /** The lowest level a tap aims at. */
    val minLevel: Double = 0.1,
    /** The highest level a tap aims at. */
    val maxLevel: Double = 0.9,
    /** Fewer songs than this inside the band change nothing. */
    val minSongs: Int = 5,
    /** How long the app waits for the queue to change before it offers no undo. */
    val applyTimeoutMs: Long = 2_000,
) {
    init {
        require(step > 0.0 && step <= 1.0) { "step must be in 0..1 and not 0: $step" }
        require(minLevel in 0.0..1.0 && maxLevel in 0.0..1.0 && minLevel < maxLevel) {
            "levels must be in 0..1 and in order: $minLevel, $maxLevel"
        }
        require(minSongs >= 1) { "minSongs must be at least 1: $minSongs" }
        require(applyTimeoutMs > 0) { "applyTimeoutMs must be positive: $applyTimeoutMs" }
    }
}
