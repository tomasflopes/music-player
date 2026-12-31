package dev.tomasflopes.musicplayer.core.analysis.config

data class WindowConfig(
    val centres: List<Double> = listOf(0.25, 0.50, 0.75),
    val lengthMs: Long = 20_000L,
)
