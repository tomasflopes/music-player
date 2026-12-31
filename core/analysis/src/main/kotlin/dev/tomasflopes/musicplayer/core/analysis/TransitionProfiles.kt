package dev.tomasflopes.musicplayer.core.analysis

import dev.tomasflopes.musicplayer.core.model.transition.TransitionProfile
import kotlin.math.roundToLong

private const val MS_PER_SECOND = 1_000.0

object TransitionProfiles {
    fun fromFixed(fixed: FloatArray): TransitionProfile? = fromProfile(SoundProfile(fixed, FloatArray(0)))

    fun fromBlob(bytes: ByteArray): TransitionProfile? =
        runCatching { fromProfile(ProfileBlobCodec.decode(bytes)) }.getOrNull()

    private fun fromProfile(profile: SoundProfile): TransitionProfile? {
        val candidates =
            (0 until SoundProfile.CANDIDATE_SLOTS)
                .map { profile.candidate(it).first.toDouble() }
                .filter { it > 0.0 }
        return TransitionProfile(
            tempoBpm = profile.beatTempoBpm.toDouble(),
            firstBeatMs = profile.firstBeatSeconds * MS_PER_SECOND,
            tempoConfidence = profile.tempoConfidence,
            musicStartMs = ms(profile.musicStartSeconds),
            introEndMs = ms(profile.introEndSeconds),
            outroStartMs = ms(profile.outroStartSeconds),
            musicEndMs = ms(profile.musicEndSeconds),
            candidateBpms = candidates,
            energyPerSecond = profile.energyCurve.toList(),
        ).takeIf { it.isUsable }
    }

    private fun ms(seconds: Float): Long = if (seconds.isFinite()) (seconds * MS_PER_SECOND).roundToLong() else -1L
}
