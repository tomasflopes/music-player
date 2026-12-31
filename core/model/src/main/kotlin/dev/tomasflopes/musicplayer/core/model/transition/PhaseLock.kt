package dev.tomasflopes.musicplayer.core.model.transition

import kotlin.math.abs
import kotlin.math.ceil

class PhaseLock(
    private val config: TransitionConfig,
    private val outgoingGrid: BeatGrid,
    private val incomingGrid: BeatGrid,
    private val plannedSpeed: Double,
) {
    sealed interface Action {
        data class Speed(
            val value: Float,
        ) : Action

        data object Abandon : Action
    }

    private val abandonTicks: Int =
        ceil(config.phaseLockAbandonBars * outgoingGrid.barMs / config.phaseLockTickMs).toInt().coerceAtLeast(1)
    private var overTicks = 0

    fun update(
        outgoingMs: Double,
        incomingMs: Double,
        currentSpeed: Double,
    ): Action {
        val error = BeatPhase.errorMs(outgoingGrid, outgoingMs, incomingGrid, incomingMs, currentSpeed)
        overTicks = if (abs(error) > config.maxPhaseErrorMs) overTicks + 1 else 0
        if (overTicks >= abandonTicks) return Action.Abandon
        val nudge = (-error * config.maxNudge / FULL_NUDGE_MS).coerceIn(-config.maxNudge, config.maxNudge)
        return Action.Speed((plannedSpeed + nudge).toFloat())
    }

    companion object {
        const val FULL_NUDGE_MS = 20.0
    }
}
