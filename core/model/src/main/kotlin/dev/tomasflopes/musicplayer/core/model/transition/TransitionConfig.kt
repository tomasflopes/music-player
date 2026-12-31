package dev.tomasflopes.musicplayer.core.model.transition

@Suppress("LongParameterList")
data class TransitionConfig(
    val minConfidence: Float = 0.5f,
    val calibratedMinConfidence: Float = 0.15f,
    val maxStretch: Double = 0.08,
    val beatsPerBar: Int = 4,
    val beatsPerPhrase: Int = 16,
    val overlapBars: Int = DEFAULT_OVERLAP_BARS,
    val minOverlapBars: Int = 3,
    val maxOverlapMs: Long = 20_000,
    val easeBars: Int = 4,
    val maxSpeedStep: Double = 0.01,
    val singleStepEaseBack: Boolean = false,
    val maxNudge: Double = 0.005,
    val maxPhaseErrorMs: Long = 40,
    val phaseLockEnabled: Boolean = false,
    val phaseLockAbandonBars: Int = 2,
    val phaseLockTickMs: Long = 250,
    val bassCutHz: Int = DEFAULT_BASS_CUT_HZ,
    val bassCutDb: Float = DEFAULT_BASS_CUT_DB,
    val bassSwapBeats: Int = DEFAULT_BASS_SWAP_BEATS,
    val bassOutgoingLeadBeats: Int = DEFAULT_BASS_LEAD_BEATS,
    val bassSwapDipDb: Float = DEFAULT_BASS_DIP_DB,
    val talkEnabled: Boolean = true,
    val talkMinMs: Long = 8_000,
    val talkEnergyRatio: Float = 0.5f,
    val talkLeadMs: Long = 1_000,
    val talkDuckDb: Float = DEFAULT_TALK_DUCK_DB,
    val talkFadeBars: Int = DEFAULT_TALK_FADE_BARS,
    val talkHeldDb: Float = DEFAULT_TALK_HELD_DB,
    val talkLevelMatch: Boolean = true,
    val talkMaxMatchDb: Float = DEFAULT_TALK_MAX_MATCH_DB,
    val labLeadMs: Long = 15_000,
    val preloadLeadMs: Long = 8_000,
    val startLagMs: Long = 40,
    val maxStartLagMs: Long = 250,
    val startLagSettleMs: Long = 1_000,
    val startLagLearnMs: Long = 4_000,
) {
    private companion object {
        const val DEFAULT_OVERLAP_BARS = 6
        const val DEFAULT_BASS_CUT_HZ = 300
        const val DEFAULT_BASS_CUT_DB = -30f
        const val DEFAULT_BASS_SWAP_BEATS = 1
        const val DEFAULT_BASS_LEAD_BEATS = 1
        const val DEFAULT_BASS_DIP_DB = -4f
        const val DEFAULT_TALK_DUCK_DB = -6f
        const val DEFAULT_TALK_HELD_DB = -12f
        const val DEFAULT_TALK_MAX_MATCH_DB = 6f
        const val DEFAULT_TALK_FADE_BARS = 2
    }
}
