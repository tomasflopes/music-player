package dev.tomasflopes.musicplayer.core.model.transition

import dev.tomasflopes.musicplayer.core.model.crossfade.CrossfadeDecision
import dev.tomasflopes.musicplayer.core.model.crossfade.CrossfadeSettings
import dev.tomasflopes.musicplayer.core.model.crossfade.Transition

class TransitionRequest(
    val transition: Transition,
    val settings: CrossfadeSettings,
    val phaseSix: CrossfadeDecision,
    val outgoing: TransitionProfile?,
    val incoming: TransitionProfile?,
    val config: TransitionConfig,
)

interface TransitionTechnique {
    val name: String

    val priority: Int

    fun plan(request: TransitionRequest): TransitionPlan?

    fun whyNot(request: TransitionRequest): FallThrough? = null

    companion object {
        const val TALKING_OUTRO_PRIORITY = 10
        const val BEAT_MATCH_PRIORITY = 20
        const val LAST_PRIORITY = 1_000
    }
}

class CrossfadeTechnique : TransitionTechnique {
    override val name = "crossfade"
    override val priority = TransitionTechnique.LAST_PRIORITY

    override fun plan(request: TransitionRequest): TransitionPlan = TransitionPlan.of(request.phaseSix)
}
