package dev.tomasflopes.musicplayer.core.model.transition

import kotlin.math.log10

class TalkOutroTechnique(
    private val reliability: TempoReliability = CalibratedConfidenceReliability(),
) : TransitionTechnique {
    override val name = NAME
    override val priority = TransitionTechnique.TALKING_OUTRO_PRIORITY

    override fun plan(request: TransitionRequest): TransitionPlan? {
        val config = request.config
        val outgoing = request.outgoing
        val incoming = request.incoming?.takeIf { it.isUsable }
        val talk =
            if (config.talkEnabled && outgoing != null) {
                TalkDetector.detect(outgoing, request.transition.outgoing.durationMs, config)
            } else {
                null
            }
        return if (talk == null || incoming == null) {
            null
        } else {
            build(talk, incoming, request.transition.incoming.durationMs, config)
        }
    }

    private fun build(
        talk: TalkMeasure,
        incoming: TransitionProfile,
        incomingDurationMs: Long,
        config: TransitionConfig,
    ): TransitionPlan? {
        val grid = if (reliability.isReliable(incoming, config)) BeatGrid.of(incoming, config) else null
        val start = grid?.barStartAtOrAfter(incoming.musicStartMs.toDouble())?.toLong() ?: incoming.musicStartMs
        val switchPoint = talk.outroStartMs + config.talkLeadMs
        val overlap = minOf(talk.endMs - switchPoint, config.maxOverlapMs, incomingDurationMs - start)
        val curve =
            if (overlap >= MIN_OVERLAP_MS && incoming.introEndMs - start >= overlap) {
                TalkCurve.of(
                    overlapMs = overlap,
                    beatMs = grid?.beatMs ?: FALLBACK_ENTRY_MS,
                    barMs = grid?.barMs ?: FALLBACK_BAR_MS,
                    fadeBars = config.talkFadeBars,
                    duckDb = config.talkDuckDb,
                    heldDb = config.talkHeldDb + matchDb(talk, incoming, incomingDurationMs, config),
                )
            } else {
                null
            }
        return curve?.let {
            TransitionPlan.Overlap(
                technique = NAME,
                switchPointMs = switchPoint,
                incomingStartMs = start,
                overlapMs = overlap,
                curve = it,
            )
        }
    }

    private fun matchDb(
        talk: TalkMeasure,
        incoming: TransitionProfile,
        incomingDurationMs: Long,
        config: TransitionConfig,
    ): Float {
        val incomingBody = TalkDetector.measure(incoming, incomingDurationMs)?.bodyMean ?: 0f
        val comparable = config.talkLevelMatch && incomingBody > 0f && talk.bodyMean > 0f
        return if (comparable) {
            (DB_PER_DECADE * log10(talk.bodyMean / incomingBody))
                .toFloat()
                .coerceIn(-config.talkMaxMatchDb, 0f)
        } else {
            0f
        }
    }

    companion object {
        private const val DB_PER_DECADE = 20.0
        const val NAME = "talk-outro"
        private const val MIN_OVERLAP_MS = 4_000L
        private const val FALLBACK_ENTRY_MS = 1_000.0
        private const val FALLBACK_BAR_MS = 2_000.0
    }
}
