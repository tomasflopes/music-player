package dev.tomasflopes.musicplayer.core.analysis

import dev.tomasflopes.musicplayer.core.analysis.config.WindowConfig

data class AnalysisWindow(
    val startMs: Long,
    val lengthMs: Long,
)

class WindowPlanner(
    private val config: WindowConfig = WindowConfig(),
) {
    fun plan(durationMs: Long): List<AnalysisWindow> {
        if (durationMs <= 0L) return emptyList()
        val length = minOf(config.lengthMs, durationMs)
        val windows =
            config.centres.map { centre ->
                val start = (durationMs * centre).toLong() - length / 2
                AnalysisWindow(start.coerceIn(0L, durationMs - length), length)
            }
        return windows.distinct()
    }
}
