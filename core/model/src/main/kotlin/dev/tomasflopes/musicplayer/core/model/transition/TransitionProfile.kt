package dev.tomasflopes.musicplayer.core.model.transition

data class TransitionProfile(
    val tempoBpm: Double,
    val firstBeatMs: Double,
    val tempoConfidence: Float,
    val musicStartMs: Long,
    val introEndMs: Long,
    val outroStartMs: Long,
    val musicEndMs: Long,
    val candidateBpms: List<Double> = emptyList(),
    val energyPerSecond: List<Float> = emptyList(),
) {
    val isUsable: Boolean
        get() =
            tempoBpm.isFinite() &&
                tempoBpm in MIN_BPM..MAX_BPM &&
                firstBeatMs.isFinite() &&
                firstBeatMs >= 0.0 &&
                !tempoConfidence.isNaN() &&
                musicStartMs in 0..introEndMs &&
                introEndMs <= outroStartMs &&
                outroStartMs <= musicEndMs

    private companion object {
        const val MIN_BPM = 30.0
        const val MAX_BPM = 300.0
    }
}

fun interface TransitionProfileSource {
    suspend fun profile(songId: Long): TransitionProfile?

    suspend fun pair(
        outgoing: Long,
        incoming: Long,
    ): Pair<TransitionProfile?, TransitionProfile?> = profile(outgoing) to profile(incoming)
}
