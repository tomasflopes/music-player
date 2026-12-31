package dev.tomasflopes.musicplayer.core.model.transition

import dev.tomasflopes.musicplayer.core.model.crossfade.CrossfadeDecision
import dev.tomasflopes.musicplayer.core.model.crossfade.FadeCurve
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToLong
import kotlin.math.sin

interface GainCurve {
    fun outgoing(progress: Float): Float

    fun incoming(progress: Float): Float
}

object EqualPowerCurve : GainCurve {
    override fun outgoing(progress: Float) = FadeCurve.gains(progress).outgoing

    override fun incoming(progress: Float) = FadeCurve.gains(progress).incoming
}

object DjVolumeCurve : GainCurve {
    private const val HALF = 0.5f

    override fun outgoing(progress: Float): Float =
        when {
            progress.isNaN() || progress <= HALF -> 1f
            progress >= 1f -> 0f
            else -> cos(((progress - HALF) / HALF).toDouble() * PI / 2).toFloat()
        }

    override fun incoming(progress: Float): Float =
        when {
            progress.isNaN() || progress <= 0f -> 0f
            progress >= HALF -> 1f
            else -> sin((progress / HALF).toDouble() * PI / 2).toFloat()
        }
}

class EqualPowerTail(
    private val fromProgress: Float,
    private val incomingAtStart: Float,
    private val outgoingAtStart: Float,
) : GainCurve {
    override fun outgoing(progress: Float): Float = outgoingAtStart * cos(local(progress) * HALF_PI).toFloat()

    override fun incoming(progress: Float): Float =
        incomingAtStart + (1f - incomingAtStart) * sin(local(progress) * HALF_PI).toFloat()

    private fun local(progress: Float): Double {
        val span = 1f - fromProgress
        return if (progress.isNaN() ||
            span <= 0f
        ) {
            1.0
        } else {
            ((progress - fromProgress) / span).coerceIn(0f, 1f).toDouble()
        }
    }

    private companion object {
        const val HALF_PI = PI / 2
    }
}

data class SpeedStep(
    val atMs: Long,
    val speed: Float,
)

sealed interface TransitionPlan {
    val technique: String

    data object HardCut : TransitionPlan {
        override val technique = "hard-cut"
    }

    data class Fade(
        val durationMs: Long,
    ) : TransitionPlan {
        override val technique = "crossfade"
    }

    class Overlap(
        override val technique: String,
        val switchPointMs: Long,
        val incomingStartMs: Long,
        val overlapMs: Long,
        val curve: GainCurve,
        val ratio: Double = 1.0,
        val incomingSpeed: Float = 1f,
        val easeBack: List<SpeedStep> = emptyList(),
        val outgoingGrid: BeatGrid? = null,
        val incomingGrid: BeatGrid? = null,
        val bass: BassCurve? = null,
    ) : TransitionPlan {
        val incomingSpanMs: Long get() = (overlapMs * incomingSpeed).roundToLong()
    }

    companion object {
        fun of(decision: CrossfadeDecision): TransitionPlan =
            when (decision) {
                is CrossfadeDecision.Fade -> Fade(decision.durationMs)
                CrossfadeDecision.HardCut -> HardCut
            }
    }
}
