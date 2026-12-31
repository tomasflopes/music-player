package dev.tomasflopes.musicplayer.core.model.transition

import dev.tomasflopes.musicplayer.core.model.crossfade.CrossfadeDecision
import dev.tomasflopes.musicplayer.core.model.crossfade.CrossfadePolicy
import dev.tomasflopes.musicplayer.core.model.crossfade.CrossfadeSettings
import dev.tomasflopes.musicplayer.core.model.crossfade.Transition
import dev.tomasflopes.musicplayer.core.model.crossfade.TransitionStyle

class TransitionPlanner(
    private val techniques: Collection<TransitionTechnique>,
    private val config: TransitionConfig = TransitionConfig(),
    private val tally: TransitionTally? = null,
) {
    private val ordered = techniques.sortedWith(compareBy<TransitionTechnique>({ it.priority }, { it.name }))

    fun withConfig(config: TransitionConfig) = TransitionPlanner(techniques, config)

    fun plan(
        settings: CrossfadeSettings,
        transition: Transition,
        outgoing: TransitionProfile?,
        incoming: TransitionProfile?,
    ): TransitionPlan {
        val decision = CrossfadePolicy.decide(settings, transition)
        if (settings.style != TransitionStyle.DJ_MIX || decision !is CrossfadeDecision.Fade) {
            return TransitionPlan.of(decision)
        }
        val request = TransitionRequest(transition, settings, decision, outgoing, incoming, config)
        val chosen =
            ordered.firstNotNullOfOrNull { technique ->
                technique.plan(request)?.takeIf { usable(it, transition) }
            } ?: TransitionPlan.of(decision)
        tally?.record(chosen.technique, if (chosen is TransitionPlan.Overlap) null else whyNot(request))
        return chosen
    }

    private fun whyNot(request: TransitionRequest): FallThrough? =
        ordered.firstNotNullOfOrNull { technique -> technique.whyNot(request) }

    private fun usable(
        plan: TransitionPlan,
        transition: Transition,
    ): Boolean =
        when (plan) {
            TransitionPlan.HardCut -> true
            is TransitionPlan.Fade -> plan.durationMs > 0
            is TransitionPlan.Overlap -> plan.fits(transition.outgoing.durationMs, transition.incoming.durationMs)
        }

    private fun TransitionPlan.Overlap.fits(
        outgoingDurationMs: Long,
        incomingDurationMs: Long,
    ): Boolean =
        overlapMs > 0 &&
            switchPointMs >= 0 &&
            incomingStartMs >= 0 &&
            switchPointMs + overlapMs <= outgoingDurationMs &&
            incomingStartMs + incomingSpanMs <= incomingDurationMs &&
            incomingSpeed.isFinite() &&
            incomingSpeed > 0f
}
