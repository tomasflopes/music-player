package dev.tomasflopes.musicplayer.core.model.transition

import kotlin.math.roundToLong

class BassCurve(
    val overlapMs: Long,
    val swapStartMs: Long,
    val swapMs: Long,
    val cutDb: Float,
    outgoingLeadMs: Long = 0,
) {
    val outgoingLeadMs: Long = outgoingLeadMs.coerceIn(0, swapStartMs.coerceAtLeast(0))

    fun incomingDb(progress: Float): Float = cutDb * (1f - fraction(progress, swapStartMs, swapMs)) + 0f

    fun outgoingDb(progress: Float): Float = cutDb * outgoingFraction(progress) + 0f

    fun outgoingFraction(progress: Float): Float =
        fraction(progress, swapStartMs - outgoingLeadMs, swapMs + outgoingLeadMs)

    private fun fraction(
        progress: Float,
        startMs: Long,
        lengthMs: Long,
    ): Float {
        val elapsed = (if (progress.isNaN()) 0f else progress.coerceIn(0f, 1f)).toDouble() * overlapMs
        return if (lengthMs <= 0) {
            if (elapsed >= startMs) 1f else 0f
        } else {
            ((elapsed - startMs) / lengthMs).coerceIn(0.0, 1.0).toFloat()
        }
    }

    companion object {
        fun forOverlap(
            overlapMs: Long,
            outgoingGrid: BeatGrid,
            config: TransitionConfig,
        ): BassCurve {
            val bars = (overlapMs / outgoingGrid.barMs).roundToLong().toInt()
            return BassCurve(
                overlapMs = overlapMs,
                swapStartMs = (bars / 2 * outgoingGrid.barMs).roundToLong(),
                swapMs = (config.bassSwapBeats * outgoingGrid.beatMs).roundToLong(),
                cutDb = config.bassCutDb,
                outgoingLeadMs = (config.bassOutgoingLeadBeats * outgoingGrid.beatMs).roundToLong(),
            )
        }
    }
}
