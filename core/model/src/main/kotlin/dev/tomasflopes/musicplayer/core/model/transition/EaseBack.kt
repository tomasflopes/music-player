package dev.tomasflopes.musicplayer.core.model.transition

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToLong

object EaseBack {
    private const val NO_STRETCH = 1e-6
    private const val STEP_EPSILON = 1e-9

    fun steps(
        config: TransitionConfig,
        speed: Double,
        incomingGrid: BeatGrid,
        startMs: Double,
    ): List<SpeedStep> {
        val delta = 1.0 - speed
        return when {
            abs(delta) < NO_STRETCH -> emptyList()
            config.singleStepEaseBack ->
                listOf(SpeedStep(incomingGrid.phraseStartAtOrAfter(startMs).roundToLong(), 1f))
            else -> stepped(config, speed, delta, incomingGrid, startMs)
        }
    }

    private fun stepped(
        config: TransitionConfig,
        speed: Double,
        delta: Double,
        grid: BeatGrid,
        startMs: Double,
    ): List<SpeedStep> {
        val needed = ceil(abs(delta) / config.maxSpeedStep - STEP_EPSILON).toInt()
        val count = max(config.easeBars, needed)
        return (1..count).map { k ->
            val value = if (k == count) 1f else (speed + delta * k / count).toFloat()
            SpeedStep((startMs + (k - 1) * grid.barMs).roundToLong(), value)
        }
    }
}
