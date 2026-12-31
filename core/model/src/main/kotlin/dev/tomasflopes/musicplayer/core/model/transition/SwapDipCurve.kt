package dev.tomasflopes.musicplayer.core.model.transition

import kotlin.math.pow

class SwapDipCurve(
    private val base: GainCurve,
    private val bass: BassCurve,
    dipDb: Float,
) : GainCurve {
    private val dipDb = dipDb.coerceAtMost(0f)

    override fun outgoing(progress: Float): Float = base.outgoing(progress) * dipGain(progress)

    override fun incoming(progress: Float): Float = base.incoming(progress)

    private fun dipGain(progress: Float): Float =
        if (dipDb == 0f) 1f else DB_BASE.pow(dipDb * bass.outgoingFraction(progress) / DB_PER_DECADE)

    private companion object {
        const val DB_BASE = 10f
        const val DB_PER_DECADE = 20f
    }
}
