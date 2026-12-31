package dev.tomasflopes.musicplayer.core.analysis.config

data class BenchRules(
    val fullDecodeP95LimitMs: Long = 2_000L,
    val minShare44100: Double = 0.98,
    val maxSpectrumShareOfDecode: Double = 0.25,
    val librarySongs: Int = 16_000,
)
