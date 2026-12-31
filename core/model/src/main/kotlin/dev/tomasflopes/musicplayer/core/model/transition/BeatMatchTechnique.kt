package dev.tomasflopes.musicplayer.core.model.transition

import kotlin.math.roundToLong

class BeatMatchTechnique(
    private val reliability: TempoReliability = CalibratedConfidenceReliability(),
) : TransitionTechnique {
    override val name = "beat-match"
    override val priority = TransitionTechnique.BEAT_MATCH_PRIORITY

    override fun plan(request: TransitionRequest): TransitionPlan? = (setup(request) as? Setup.Ready)?.search?.plan()

    override fun whyNot(request: TransitionRequest): FallThrough? =
        when (val setup = setup(request)) {
            is Setup.Blocked -> setup.reason
            is Setup.Ready -> if (setup.search.plan() == null) setup.search.whyNot() else null
        }

    private sealed interface Setup {
        class Blocked(
            val reason: FallThrough,
        ) : Setup

        class Ready(
            val search: Search,
        ) : Setup
    }

    private fun setup(request: TransitionRequest): Setup {
        val config = request.config
        val outgoing = request.outgoing?.takeIf { it.isUsable }
        val incoming = request.incoming?.takeIf { it.isUsable }
        val match =
            if (outgoing == null || incoming == null) {
                null
            } else {
                TempoMatcher.best(outgoing.tempoBpm, incoming.tempoBpm, config.maxStretch)
            }
        return when {
            outgoing == null || incoming == null -> Setup.Blocked(FallThrough.NO_PROFILE)
            !reliability.isReliable(outgoing, config) || !reliability.isReliable(incoming, config) ->
                Setup.Blocked(FallThrough.CONFIDENCE)
            match == null -> Setup.Blocked(FallThrough.TEMPO)
            else ->
                Setup.Ready(
                    Search(
                        outgoingGrid = BeatGrid.of(outgoing, config),
                        incomingGrid = BeatGrid.of(incoming, config, match.multiplier),
                        outgoing = outgoing,
                        incoming = incoming,
                        outgoingDurationMs = request.transition.outgoing.durationMs,
                        ratio = match.ratio,
                        config = config,
                    ),
                )
        }
    }

    private class Search(
        val outgoingGrid: BeatGrid,
        val incomingGrid: BeatGrid,
        val outgoing: TransitionProfile,
        val incoming: TransitionProfile,
        val outgoingDurationMs: Long,
        val ratio: Double,
        val config: TransitionConfig,
    ) {
        private val incomingStart = incomingGrid.barStartAtOrAfter(incoming.musicStartMs.toDouble())
        private val musicEnd = minOf(outgoing.musicEndMs, outgoingDurationMs).toDouble()

        fun plan(): TransitionPlan? = search(strict = true) ?: search(strict = false)

        fun whyNot(): FallThrough = if (overlapsLongestFirst().none()) FallThrough.INTRO else FallThrough.TAIL

        private fun search(strict: Boolean): TransitionPlan? =
            overlapsLongestFirst().firstNotNullOfOrNull { overlap ->
                switchPoint(overlap, strict)?.let { build(it, overlap) }
            }

        private fun overlapsLongestFirst(): Sequence<Double> =
            (config.overlapBars downTo config.minOverlapBars)
                .asSequence()
                .map { it * outgoingGrid.barMs }
                .filter { it <= config.maxOverlapMs && it * ratio <= incoming.introEndMs - incomingStart }

        private fun switchPoint(
            overlapMs: Double,
            strict: Boolean,
        ): Double? {
            val high = musicEnd - overlapMs
            val low = if (strict) outgoing.outroStartMs.toDouble() else 0.0
            val phrase = if (strict) outgoingGrid.latestPhraseStart(low, high) else null
            return phrase ?: outgoingGrid.latestBarStart(low, high)
        }

        private fun build(
            switchPointMs: Double,
            overlapMs: Double,
        ): TransitionPlan {
            val bass = BassCurve.forOverlap(overlapMs.roundToLong(), outgoingGrid, config)
            return TransitionPlan.Overlap(
                technique = NAME,
                switchPointMs = switchPointMs.roundToLong(),
                incomingStartMs = incomingStart.roundToLong(),
                overlapMs = overlapMs.roundToLong(),
                curve =
                    if (config.bassSwapDipDb <
                        0f
                    ) {
                        SwapDipCurve(DjVolumeCurve, bass, config.bassSwapDipDb)
                    } else {
                        DjVolumeCurve
                    },
                ratio = ratio,
                incomingSpeed = ratio.toFloat(),
                easeBack = EaseBack.steps(config, ratio, incomingGrid, incomingStart + overlapMs * ratio),
                outgoingGrid = outgoingGrid,
                incomingGrid = incomingGrid,
                bass = bass,
            )
        }
    }

    private companion object {
        const val NAME = "beat-match"
    }
}
