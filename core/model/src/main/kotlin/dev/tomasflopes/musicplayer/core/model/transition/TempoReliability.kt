package dev.tomasflopes.musicplayer.core.model.transition

fun interface TempoReliability {
    fun isReliable(
        profile: TransitionProfile,
        config: TransitionConfig,
    ): Boolean
}

class StoredConfidenceReliability : TempoReliability {
    override fun isReliable(
        profile: TransitionProfile,
        config: TransitionConfig,
    ) = profile.tempoConfidence >= config.minConfidence
}

class CalibratedConfidenceReliability : TempoReliability {
    override fun isReliable(
        profile: TransitionProfile,
        config: TransitionConfig,
    ) = profile.tempoConfidence >= config.calibratedMinConfidence
}
