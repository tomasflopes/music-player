package dev.tomasflopes.musicplayer.tools.analyser

/**
 * Knobs of `publish` (ADR 0119). A library that drops below [minKeptPercent] of the last published count is
 * refused unless `--allow-shrink`: an unplugged drive must not empty the manifest. Exactly the floor passes.
 */
data class PublishConfig(
    val minKeptPercent: Int = 90,
)
