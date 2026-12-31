package dev.tomasflopes.musicplayer.ui.sound

import dev.tomasflopes.musicplayer.core.analysis.SoundStanding
import dev.tomasflopes.musicplayer.core.model.transition.CalibratedConfidenceReliability
import dev.tomasflopes.musicplayer.core.model.transition.TempoReliability
import dev.tomasflopes.musicplayer.core.model.transition.TransitionConfig
import dev.tomasflopes.musicplayer.core.model.transition.TransitionProfile
import kotlin.math.roundToInt

sealed interface SoundDetails {
    data object NotAnalysed : SoundDetails

    data class Analysed(
        val tempo: TempoRow,
        val scales: List<ScaleRow>,
    ) : SoundDetails
}

data class TempoRow(
    val value: String,
    val spoken: String,
    val unit: String? = null,
)

data class ScaleRow(
    val label: String,
    val low: String,
    val high: String,
    val place: Float,
    val spoken: String,
)

class SoundDescriber(
    private val reliability: TempoReliability = CalibratedConfidenceReliability(),
    private val config: TransitionConfig = TransitionConfig(),
) {
    fun describe(
        standing: SoundStanding?,
        profile: TransitionProfile?,
    ): SoundDetails {
        if (standing == null) return SoundDetails.NotAnalysed
        return SoundDetails.Analysed(
            tempo = tempo(profile),
            scales =
                listOf(
                    scale("Loudness", "calm", "loud", standing.loudness),
                    scale("Brightness", "dark", "bright", standing.brightness),
                    scale("Bass", "light", "heavy", standing.bass),
                ),
        )
    }

    private fun tempo(profile: TransitionProfile?): TempoRow {
        if (profile == null) return TempoRow("Not clear", "Tempo is not clear.")
        val about = if (reliability.isReliable(profile, config)) "" else "about "
        val bpm = profile.tempoBpm.roundToInt()
        return TempoRow("$about$bpm", "Tempo, $about$bpm beats per minute.", "BPM")
    }

    private fun scale(
        label: String,
        low: String,
        high: String,
        place: Float,
    ): ScaleRow {
        val percent = (place * PERCENT).roundToInt()
        val spoken = "$label, $percent percent of the way from $low to $high in your library."
        return ScaleRow(label, low, high, place, spoken)
    }

    private companion object {
        const val PERCENT = 100
    }
}
