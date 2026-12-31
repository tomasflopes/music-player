package dev.tomasflopes.musicplayer.core.model.transition

import kotlin.math.ceil
import kotlin.math.floor

class BeatGrid(
    val firstBeatMs: Double,
    val tempoBpm: Double,
    val beatsPerBar: Int,
    val beatsPerPhrase: Int,
) {
    val beatMs: Double = MS_PER_MINUTE / tempoBpm
    val barMs: Double = beatMs * beatsPerBar
    val phraseMs: Double = beatMs * beatsPerPhrase

    fun barStartAtOrAfter(ms: Double): Double {
        val bar = ceil((ms - firstBeatMs) / barMs - EPSILON).coerceAtLeast(0.0)
        return firstBeatMs + bar * barMs
    }

    fun phraseStartAtOrAfter(ms: Double): Double {
        val phrase = ceil((ms - firstBeatMs) / phraseMs - EPSILON).coerceAtLeast(0.0)
        return firstBeatMs + phrase * phraseMs
    }

    fun latestBarStart(
        low: Double,
        high: Double,
    ): Double? = latestStart(barMs, low, high)

    fun latestPhraseStart(
        low: Double,
        high: Double,
    ): Double? = latestStart(phraseMs, low, high)

    fun beatOffsetMs(positionMs: Double): Double {
        val offset = (positionMs - firstBeatMs) % beatMs
        return if (offset < 0) offset + beatMs else offset
    }

    private fun latestStart(
        unitMs: Double,
        low: Double,
        high: Double,
    ): Double? {
        if (high < low) return null
        val unit = floor((high - firstBeatMs) / unitMs + EPSILON)
        return if (unit < 0) null else (firstBeatMs + unit * unitMs).takeIf { it >= low - EPSILON_MS }
    }

    companion object {
        private const val MS_PER_MINUTE = 60_000.0
        private const val EPSILON = 1e-9
        private const val EPSILON_MS = 1e-6

        fun of(
            profile: TransitionProfile,
            config: TransitionConfig,
            tempoMultiplier: Double = 1.0,
        ) = BeatGrid(
            profile.firstBeatMs,
            profile.tempoBpm * tempoMultiplier,
            config.beatsPerBar,
            config.beatsPerPhrase,
        )
    }
}

object BeatPhase {
    fun errorMs(
        outgoing: BeatGrid,
        outgoingPositionMs: Double,
        incoming: BeatGrid,
        incomingPositionMs: Double,
        incomingSpeed: Double = 1.0,
    ): Double {
        val beat = outgoing.beatMs
        val incomingOffset = incoming.beatOffsetMs(incomingPositionMs) / incomingSpeed
        var error = incomingOffset - outgoing.beatOffsetMs(outgoingPositionMs)
        if (error > beat / 2) error -= beat
        if (error < -beat / 2) error += beat
        return error
    }
}
